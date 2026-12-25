package com.crm.customer.service;
import com.crm.customer.dto.LeadDTO;
import com.crm.customer.entity.*;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.*;
@Service public class LeadService {
 @Autowired private CustomerRecords records;
 @Autowired private ObjectMapper json;
 public Lead createLead(LeadDTO dto){return (Lead)records.create("leads",values(dto));}
 public List<Lead> getAllLeads(String company){return records.legacyList("leads",company,null).stream().map(Lead.class::cast).collect(Collectors.toList());}
 public Lead getLeadById(Long id){return (Lead)records.find("leads",id);}
 public List<Lead> getLeadsByStatus(String company,String status){return getAllLeads(company).stream().filter(c->c.getStatus().name().equalsIgnoreCase(status)).collect(Collectors.toList());}
 public List<Lead> getLeadsByAssignee(String company,Long owner){return getAllLeads(company).stream().filter(c->owner.equals(c.getAssignedTo())).collect(Collectors.toList());}
 public List<Lead> searchLeads(String company,String keyword){return records.legacyList("leads",company,keyword).stream().map(Lead.class::cast).collect(Collectors.toList());}
 public List<Lead> getHighScoreLeads(String company,Integer score){return getAllLeads(company).stream().filter(c->c.getScore()!=null&&c.getScore()>=score).collect(Collectors.toList());}
 public List<LeadHistory> getLeadHistory(Long id){return records.leadHistory(id);}
 public Lead updateLead(Long id,LeadDTO dto){return (Lead)records.update("leads",id,values(dto));}
 public Lead updateLeadStatus(Long id,String status){return (Lead)records.update("leads",id,Collections.singletonMap("status",status));}
 public void deleteLead(Long id){records.delete("leads",id);}
 private Map<String,Object> values(LeadDTO dto){Map<String,Object> values=json.convertValue(dto,new TypeReference<Map<String,Object>>(){});values.values().removeIf(Objects::isNull);return values;}
}
