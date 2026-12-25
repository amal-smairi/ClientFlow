package com.crm.workflow;
import com.crm.common.security.SystemDelegation;
import com.crm.workflow.client.*;
import com.crm.workflow.entity.WorkflowLog;
import com.crm.workflow.repository.WorkflowLogRepository;
import com.crm.workflow.service.WorkflowJobRunner;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Callable;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class WorkflowJobRunnerTest {
    private WorkflowLogRepository repository;private NotificationClient notifications;private WorkflowJobRunner runner;private WorkflowLog log;
    @BeforeEach void setup() throws Exception {repository=mock(WorkflowLogRepository.class);notifications=mock(NotificationClient.class);SystemDelegation delegation=mock(SystemDelegation.class);when(delegation.call(anyString(),any())).thenAnswer(i->((Callable<?>)i.getArgument(1)).call());runner=new WorkflowJobRunner(repository,notifications,mock(IntegrationClient.class),new ObjectMapper(),delegation);log=new WorkflowLog();log.setId(4L);log.setCompanyId("company-a");log.setActionType("SEND_NOTIFICATION");log.setRuleName("Follow up");log.setEntityType("LEAD");log.setEntityId(7L);log.setInputData("{\"assignedTo\":9,\"name\":\"Alice \\\"example\\\"\"}");log.setActionParams("{\"message\":\"Hello {{name}}\",\"recipientUserId\":\"{{assignedTo}}\"}");log.setAvailableAt(LocalDateTime.now(java.time.ZoneOffset.UTC).minusSeconds(1));when(repository.findForUpdate(4L)).thenReturn(Optional.of(log));}
    @Test void deliversOnceAndUsesTypedTemplateValues(){when(notifications.sendNotification(anyMap())).thenAnswer(i->{Map<?,?> payload=i.getArgument(0);assertEquals(9,payload.get("recipientUserId"));assertEquals("workflow:4",payload.get("idempotencyKey"));assertTrue(payload.get("message").toString().contains("Alice"));return Collections.singletonMap("status","DELIVERED");});runner.execute(4L);runner.execute(4L);assertEquals(WorkflowLog.ExecutionStatus.SUCCESS,log.getStatus());verify(notifications,times(1)).sendNotification(anyMap());}
    @Test void sandboxResultIsNeverReportedAsLiveSuccess(){when(notifications.sendNotification(anyMap())).thenReturn(Collections.singletonMap("status","SANDBOX_VALIDATED"));runner.execute(4L);assertEquals(WorkflowLog.ExecutionStatus.SANDBOX_VALIDATED,log.getStatus());}
    @Test void uncertainDeliveryRequiresReviewWithoutAutomaticRetry(){when(notifications.sendNotification(anyMap())).thenReturn(Collections.singletonMap("status","DELIVERY_UNKNOWN"));runner.execute(4L);assertEquals(WorkflowLog.ExecutionStatus.FAILED,log.getStatus());assertTrue(log.getOutputData().contains("review"));}
    @Test void futureExecutionDoesNotRun(){log.setAvailableAt(LocalDateTime.now(java.time.ZoneOffset.UTC).plusDays(1));runner.execute(4L);verifyNoInteractions(notifications);assertEquals(WorkflowLog.ExecutionStatus.PENDING,log.getStatus());}
    @Test void transientFailureSchedulesBoundedRetry(){when(notifications.sendNotification(anyMap())).thenThrow(new IllegalStateException("Unavailable"));runner.execute(4L);assertEquals(WorkflowLog.ExecutionStatus.RETRYING,log.getStatus());assertTrue(log.getAvailableAt().isAfter(LocalDateTime.now(java.time.ZoneOffset.UTC)));log.setAttempts(2);log.setAvailableAt(LocalDateTime.now(java.time.ZoneOffset.UTC).minusSeconds(1));runner.execute(4L);assertEquals(WorkflowLog.ExecutionStatus.FAILED,log.getStatus());}
}
