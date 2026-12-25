package com.crm.common.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@edu.umd.cs.findbugs.annotations.SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "Spring manages the shared collaborators; retaining their references is intentional.")
public class OutboxDispatcher {
    private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final KafkaTemplate<String, String> kafka;
    private final String topic;
    private final boolean enabled;

    public OutboxDispatcher(
            JdbcTemplate jdbc,
            ObjectMapper mapper,
            KafkaTemplate<String, String> kafka,
            String topic,
            boolean enabled) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.kafka = kafka;
        this.topic = topic;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "5000", initialDelayString = "10000")
    public void dispatch() {
        if (!enabled) return;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT * FROM crm_outbox WHERE attempts < 5 AND available_at <= CURRENT_TIMESTAMP " +
                        "AND (status='PENDING' OR (status='PROCESSING' AND claimed_at < ?)) " +
                        "ORDER BY created_at LIMIT 20",
                Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2)));

        for (Map<String, Object> row : rows) {
            String id = row.get("id").toString();
            int claimed = jdbc.update(
                    "UPDATE crm_outbox SET status='PROCESSING',attempts=attempts+1,claimed_at=CURRENT_TIMESTAMP " +
                            "WHERE id=? AND attempts=? AND (status='PENDING' OR (status='PROCESSING' AND claimed_at < ?))",
                    id,
                    row.get("attempts"),
                    Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(2)));
            if (claimed == 0) continue;

            try {
                DomainEventMessage event = event(row, id);
                String payload = mapper.writeValueAsString(event);
                String key = event.getCompanyId() + ":" + event.getEntityType() + ":" + event.getEntityId();
                kafka.send(topic, key, payload).get(10, TimeUnit.SECONDS);
                jdbc.update("UPDATE crm_outbox SET status='DELIVERED',last_error=NULL WHERE id=?", id);
            } catch (RuntimeException | InterruptedException | ExecutionException | TimeoutException | IOException ex) {
                if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
                int attempts = ((Number) row.get("attempts")).intValue() + 1;
                long delaySeconds = Math.min(300, 5L * (1L << Math.min(attempts, 6)));
                log.error("Could not publish outbox event {} to Kafka; recording delivery failure.", id, ex);
                jdbc.update(
                        "UPDATE crm_outbox SET status=?,last_error=?,available_at=? WHERE id=?",
                        attempts >= 5 ? "FAILED" : "PENDING",
                        "Kafka event delivery unavailable; inspect Kafka and retry.",
                        Timestamp.valueOf(LocalDateTime.now(ZoneOffset.UTC).plusSeconds(delaySeconds)),
                        id);
            }
        }
    }

    private DomainEventMessage event(Map<String, Object> row, String id) throws java.io.IOException {
        DomainEventMessage event = new DomainEventMessage();
        event.setEventId(id);
        event.setCompanyId(row.get("company_id").toString());
        event.setEntityType(row.get("entity_type").toString());
        event.setEntityId(((Number) row.get("entity_id")).longValue());
        event.setTriggerEvent(row.get("trigger_event").toString());
        event.setData(mapper.readValue(
                row.get("data_json").toString(),
                mapper.getTypeFactory().constructMapType(Map.class, String.class, Object.class)));
        return event;
    }
}
