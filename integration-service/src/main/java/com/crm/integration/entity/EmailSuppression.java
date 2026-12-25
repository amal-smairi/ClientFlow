package com.crm.integration.entity;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="email_suppressions",uniqueConstraints=@UniqueConstraint(name="uq_email_suppression",columnNames={"companyId","email"}))
@Getter @Setter @NoArgsConstructor
public class EmailSuppression {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false,length=254) private String email;
 @Column(nullable=false,length=100) private String reason;
 private Long createdBy;
 private LocalDateTime createdAt;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);}
}
