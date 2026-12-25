package com.crm.customer.entity;
import java.time.LocalDateTime;
import javax.persistence.*;
@Entity @Table(name="lead_conversion_jobs",uniqueConstraints={
 @UniqueConstraint(name="uq_conversion_lead",columnNames={"company_id","lead_id"}),
 @UniqueConstraint(name="uq_conversion_key",columnNames={"company_id","idempotency_key"})})
@lombok.Data @lombok.NoArgsConstructor
public class LeadConversionJob {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="company_id",nullable=false,length=36) private String companyId;
 @Column(name="lead_id",nullable=false) private Long leadId;
 @Column(name="idempotency_key",nullable=false,length=100) private String idempotencyKey;
 @Column(nullable=false,length=64) private String requestHash;
 @Column(nullable=false,columnDefinition="TEXT") private String requestJson;
 @Column(nullable=false) private Long ownerId;
 private Long accountId;
 private Long contactId;
 private Long dealId;
 @Column(nullable=false,length=20) private String status;
 @Column(length=500) private String error;
 private LocalDateTime createdAt;
 private LocalDateTime updatedAt;
 private LocalDateTime attemptedAt;
 @Version private long rowVersion;
}
