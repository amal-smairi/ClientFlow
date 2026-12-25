package com.crm.analytics;
import com.crm.analytics.report.*;
import com.crm.analytics.entity.Report;
import com.crm.analytics.repository.ReportRepository;
import com.crm.common.api.ApiException;
import com.crm.common.events.DomainEvents;
import com.crm.common.security.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ReportServiceTest {
 private static Map<String,Object> map(Object... entries){Map<String,Object> map=new LinkedHashMap<>();for(int i=0;i<entries.length;i+=2)map.put(entries[i].toString(),entries[i+1]);return map;}
 private static Set<String> set(String... values){return new HashSet<>(Arrays.asList(values));}

 private final ReportRepository repository=mock(ReportRepository.class);private final ReportSource source=mock(ReportSource.class);private final DomainEvents events=mock(DomainEvents.class);private final ReportService service=new ReportService(repository,source,new ReportEngine(),new ObjectMapper(),events);
 private Actor actor(){return new Actor(7,"a",set("ROLE_USER"),set("VIEW_ANALYTICS"),null);}
 @Test void reportLookupAlwaysUsesAuthenticatedCompany(){try(ActorContext.Scope ignored=ActorContext.with(actor())){when(repository.findByIdAndCompanyIdAndIsDeletedFalse(3L,"a")).thenReturn(Optional.empty());assertThrows(ApiException.class,()->service.get(3));verify(repository).findByIdAndCompanyIdAndIsDeletedFalse(3L,"a");verifyNoInteractions(source);}}
 @Test void cannotEditOtherUsersReportOrForgeCompany(){Report report=new Report();report.setId(3L);report.setCreatedBy(9L);report.setData("{\"module\":\"leads\"}");try(ActorContext.Scope ignored=ActorContext.with(actor())){when(repository.findByIdAndCompanyIdAndIsDeletedFalse(3L,"a")).thenReturn(Optional.of(report));assertEquals(403,assertThrows(ApiException.class,()->service.update(3,map("name","Changed"))).getStatus());assertEquals(403,assertThrows(ApiException.class,()->service.create(map("companyId","b","name","Forged"))).getStatus());verifyNoInteractions(events);}}
}
