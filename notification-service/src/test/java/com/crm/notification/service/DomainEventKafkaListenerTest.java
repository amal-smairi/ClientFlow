package com.crm.notification.service;

import com.crm.common.events.DomainEventDeadLetterPublisher;
import com.crm.common.security.SystemDelegation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class DomainEventKafkaListenerTest {
    private final NotificationService notifications = mock(NotificationService.class);
    private final SystemDelegation delegation = mock(SystemDelegation.class);
    private final DomainEventDeadLetterPublisher deadLetters = mock(DomainEventDeadLetterPublisher.class);
    private final DomainEventKafkaListener listener =
            new DomainEventKafkaListener(notifications, delegation, deadLetters, new ObjectMapper());

    @Test
    void ignoresEventsThatDoNotCreateNotifications() {
        listener.receive(new ConsumerRecord<>("crm.domain-events", 0, 0L, "company-1:LEAD:2",
                "{\"eventId\":\"event-1\",\"companyId\":\"company-1\",\"entityType\":\"LEAD\"," +
                        "\"entityId\":2,\"triggerEvent\":\"CREATED\",\"data\":{}}"));

        verifyNoInteractions(notifications, delegation, deadLetters);
    }

    @Test
    void publishesAssignmentNotificationWithStableIdempotencyKey() {
        doAnswer(invocation -> {
            invocation.<Runnable>getArgument(1).run();
            return null;
        }).when(delegation).run(eq("company-1"), any(Runnable.class));

        listener.receive(new ConsumerRecord<>("crm.domain-events", 0, 0L, "company-1:LEAD:2",
                "{\"eventId\":\"event-1\",\"companyId\":\"company-1\",\"entityType\":\"LEAD\"," +
                        "\"entityId\":2,\"triggerEvent\":\"ASSIGNED\",\"data\":{\"recipientUserId\":7,\"title\":\"Lead assigned\"}}"));

        verify(notifications).sendFromWorkflow(org.mockito.ArgumentMatchers.argThat(payload ->
                "event-1/notification".equals(payload.get("idempotencyKey"))
                        && "company-1".equals(payload.get("companyId"))
                        && Long.valueOf(2).equals(payload.get("referenceId"))));
        verify(deadLetters, never()).publish(any(), any(), any(), any());
    }
}
