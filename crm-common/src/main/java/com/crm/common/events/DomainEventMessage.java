package com.crm.common.events;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public class DomainEventMessage {
    private String eventId;
    private String companyId;
    private String entityType;
    private Long entityId;
    private String triggerEvent;
    private Map<String, Object> data = new LinkedHashMap<>();

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getCompanyId() { return companyId; }
    public void setCompanyId(String companyId) { this.companyId = companyId; }
    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public Long getEntityId() { return entityId; }
    public void setEntityId(Long entityId) { this.entityId = entityId; }
    public String getTriggerEvent() { return triggerEvent; }
    public void setTriggerEvent(String triggerEvent) { this.triggerEvent = triggerEvent; }
    public Map<String, Object> getData() {
        return data == null ? Collections.emptyMap() : Collections.unmodifiableMap(data);
    }
    public void setData(Map<String, Object> data) {
        this.data = data == null ? new LinkedHashMap<>() : new LinkedHashMap<>(data);
    }

    public void validate() {
        if (eventId == null || eventId.trim().isEmpty() || eventId.length() > 120
                || !eventId.matches("[A-Za-z0-9_.:-]+")) {
            throw new IllegalArgumentException("Domain event has an invalid eventId.");
        }
        if (companyId == null || companyId.trim().isEmpty()) {
            throw new IllegalArgumentException("Domain event is missing companyId.");
        }
        if (entityType == null || !entityType.matches("[A-Z][A-Z0-9_]{0,49}")) {
            throw new IllegalArgumentException("Domain event has an invalid entityType.");
        }
        if (entityId == null || entityId < 1) {
            throw new IllegalArgumentException("Domain event has an invalid entityId.");
        }
        if (triggerEvent == null || !triggerEvent.matches("[A-Z][A-Z0-9_]{0,49}")) {
            throw new IllegalArgumentException("Domain event has an invalid triggerEvent.");
        }
    }
}
