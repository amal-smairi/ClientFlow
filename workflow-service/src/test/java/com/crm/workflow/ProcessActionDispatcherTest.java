package com.crm.workflow;
import com.crm.workflow.process.*;
import com.crm.workflow.service.PayloadRenderer;
import com.crm.workflow.client.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ProcessActionDispatcherTest {
 @Test void notificationPreservesNumericOwnerAndStableKey(){NotificationClient notifications=mock(NotificationClient.class);IntegrationClient integrations=mock(IntegrationClient.class);ProcessActionDispatcher dispatcher=new ProcessActionDispatcher(new PayloadRenderer(new ObjectMapper()),notifications,integrations);ProcessInstance instance=new ProcessInstance();instance.setCompanyId("a");instance.setModule("leads");instance.setRecordId(11L);ProcessJob job=new ProcessJob();job.setId(31L);job.setActionType("SEND_NOTIFICATION");job.setParamsJson("{\"recipientUserId\":\"{{record.assignedTo}}\",\"title\":\"Call {{record.firstName}}\",\"message\":\"Review the lead\",\"idempotencyKey\":\"caller-controlled\"}");Map<String,Object> record=new LinkedHashMap<>();record.put("assignedTo",7L);record.put("firstName","Sri \"Williams\"");dispatcher.execute(instance,job,Collections.singletonMap("record",record));@SuppressWarnings("unchecked") ArgumentCaptor<Map<String,Object>> capture=ArgumentCaptor.forClass(Map.class);verify(notifications).sendNotification(capture.capture());assertEquals(7L,capture.getValue().get("recipientUserId"));assertEquals("process:31",capture.getValue().get("idempotencyKey"));assertEquals("Call Sri \"Williams\"",capture.getValue().get("title"));assertEquals("a",capture.getValue().get("companyId"));verifyNoInteractions(integrations);}
 @Test void persistedUnknownActionStillCannotExecute(){NotificationClient notifications=mock(NotificationClient.class);IntegrationClient integrations=mock(IntegrationClient.class);ProcessActionDispatcher dispatcher=new ProcessActionDispatcher(new PayloadRenderer(new ObjectMapper()),notifications,integrations);ProcessJob job=new ProcessJob();job.setActionType("UPDATE_RECORD");job.setId(31L);job.setParamsJson("{}");assertThrows(IllegalArgumentException.class,()->dispatcher.execute(new ProcessInstance(),job,Collections.emptyMap()));verifyNoInteractions(notifications,integrations);}
}
