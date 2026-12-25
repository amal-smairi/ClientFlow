package com.crm.sales.service;
import com.crm.sales.entity.Opportunity;
import com.crm.sales.repository.OpportunityRepository;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.common.events.DomainEvents;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.*;
@Service @Transactional public class OpportunityService {
 @Autowired private OpportunityRepository repository;
 @Autowired private LegacySalesAccess access;
 @Autowired private DomainEvents events;
 public Opportunity createOpportunity(Opportunity input){ActorContext.requirePermission("WRITE_DEALS");ActorContext.requireCompany(input.getCompanyId());Opportunity value=new Opportunity();value.setCompanyId(ActorContext.current().getCompanyId());apply(value,input);repository.saveAndFlush(value);events.publish("opportunities",value.getId(),"CREATED",Collections.singletonMap("name",value.getName()));return value;}
 @Transactional(readOnly=true) public List<Opportunity> getAllOpportunities(String company){access.company(company);return repository.findByCompanyId(company).stream().filter(o->!o.isDeleted()).collect(Collectors.toList());}
 @Transactional(readOnly=true) public Opportunity getOpportunityById(Long id){Opportunity value=repository.findById(id).orElseThrow(ApiException::notFound);access.company(value.getCompanyId());if(value.isDeleted())throw ApiException.notFound();return value;}
 public List<Opportunity> getOpportunitiesByStatus(String company,String status){return getAllOpportunities(company).stream().filter(o->o.getStatus().name().equalsIgnoreCase(status)).collect(Collectors.toList());}
 public List<Opportunity> getOpportunitiesByCustomer(String company,Long id){access.contact(id);return getAllOpportunities(company).stream().filter(o->id.equals(o.getCustomerId())).collect(Collectors.toList());}
 public List<Opportunity> getHighProbabilityOpportunities(String company,Integer minimum){if(minimum<0||minimum>100)throw ApiException.invalid("Probability must be between 0 and 100.");return getAllOpportunities(company).stream().filter(o->o.getProbability()!=null&&o.getProbability()>=minimum).collect(Collectors.toList());}
 public Opportunity updateOpportunity(Long id,Opportunity input){Opportunity value=getOpportunityById(id);access.writable(value.getAssignedTo());ActorContext.requireCompany(input.getCompanyId());apply(value,input);events.publish("opportunities",id,"UPDATED",Collections.singletonMap("name",value.getName()));return value;}
 public Opportunity updateStatus(Long id,String status){Opportunity value=getOpportunityById(id);access.writable(value.getAssignedTo());value.setStatus(Opportunity.OpportunityStatus.valueOf(status.toUpperCase(Locale.ROOT)));events.publish("opportunities",id,"UPDATED",Collections.singletonMap("status",value.getStatus()));return value;}
 public void deleteOpportunity(Long id){ActorContext.requirePermission("DELETE_DEALS");Opportunity value=getOpportunityById(id);access.writable(value.getAssignedTo());value.setDeleted(true);value.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));events.publish("opportunities",id,"DELETED",Collections.singletonMap("name",value.getName()));}
 private void apply(Opportunity value,Opportunity input){if(input.getName()==null||input.getName().trim().isEmpty()||input.getName().length()>200)throw ApiException.invalid("An opportunity name must contain 1 to 200 characters.");if(input.getAmount()!=null)input.setAmount(com.crm.common.records.JpaRecords.decimal(input.getAmount().toString()));if(input.getAmount()!=null&&input.getAmount().signum()<0||input.getProbability()!=null&&(input.getProbability()<0||input.getProbability()>100))throw ApiException.invalid("Check the amount and probability.");access.contact(input.getCustomerId());value.setName(input.getName());value.setAmount(input.getAmount());value.setProbability(input.getProbability());value.setSource(input.getSource());value.setCustomerId(input.getCustomerId());value.setAssignedTo(access.owner(input.getAssignedTo()==null?value.getAssignedTo():input.getAssignedTo()));if(input.getStatus()!=null)value.setStatus(input.getStatus());}
}
