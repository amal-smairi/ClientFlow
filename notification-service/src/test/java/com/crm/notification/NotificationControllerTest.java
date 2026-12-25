package com.crm.notification;
import com.crm.notification.controller.NotificationController;
import com.crm.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
class NotificationControllerTest {
    @Test void headerKeyIsPersistedInWorkflowPayload(){NotificationService service=mock(NotificationService.class);when(service.sendFromWorkflow(anyMap())).thenReturn(Collections.singletonMap("status","DELIVERED"));new NotificationControllerForTest(service).controller.send(Collections.singletonMap("title","Reminder"),"evt-123/notification");verify(service).sendFromWorkflow(argThat(payload->"evt-123/notification".equals(payload.get("idempotencyKey"))));}
    @Test void mismatchedKeysAreRejectedBeforeDelivery(){NotificationService service=mock(NotificationService.class);Map<String,Object> payload=new HashMap<>();payload.put("idempotencyKey","other");assertThrows(IllegalArgumentException.class,()->new NotificationControllerForTest(service).controller.send(payload,"evt-123/notification"));verifyNoInteractions(service);}
    private static final class NotificationControllerForTest {
        private final NotificationController controller=new NotificationController();
        private NotificationControllerForTest(NotificationService service){org.springframework.test.util.ReflectionTestUtils.setField(controller,"notificationService",service);}
    }
}
