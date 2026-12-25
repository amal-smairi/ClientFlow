package com.crm.analytics;
import com.crm.analytics.report.ReportSource;
import com.crm.analytics.service.DashboardService;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class DashboardServiceTest {
 @Test void unavailableServicesNeverBecomeZeroMetrics(){ReportSource source=mock(ReportSource.class);when(source.fetch(anyString(),isNull())).thenThrow(new ApiException(503,"OFFLINE","Source unavailable"));DashboardService service=new DashboardService(source);try(ActorContext.Scope ignored=ActorContext.with(new Actor(1,"a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),null))){Map<String,Object> dashboard=service.getDashboard("a","UTC",null);assertNull(dashboard.get("totalLeads"));assertNull(dashboard.get("totalCustomers"));assertNull(dashboard.get("totalRevenue"));assertNull(dashboard.get("openTickets"));assertEquals(5,((List<?>)dashboard.get("errors")).size());}}
 @Test void refusesForgedCompanyBeforeSourceFetch(){ReportSource source=mock(ReportSource.class);DashboardService service=new DashboardService(source);try(ActorContext.Scope ignored=ActorContext.with(new Actor(1,"a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),null))){assertEquals(403,assertThrows(ApiException.class,()->service.getDashboard("b")).getStatus());verifyNoInteractions(source);}}
}
