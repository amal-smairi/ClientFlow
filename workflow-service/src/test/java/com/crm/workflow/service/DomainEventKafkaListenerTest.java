package com.crm.workflow.service;

import com.crm.common.events.DomainEventDeadLetterPublisher;
import com.crm.common.security.SystemDelegation;
import com.crm.workflow.dto.WorkflowTriggerDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class DomainEventKafkaListenerTest {
    private final WorkflowEngine engine = mock(WorkflowEngine.class);
    private final SystemDelegation delegation = mock(SystemDelegation.class);
    private final DomainEventDeadLetterPublisher deadLetters = mock(DomainEventDeadLetterPublisher.class);
    private final DomainEventKafkaListener listener =
            new DomainEventKafkaListener(engine, delegation, deadLetters, new ObjectMapper());

    @Test
    void processesDomainEventInsideCompanyDelegation() {
        doAnswer(invocation -> {
            invocation.<Runnable>getArgument(1).run();
            return null;
        }).when(delegation).run(eq("company-1"), any(Runnable.class));

        listener.receive(new ConsumerRecord<>("crm.domain-events", 0, 0L, "company-1:LEAD:2",
                "{\"eventId\":\"event-1\",\"companyId\":\"company-1\",\"entityType\":\"LEAD\"," +
                        "\"entityId\":2,\"triggerEvent\":\"CREATED\",\"data\":{\"name\":\"Ada\"}}"));

        verify(engine).processEvent(org.mockito.ArgumentMatchers.argThat(trigger ->
                "event-1".equals(trigger.getEventId())
                        && "company-1".equals(trigger.getCompanyId())
                        && "LEAD".equals(trigger.getEntityType())
                        && Long.valueOf(2).equals(trigger.getEntityId())
                        && "CREATED".equals(trigger.getTriggerEvent())
                        && "Ada".equals(trigger.getData().get("name"))));
        verify(delegation).run(eq("company-1"), any(Runnable.class));
        verifyNoInteractions(deadLetters);
    }

    @Test
    void sendsMalformedEventToDeadLetterTopic() {
        ConsumerRecord<String, String> record =
                new ConsumerRecord<>("crm.domain-events", 0, 0L, "company-1:LEAD:2", "{");

        listener.receive(record);

        verify(deadLetters).publish(eq("crm.domain-events"), eq(record.key()), eq(record.value()), any(Throwable.class));
        verifyNoInteractions(engine, delegation);
    }
}
