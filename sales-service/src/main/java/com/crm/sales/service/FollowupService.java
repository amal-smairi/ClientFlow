package com.crm.sales.service;
import com.crm.sales.entity.Followup;
import com.crm.sales.repository.FollowupRepository;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.common.events.DomainEvents;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.*;
@Service @Transactional public class FollowupService {
 @Autowired private FollowupRepository repository;
 @Autowired private DealRecords deals;
 @Autowired private LegacySalesAccess access;
 @Autowired private DomainEvents events;
 public Followup createFollowup(Followup input){ActorContext.requirePermission("WRITE_DEALS");ActorContext.requireCompany(input.getCompanyId());if(input.getDealId()==null)throw ApiException.invalid("Choose a deal.");deals.find(input.getDealId());if(input.getNotes()==null||input.getNotes().trim().isEmpty()||input.getNotes().length()>500)throw ApiException.invalid("Follow-up notes must contain 1 to 500 characters.");Followup value=new Followup();value.setCompanyId(ActorContext.current().getCompanyId());value.setDealId(input.getDealId());value.setNotes(input.getNotes());value.setAssignedTo(access.owner(input.getAssignedTo()));value.setScheduledAt(input.getScheduledAt());value.setType(input.getType());repository.saveAndFlush(value);events.publish("followups",value.getId(),"CREATED",Collections.singletonMap("dealId",value.getDealId()));return value;}
 @Transactional(readOnly=true) public List<Followup> getFollowupsByDeal(String company,Long id){access.company(company);deals.find(id);return repository.findByCompanyIdAndDealId(company,id).stream().filter(f->!f.isDeleted()).collect(Collectors.toList());}
 @Transactional(readOnly=true) public List<Followup> getPendingFollowups(String company){access.company(company);return repository.findByCompanyIdAndCompletedFalse(company).stream().filter(f->!f.isDeleted()).collect(Collectors.toList());}
 @Transactional(readOnly=true) public List<Followup> getPendingByUser(String company,Long id){access.company(company);return repository.findByCompanyIdAndAssignedToAndCompletedFalse(company,id).stream().filter(f->!f.isDeleted()).collect(Collectors.toList());}
 private Followup find(Long id){Followup f=repository.findById(id).orElseThrow(ApiException::notFound);if(f.isDeleted()||!ActorContext.current().getCompanyId().equals(f.getCompanyId()))throw ApiException.notFound();return f;}
 public Followup markComplete(Long id){Followup value=find(id);access.writable(value.getAssignedTo());value.setCompleted(true);events.publish("followups",id,"COMPLETED",Collections.singletonMap("dealId",value.getDealId()));return value;}
 public void deleteFollowup(Long id){ActorContext.requirePermission("DELETE_DEALS");Followup f=find(id);access.writable(f.getAssignedTo());f.setDeleted(true);f.setDeletedAt(LocalDateTime.now(ZoneOffset.UTC));events.publish("followups",id,"DELETED",Collections.singletonMap("dealId",f.getDealId()));}
}
