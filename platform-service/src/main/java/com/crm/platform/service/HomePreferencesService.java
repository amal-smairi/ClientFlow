package com.crm.platform.service;

import com.crm.common.api.ApiException;
import com.crm.common.security.Actor;
import com.crm.common.security.ActorContext;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring-managed database and serializer collaborators are retained intentionally.")
public class HomePreferencesService {
    private static final List<String> COMPONENTS=Collections.unmodifiableList(Arrays.asList("overview","tasks","meetings","calls","deals"));
    private static final Set<String> VIEWS=new HashSet<>(Arrays.asList("BEGIN","CLASSIC","PERSONAL"));
    private static final Set<String> STEPS=new HashSet<>(Arrays.asList("team","pipeline","email","import","integrations"));
    private static final Set<String> FIELDS=new HashSet<>(Arrays.asList("view","components","setupCollapsed","activeSetupStep","version"));
    private final JdbcTemplate jdbc;
    private final ObjectMapper json;

    public HomePreferencesService(JdbcTemplate jdbc,ObjectMapper json){this.jdbc=jdbc;this.json=json;}

    @Transactional(readOnly=true)
    public Map<String,Object> current(){
        Actor actor=actor();
        List<Map<String,Object>> rows=jdbc.queryForList("SELECT selected_view,components_json,setup_collapsed,active_setup_step,version FROM home_preferences WHERE company_id=? AND user_id=?",actor.getCompanyId(),actor.getUserId());
        if(rows.isEmpty())return view("CLASSIC",new ArrayList<>(COMPONENTS),false,"team",0L);
        Map<String,Object> row=rows.get(0);
        try{
            List<?> components=json.readValue(row.get("components_json").toString(),List.class);
            return view(row.get("selected_view").toString(),components,Boolean.TRUE.equals(row.get("setup_collapsed"))||"1".equals(String.valueOf(row.get("setup_collapsed"))),row.get("active_setup_step").toString(),((Number)row.get("version")).longValue());
        }catch(java.io.IOException error){throw new IllegalStateException("Stored Home preferences could not be read.",error);}
    }

    @Transactional
    public Map<String,Object> save(Map<String,Object> input){
        Actor actor=actor();
        // AuthenticationFilter injects this trusted scope into JSON writes.
        ActorContext.requireCompany((String)input.get("companyId"));
        input=new LinkedHashMap<>(input);input.remove("companyId");
        for(String key:input.keySet())if(!FIELDS.contains(key))throw ApiException.invalid("Unsupported Home preference: "+key);
        String selected=String.valueOf(input.get("view"));
        if(!VIEWS.contains(selected))throw ApiException.invalid("Choose a supported Home view.");
        String active=String.valueOf(input.get("activeSetupStep"));
        if(!STEPS.contains(active))throw ApiException.invalid("Choose a supported setup step.");
        if(!(input.get("setupCollapsed") instanceof Boolean))throw ApiException.invalid("Setup visibility must be true or false.");
        if(!(input.get("components") instanceof List))throw ApiException.invalid("Home components must be an ordered list.");
        List<?> raw=(List<?>)input.get("components");
        if(raw.size()>COMPONENTS.size())throw ApiException.invalid("Choose at most five distinct Home components.");
        List<String> components=new ArrayList<>();
        for(Object value:raw){if(!(value instanceof String)||!COMPONENTS.contains(value)||components.contains(value))throw ApiException.invalid("Choose distinct supported Home components.");components.add(value.toString());}
        long expected=version(input.get("version"));
        String encoded;
        try{encoded=json.writeValueAsString(components);}catch(JsonProcessingException error){throw ApiException.invalid("Invalid Home components.");}
        if(expected==0){
            try{jdbc.update("INSERT INTO home_preferences(company_id,user_id,selected_view,components_json,setup_collapsed,active_setup_step,version) VALUES(?,?,?,?,?,?,1)",actor.getCompanyId(),actor.getUserId(),selected,encoded,input.get("setupCollapsed"),active);}
            catch(DuplicateKeyException changed){throw conflict();}
        }else if(jdbc.update("UPDATE home_preferences SET selected_view=?,components_json=?,setup_collapsed=?,active_setup_step=?,version=version+1 WHERE company_id=? AND user_id=? AND version=?",selected,encoded,input.get("setupCollapsed"),active,actor.getCompanyId(),actor.getUserId(),expected)!=1)throw conflict();
        return current();
    }

    private static Actor actor(){Actor actor=ActorContext.current();if(actor.isService()||actor.getUserId()<=0)throw ApiException.forbidden();return actor;}
    private static long version(Object raw){if(!(raw instanceof Number))throw ApiException.invalid("The saved Home version is required.");try{long value=new BigDecimal(raw.toString()).longValueExact();if(value<0)throw new ArithmeticException();return value;}catch(ArithmeticException|NumberFormatException error){throw ApiException.invalid("Choose a valid saved Home version.");}}
    private static ApiException conflict(){return new ApiException(409,"HOME_PREFERENCES_CONFLICT","Your Home layout changed in another session. Reload the saved layout before applying your changes.");}
    private static Map<String,Object> view(String selected,List<?> components,boolean collapsed,String step,long version){Map<String,Object> out=new LinkedHashMap<>();out.put("view",selected);out.put("components",components);out.put("setupCollapsed",collapsed);out.put("activeSetupStep",step);out.put("version",version);return out;}
}
