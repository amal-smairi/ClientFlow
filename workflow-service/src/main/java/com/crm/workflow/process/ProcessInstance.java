package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_instances")
@Getter @Setter @NoArgsConstructor
public class ProcessInstance {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false) private Long definitionId;
 private int publishedVersion;
 @Column(nullable=false,length=20) private String kind;
 @Column(name="module_key",nullable=false,length=30) private String module;
 @Column(nullable=false) private Long recordId;
 @Column(nullable=false) private Long createdBy;
 @Column(nullable=false,length=120) private String idempotencyKey;
 @Column(nullable=false,columnDefinition="LONGTEXT") private String contextJson;
 @Column(nullable=false,length=32) private String status;
 @Column(length=64) private String state;
 private int currentStage;
 private int sequence;
 @Column(length=500) private String error;
 private LocalDateTime createdAt,updatedAt;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
