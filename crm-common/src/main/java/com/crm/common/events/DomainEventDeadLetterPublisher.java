package com.crm.common.events;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "Spring manages the shared collaborators; retaining their references is intentional.")
public class DomainEventDeadLetterPublisher {
    private static final Logger log = LoggerFactory.getLogger(DomainEventDeadLetterPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper mapper;

    public DomainEventDeadLetterPublisher(KafkaTemplate<String, String> kafka, ObjectMapper mapper) {
        this.kafka = kafka;
        this.mapper = mapper;
    }

    public void publish(String topic, String key, String payload, Throwable failure) {
        Map<String, Object> deadLetter = new LinkedHashMap<>();
        deadLetter.put("originalTopic", topic);
        deadLetter.put("messageKey", key);
        deadLetter.put("payload", payload);
        deadLetter.put("failure", failure.getClass().getSimpleName());
        deadLetter.put("failedAt", Instant.now().toString());

        try {
            kafka.send(topic + ".DLT", key, mapper.writeValueAsString(deadLetter))
                    .get(10, TimeUnit.SECONDS);
            log.error("Domain event sent to dead-letter topic {}.DLT (key {}).", topic, key, failure);
        } catch (JsonProcessingException | InterruptedException | ExecutionException | TimeoutException ex) {
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("Could not publish failed domain event to its dead-letter topic.", ex);
        }
    }
}
