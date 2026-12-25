package com.crm.platform.service;

import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.core.env.Environment;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.*;

/** A durable, resumable coordinator. Only explicit admin opt-in creates samples. */
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed database, serializer and delegation collaborators are retained intentionally.")
public class SampleDataJobs {
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final SystemDelegation system;
    private final RestTemplate http;
    private final String gateway;
    private final boolean enabled;

    public SampleDataJobs(JdbcTemplate jdbc,ObjectMapper mapper,SystemDelegation system,Environment env) {
        this.jdbc=jdbc;this.mapper=mapper;this.system=system;
        gateway=env.getProperty("CRM_GATEWAY_URL","http://localhost:8080");
        enabled=env.getProperty("crm.sample-data.dispatch-enabled",Boolean.class,true);
        SimpleClientHttpRequestFactory factory=new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);factory.setReadTimeout(15000);
        http=new RestTemplate(factory);
    }

    @Transactional
    public Map<String,Object> request(String action) {
        ActorContext.requireAdmin();
        if(!Arrays.asList("CREATE","REMOVE").contains(action))throw ApiException.invalid("Choose CREATE or REMOVE.");
        String company=ActorContext.current().getCompanyId();
        Integer ready=jdbc.queryForObject("SELECT COUNT(*) FROM organizations WHERE company_id=? AND onboarding_completed=true",Integer.class,company);
        if(ready==null||ready!=1)throw ApiException.invalid("Finish company setup before requesting sample data.");
        List<Map<String,Object>> existing=jdbc.queryForList("SELECT status,action FROM sample_data_jobs WHERE company_id=? FOR UPDATE",company);
        if(!existing.isEmpty()) {
            String status=String.valueOf(existing.get(0).get("status"));
            if(status.equals("PENDING")||status.equals("PROCESSING")) {
                if(!action.equals(existing.get(0).get("action")))throw new ApiException(409,"SAMPLE_JOB_RUNNING","Wait for the current sample data operation to finish.");
                return status();
            }
            if(status.equals("COMPLETE")&&action.equals(existing.get(0).get("action")))return status();
            jdbc.update("UPDATE sample_data_jobs SET action=?,status='PENDING',requested_by=?,attempts=0,available_at=CURRENT_TIMESTAMP,claimed_at=NULL,last_error=NULL,result_json=NULL,updated_at=CURRENT_TIMESTAMP WHERE company_id=?",action,ActorContext.current().getUserId(),company);
        } else jdbc.update("INSERT INTO sample_data_jobs(company_id,action,status,requested_by,attempts,available_at,updated_at) VALUES (?,?,'PENDING',?,0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",company,action,ActorContext.current().getUserId());
        jdbc.update("UPDATE organizations SET sample_data_state=?,version=version+1 WHERE company_id=?",action.equals("CREATE")?"REQUESTED":"REMOVAL_REQUESTED",company);
        return status();
    }

    public Map<String,Object> status() {
        ActorContext.requireAdmin();
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT action,status,attempts,result_json,last_error,updated_at FROM sample_data_jobs WHERE company_id=?",ActorContext.current().getCompanyId());
        if(rows.isEmpty())return Collections.singletonMap("status","NOT_REQUESTED");
        Map<String,Object> row=rows.get(0);Map<String,Object> out=new LinkedHashMap<>();
        out.put("action",row.get("action"));out.put("status",row.get("status"));out.put("attempts",row.get("attempts"));out.put("lastError",row.get("last_error"));out.put("updatedAt",row.get("updated_at"));
        if(row.get("result_json")!=null)try{out.put("result",mapper.readValue(row.get("result_json").toString(),Map.class));}catch(java.io.IOException e){throw new IllegalStateException("Sample data job result could not be read",e);}
        return out;
    }

    @Scheduled(initialDelayString="10000",fixedDelayString="5000")
    public void dispatch() {
        if(!enabled)return;
        processDueJobs();
    }

    public void processDueJobs() {
        Timestamp expired=Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2));
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT company_id,action,attempts,requested_by FROM sample_data_jobs WHERE attempts<5 AND available_at<=CURRENT_TIMESTAMP AND (status='PENDING' OR (status='PROCESSING' AND claimed_at<?))",expired);
        for(Map<String,Object> row:rows) {
            String company=row.get("company_id").toString();String action=row.get("action").toString();
            int count=jdbc.update("UPDATE sample_data_jobs SET status='PROCESSING',claimed_at=CURRENT_TIMESTAMP,attempts=attempts+1 WHERE company_id=? AND attempts=? AND (status='PENDING' OR (status='PROCESSING' AND claimed_at<?))",company,row.get("attempts"),expired);
            if(count!=1)continue;
            try {
                String currency=jdbc.queryForObject("SELECT currency FROM organizations WHERE company_id=?",String.class,company);
                Map<String,Object> result=system.call(company,()->run(action,row.get("requested_by"),currency));
                boolean conflict="CONFLICT".equals(result.get("state"));
                jdbc.update("UPDATE sample_data_jobs SET status=?,last_error=?,result_json=?,updated_at=CURRENT_TIMESTAMP WHERE company_id=?",conflict?"FAILED":"COMPLETE",conflict?"Sample records were edited or have related records. Review the conflict list before removing samples.":null,mapper.writeValueAsString(result),company);
                jdbc.update("UPDATE organizations SET sample_data_state=?,version=version+1 WHERE company_id=?",conflict?"FAILED":action.equals("CREATE")?"LOADED":"REMOVED",company);
            }catch(Exception e) {
                int attempts=((Number)row.get("attempts")).intValue()+1;
                boolean conflict=e instanceof HttpClientErrorException&&((HttpClientErrorException)e).getStatusCode()==HttpStatus.CONFLICT;
                String state=conflict||attempts>=5?"FAILED":"PENDING";
                jdbc.update("UPDATE sample_data_jobs SET status=?,last_error=?,available_at=?,updated_at=CURRENT_TIMESTAMP WHERE company_id=?",state,conflict?"Sample records were edited or have related records. Review them before removing samples.":"A sample data service is unavailable. The operation can be retried safely.",Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(15L*attempts)),company);
                if(state.equals("FAILED"))jdbc.update("UPDATE organizations SET sample_data_state='FAILED',version=version+1 WHERE company_id=?",company);
            }
        }
    }

    private Map<String,Object> run(String action,Object owner,String currency) {
        Map<String,Object> result=new LinkedHashMap<>();
        List<String> order=action.equals("CREATE")?Arrays.asList("customer","sales"):Arrays.asList("sales","customer");
        for(String service:order) {
            HttpHeaders headers=new HttpHeaders();headers.setBearerAuth(ActorContext.current().getBearerToken());headers.setContentType(MediaType.APPLICATION_JSON);
            Map<String,Object> command=new LinkedHashMap<>();command.put("action",action);command.put("ownerId",owner);command.put("currency",currency);
            Map<?,?> body=http.postForObject(gateway+"/api/v1/setup/sample-data/"+service,new HttpEntity<>(command,headers),Map.class);
            if(body!=null&&"CONFLICT".equals(body.get("state"))){result.put(service,body);result.put("state","CONFLICT");return result;}
            if(body==null||!"COMPLETE".equals(body.get("state")))throw new IllegalStateException("Sample data operation did not finish");
            result.put(service,body);
        }
        return result;
    }
}
