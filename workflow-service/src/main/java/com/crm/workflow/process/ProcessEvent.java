package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_events")
@Getter @Setter @NoArgsConstructor
public class ProcessEvent {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 private Long definitionId,instanceId,actorUserId;
 @Column(nullable=false,length=40) private String action;
 @Column(length=500) private String message;
 private LocalDateTime createdAt;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);}
}
