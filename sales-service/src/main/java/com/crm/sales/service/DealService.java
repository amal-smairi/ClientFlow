package com.crm.sales.service;
import com.crm.sales.entity.Deal;
import com.crm.sales.dto.DealDTO;
import com.crm.common.api.PageResponse;
import com.crm.common.security.ActorContext;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.*;
@Service public class DealService {
 @Autowired private DealRecords records;
 @Autowired private ObjectMapper json;
 public Deal createDeal(DealDTO dto){return records.create(values(dto),null);}
 public List<Deal> getAllDeals(String company){ActorContext.requireCompany(company);List<Deal> result=new ArrayList<>();for(int page=0;;page++){PageResponse<Deal> batch=records.list(page,100,null,"id,asc",null);result.addAll(batch.getContent());if(page+1>=batch.getTotalPages())return result;}}
 public Deal getDealById(Long id){return records.find(id);}
 public List<Deal> getDealsByStage(String company,String stage){return getAllDeals(company).stream().filter(d->d.getStage().equalsIgnoreCase(stage)).collect(Collectors.toList());}
 public List<Deal> getDealsByCustomer(String company,Long id){return getAllDeals(company).stream().filter(d->id.equals(d.getCustomerId())).collect(Collectors.toList());}
 public List<Deal> getDealsByAssignee(String company,Long id){return getAllDeals(company).stream().filter(d->id.equals(d.getAssignedTo())).collect(Collectors.toList());}
 public List<Deal> searchDeals(String company,String search){return getAllDeals(company).stream().filter(d->d.getTitle().toLowerCase(Locale.ROOT).contains(search.toLowerCase(Locale.ROOT))).collect(Collectors.toList());}
 public Deal updateDeal(Long id,DealDTO dto){return records.update(id,values(dto));}
 public Deal updateDealStage(Long id,String stage){return records.update(id,Collections.singletonMap("stage",stage));}
 public void deleteDeal(Long id){records.delete(id);}
 private Map<String,Object> values(DealDTO dto){Map<String,Object> result=json.convertValue(dto,new TypeReference<Map<String,Object>>(){});result.values().removeIf(Objects::isNull);return result;}
}
