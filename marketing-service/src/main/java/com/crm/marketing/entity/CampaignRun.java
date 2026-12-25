package com.crm.marketing.entity;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="campaign_runs",uniqueConstraints=@UniqueConstraint(name="uq_campaign_run_key",columnNames={"company_id","campaign_id","idempotency_key"}))
@Getter @Setter @NoArgsConstructor
public class CampaignRun {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="company_id",nullable=false,length=36) private String companyId;
 @Column(name="campaign_id",nullable=false) private Long campaignId;
 private Long createdBy;
 @Column(name="idempotency_key",nullable=false,length=120) private String idempotencyKey;
 @Column(nullable=false,length=64) private String requestHash;
 @Column(nullable=false,length=200) private String subject;
 @Column(nullable=false,columnDefinition="TEXT") private String body;
 @Column(nullable=false,length=30) private String status="QUEUED";
 private LocalDateTime scheduledAt;
 private LocalDateTime createdAt,updatedAt;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
