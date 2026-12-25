package com.crm.workflow.service;

import com.crm.common.events.DomainEventDeadLetterPublisher;
import com.crm.common.events.DomainEventMessage;
import com.crm.common.security.SystemDelegation;
import com.crm.workflow.dto.WorkflowTriggerDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class DomainEventKafkaListener {
    private final WorkflowEngine engine;
    private final SystemDelegation delegation;
    private final DomainEventDeadLetterPublisher deadLetters;
    private final ObjectMapper mapper;

    public DomainEventKafkaListener(
            WorkflowEngine engine,
            SystemDelegation delegation,
            DomainEventDeadLetterPublisher deadLetters,
            ObjectMapper mapper) {
        this.engine = engine;
        this.delegation = delegation;
        this.deadLetters = deadLetters;
        this.mapper = mapper;
    }

    @KafkaListener(
            topics = "${crm.kafka.domain-events-topic:crm.domain-events}",
            groupId = "crm-workflow",
            autoStartup = "${crm.kafka.consumer.enabled:false}")
    public void receive(ConsumerRecord<String, String> record) {
        try {
            DomainEventMessage message = mapper.readValue(record.value(), DomainEventMessage.class);
            message.validate();
            WorkflowTriggerDTO trigger = new WorkflowTriggerDTO();
            trigger.setCompanyId(message.getCompanyId());
            trigger.setEventId(message.getEventId());
            trigger.setEntityType(message.getEntityType());
            trigger.setEntityId(message.getEntityId());
            trigger.setTriggerEvent(message.getTriggerEvent());
            trigger.setData(message.getData());
            delegation.run(message.getCompanyId(), () -> engine.processEvent(trigger));
        } catch (IOException | RuntimeException failure) {
            deadLetters.publish(record.topic(), record.key(), record.value(), failure);
        }
    }
}
