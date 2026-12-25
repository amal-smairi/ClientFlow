package com.crm.integration;
import com.crm.common.api.ApiException;
import com.crm.common.security.*;
import com.crm.integration.dto.ConnectionRequest;
import com.crm.integration.repository.ConnectionRepository;
import com.crm.integration.service.ConnectionService;
import org.junit.jupiter.api.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ConnectionServiceTest {
    private ActorContext.Scope scope;private ConnectionRepository repository;private ConnectionService service;
    @BeforeEach void setup(){scope=ActorContext.with(new Actor(7,"company-a",Collections.singleton("ROLE_ADMIN"),Collections.emptySet(),"test"));repository=mock(ConnectionRepository.class);when(repository.findByCompanyIdAndProvider(anyString(),anyString())).thenReturn(Optional.empty());when(repository.save(any())).thenAnswer(i->i.getArgument(0));service=new ConnectionService(repository,false,"localhost","","","");}
    @AfterEach void close(){scope.close();}
    @Test void allProvidersBeginDisconnected(){assertEquals(7,service.list().size());assertTrue(service.list().stream().allMatch(c->!c.isEnabled()&&"DISCONNECTED".equals(c.getState())));}
    @Test void sandboxStateNeverClaimsLiveConnection(){ConnectionRequest request=new ConnectionRequest();request.setEnabled(true);assertEquals("SANDBOX_READY",service.configure("SMTP",request).getState());}
    @Test void unavailableAdaptersCannotBeConnected(){ConnectionRequest request=new ConnectionRequest();request.setEnabled(true);assertThrows(IllegalArgumentException.class,()->service.configure("GOOGLE_CALENDAR",request));verify(repository,never()).save(any());}
    @Test void liveModeRequiresServerOptIn(){ConnectionRequest request=new ConnectionRequest();request.setEnabled(true);request.setMode("LIVE");assertThrows(IllegalArgumentException.class,()->service.configure("SMTP",request));verify(repository,never()).save(any());}
    @Test void ordinaryUsersCannotChangeConnections(){try(ActorContext.Scope ignored=ActorContext.with(new Actor(8,"company-a",Collections.singleton("ROLE_USER"),Collections.emptySet(),"user"))){assertEquals(403,assertThrows(ApiException.class,()->service.configure("SMTP",new ConnectionRequest())).getStatus());}verifyNoInteractions(repository);}
}
