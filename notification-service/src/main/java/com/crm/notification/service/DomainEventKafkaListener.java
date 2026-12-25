package com.crm.notification.service;

import com.crm.common.events.DomainEventDeadLetterPublisher;
import com.crm.common.events.DomainEventMessage;
import com.crm.common.security.SystemDelegation;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class DomainEventKafkaListener {
    private final NotificationService notifications;
    private final SystemDelegation delegation;
    private final DomainEventDeadLetterPublisher deadLetters;
    private final ObjectMapper mapper;

    public DomainEventKafkaListener(
            NotificationService notifications,
            SystemDelegation delegation,
            DomainEventDeadLetterPublisher deadLetters,
            ObjectMapper mapper) {
        this.notifications = notifications;
        this.delegation = delegation;
        this.deadLetters = deadLetters;
        this.mapper = mapper;
    }

    @KafkaListener(
            topics = "${crm.kafka.domain-events-topic:crm.domain-events}",
            groupId = "crm-notifications",
            autoStartup = "${crm.kafka.consumer.enabled:false}")
    public void receive(ConsumerRecord<String, String> record) {
        try {
            DomainEventMessage event = mapper.readValue(record.value(), DomainEventMessage.class);
            event.validate();
            if (!"ASSIGNED".equals(event.getTriggerEvent()) && !"REMINDER_DUE".equals(event.getTriggerEvent())) {
                return;
            }
            Map<String, Object> payload = new LinkedHashMap<>(event.getData());
            payload.put("companyId", event.getCompanyId());
            payload.put("idempotencyKey", event.getEventId() + "/notification");
            payload.putIfAbsent("referenceType", event.getEntityType());
            payload.putIfAbsent("referenceId", event.getEntityId());
            delegation.run(event.getCompanyId(), () -> notifications.sendFromWorkflow(payload));
        } catch (IOException | RuntimeException failure) {
            deadLetters.publish(record.topic(), record.key(), record.value(), failure);
        }
    }
}
