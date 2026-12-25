package com.crm.customer.entity;

import java.time.LocalDateTime;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.Index;
import javax.persistence.PreUpdate;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "activities", indexes = {
        @Index(name = "idx_activity_company_id", columnList = "companyId"),
        @Index(name = "idx_activity_type", columnList = "type"),
        @Index(name = "idx_activity_customer_id", columnList = "customerId"),
        @Index(name = "idx_activity_lead_id", columnList = "leadId")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Activity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ActivityType type;

    @Column(nullable = false, length = 300)
    private String description;

    private Long customerId;
    @javax.validation.constraints.NotBlank
    @javax.validation.constraints.Size(max=200)
    @Column(length=200) private String subject;
    @Enumerated(EnumType.STRING) @Column(length=20) private ActivityStatus status=ActivityStatus.NOT_STARTED;
    @Enumerated(EnumType.STRING) @Column(length=16) private Priority priority=Priority.NORMAL;
    private Long assignedTo;
    private Long createdBy;
    private LocalDateTime endTime;
    private java.time.LocalDate dueDate;
    private LocalDateTime reminderAt;
    private LocalDateTime reminderSentAt;
    private LocalDateTime completedAt;
    private Long nextOccurrenceId;
    @Enumerated(EnumType.STRING) @Column(length=16) private Recurrence recurrence=Recurrence.NONE;
    @javax.persistence.Version private long rowVersion;
    public enum ActivityStatus { NOT_STARTED, IN_PROGRESS, COMPLETED, CANCELLED }
    public enum Priority { LOW, NORMAL, HIGH, HIGHEST }
    public enum Recurrence { NONE, DAILY, WEEKLY, MONTHLY }


    private Long performedBy; // User ID from auth-service

    @Column(length = 20)
    private String phoneNumber;

    private Long leadId;

    @Column(length = 36)
    private String companyId;

    private boolean isDeleted = false;
    @javax.persistence.Column(nullable=false)
    private boolean isSample = false;
    private LocalDateTime deletedAt;

    @Column(updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    // Phone Call Specific Fields
    private LocalDateTime startTime;
    private Integer duration; // in seconds
    private String outcome; // e.g., Answered, Missed, Voicemail
    private String direction; // INBOUND, OUTBOUND
    private String recordingUrl;

    @PrePersist
    protected void onCreate() {
        if(subject==null||subject.trim().isEmpty()) subject=description==null?"Activity":description.substring(0,Math.min(200,description.length()));
        if(description==null||description.trim().isEmpty())description=subject;
        createdAt = LocalDateTime.now(java.time.ZoneOffset.UTC);
        if (startTime == null) {
            startTime = LocalDateTime.now(java.time.ZoneOffset.UTC);
        }
        updatedAt = LocalDateTime.now(java.time.ZoneOffset.UTC);
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now(java.time.ZoneOffset.UTC);
    }

    public enum ActivityType {
        CALL, EMAIL, MEETING, NOTE, TASK
    }
}
