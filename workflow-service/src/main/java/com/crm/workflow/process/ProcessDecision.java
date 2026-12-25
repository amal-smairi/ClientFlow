package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_decisions")
@Getter @Setter @NoArgsConstructor
public class ProcessDecision {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false) private Long instanceId;
 @Column(nullable=false,length=64) private String stageKey;
 @Column(nullable=false) private Long userId;
 @Column(nullable=false,length=20) private String decision;
 @Column(length=1000) private String comment;
 private LocalDateTime createdAt;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);}
}
