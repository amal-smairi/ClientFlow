package com.crm.analytics.report;
import com.crm.analytics.entity.Report;
import com.crm.analytics.repository.ReportRepository;
import com.crm.common.api.*;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import java.time.*;
import java.util.*;
@Service
@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="Spring manages repository, source, event and engine service lifetimes.")
public class ReportService {
 private final ReportRepository repository;private final ReportSource source;private final ReportEngine engine;private final ObjectMapper mapper;private final DomainEvents events;
 public ReportService(ReportRepository repository,ReportSource source,ReportEngine engine,ObjectMapper mapper,DomainEvents events){this.repository=repository;this.source=source;this.engine=engine;this.mapper=mapper.copy();this.events=events;}
 public PageResponse<Report> list(int page,int size,String search){permission();if(page<0||size<1||size>100)throw ApiException.invalid("Use a non-negative page and size between 1 and 100.");Page<Report> p=repository.findByCompanyIdAndIsDeletedFalseAndNameContainingIgnoreCase(ActorContext.current().getCompanyId(),search==null?"":search,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"createdAt")));List<Report> visible=new ArrayList<>();for(Report report:p.getContent())visible.add(catalogView(report));return new PageResponse<>(visible,p.getTotalElements(),page,size);}
 public Report get(long id){permission();Report report=repository.findByIdAndCompanyIdAndIsDeletedFalse(id,ActorContext.current().getCompanyId()).orElseThrow(ApiException::notFound);if(!ActorContext.current().isAdmin())ReportDefinition.parse(report.getData(),mapper).requireReadable(ActorContext.current(),mapper);return report;}
 @Transactional public Report create(Map<String,Object> body){permission();ActorContext.requireCompany((String)body.get("companyId"));Report r=new Report();apply(r,body);r.setCreatedBy(ActorContext.current().getUserId());r.setCompanyId(ActorContext.current().getCompanyId());repository.saveAndFlush(r);events.publish("reports",r.getId(),"CREATED",Collections.singletonMap("name",r.getName()));return r;}
 @Transactional public Report update(long id,Map<String,Object> body){Report r=get(id);writable(r);ActorContext.requireCompany((String)body.get("companyId"));if(body.containsKey("version")&&!String.valueOf(r.getVersion()).equals(String.valueOf(body.get("version"))))throw new ApiException(409,"CONFLICT","The report changed. Refresh before saving.");apply(r,body);repository.flush();events.publish("reports",r.getId(),"UPDATED",Collections.singletonMap("name",r.getName()));return r;}
 @Transactional public void delete(long id){Report r=get(id);writable(r);r.setDeleted(true);r.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));repository.flush();events.publish("reports",r.getId(),"DELETED",Collections.emptyMap());}
 public Map<String,Object> run(long id){Report r=get(id);ReportDefinition d=ReportDefinition.parse(r.getData(),mapper);d.requireReadable(ActorContext.current(),mapper);return engine.run(d,source.fetch(d.module,d.filter));}
 public String export(long id){return engine.csv(run(id));}
 private void apply(Report r,Map<String,Object> b){if(b.containsKey("name"))r.setName(text(b.get("name"),200,"Name"));if(b.containsKey("description"))r.setDescription(text(b.get("description"),16000,"Description"));if(b.containsKey("type"))r.setType(text(b.get("type"),50,"Type"));if(b.containsKey("data")){Object data=b.get("data");String encoded;try{encoded=data instanceof String?(String)data:mapper.writeValueAsString(data);}catch(com.fasterxml.jackson.core.JsonProcessingException e){throw ApiException.invalid("Invalid report definition.");}ReportDefinition.parse(encoded,mapper).requireReadable(ActorContext.current(),mapper);r.setData(encoded);}if(r.getName()==null||r.getName().trim().isEmpty())throw ApiException.invalid("Report name is required.");ReportDefinition.parse(r.getData(),mapper).requireReadable(ActorContext.current(),mapper);}
 private Report catalogView(Report r){if(ActorContext.current().isAdmin())return r;try{ReportDefinition.parse(r.getData(),mapper).requireReadable(ActorContext.current(),mapper);return r;}catch(ApiException denied){Report copy=new Report();copy.setId(r.getId());copy.setName(r.getName());copy.setType(r.getType());copy.setDescription(r.getDescription());copy.setCreatedBy(r.getCreatedBy());copy.setCreatedAt(r.getCreatedAt());copy.setUpdatedAt(r.getUpdatedAt());copy.setCompanyId(r.getCompanyId());copy.setVersion(r.getVersion());return copy;}}
 private String text(Object v,int max,String label){if(v==null)return null;if(!(v instanceof String)||v.toString().length()>max)throw ApiException.invalid(label+" is too long or invalid.");return v.toString().trim();}
 private void permission(){ActorContext.requirePermission("VIEW_ANALYTICS");}
 private void writable(Report r){if(!ActorContext.current().isAdmin()&&!Objects.equals(r.getCreatedBy(),ActorContext.current().getUserId()))throw ApiException.forbidden();}
}
