package com.crm.workflow.entity;
import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;
@Entity @Data @Table(name="workflow_events",uniqueConstraints=@UniqueConstraint(name="uq_workflow_event",columnNames={"companyId","eventId"}))
public class WorkflowEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=36) private String companyId;
    @Column(nullable=false,length=120) private String eventId;
    @Column(nullable=false,length=64) private String payloadHash;
    private LocalDateTime receivedAt;
    @PrePersist public void received(){receivedAt=LocalDateTime.now(java.time.ZoneOffset.UTC);}
}
