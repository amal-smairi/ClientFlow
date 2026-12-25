package com.crm.integration.entity;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="email_messages",uniqueConstraints=@UniqueConstraint(name="uq_email_message_key",columnNames={"companyId","idempotencyKey"}))
@Getter @Setter @NoArgsConstructor
public class EmailMessage {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false) private Long ownerUserId;
 @Column(nullable=false,length=120) private String idempotencyKey;
 @Column(nullable=false,length=64) private String requestHash;
 @Column(name="recipient",nullable=false,length=254) private String to;
 @Column(columnDefinition="TEXT") private String ccJson,bccJson;
 @Column(nullable=false,length=500) private String subject;
 @Column(nullable=false,columnDefinition="MEDIUMTEXT") private String body;
 private boolean html;
 @Column(length=30) private String referenceModule;
 private Long referenceId;
 private LocalDateTime scheduledAt;
 @Column(nullable=false,length=32) private String status="QUEUED";
 private Long deliveryId;
 @Column(length=500) private String error;
 private int attempts;
 private LocalDateTime availableAt,createdAt,updatedAt;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;if(availableAt==null)availableAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
