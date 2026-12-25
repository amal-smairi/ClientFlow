package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_participants")
@Getter @Setter @NoArgsConstructor
public class ProcessParticipant {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false) private Long instanceId;
 @Column(nullable=false) private Long userId;
 private LocalDateTime createdAt;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);}
}
