package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_jobs")
@Getter @Setter @NoArgsConstructor
public class ProcessJob {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false) private Long instanceId;
 private int sequence;
 private int stepIndex;
 @Column(nullable=false,length=64) private String stepKey;
 @Column(nullable=false,length=30) private String actionType;
 @Column(nullable=false,columnDefinition="LONGTEXT") private String paramsJson;
 @Column(columnDefinition="TEXT") private String conditionJson;
 @Column(nullable=false,length=30) private String status="PENDING";
 private int delaySeconds;
 private int attempts;
 private LocalDateTime availableAt,createdAt,updatedAt;
 @Column(length=500) private String output;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
