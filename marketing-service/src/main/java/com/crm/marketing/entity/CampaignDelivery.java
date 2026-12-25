package com.crm.marketing.entity;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="campaign_deliveries",uniqueConstraints=@UniqueConstraint(name="uq_campaign_delivery",columnNames={"run_id","member_id"}))
@Getter @Setter @NoArgsConstructor
public class CampaignDelivery {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="company_id",nullable=false,length=36) private String companyId;
 @Column(name="run_id",nullable=false) private Long runId;
 @Column(name="member_id",nullable=false) private Long memberId;
 @Column(nullable=false,length=254) private String target;
 @Column(nullable=false,length=30) private String status="PENDING";
 @com.fasterxml.jackson.annotation.JsonIgnore @Column(length=2048) private String unsubscribeUrl;
 private Long deliveryId;
 @Column(length=500) private String error;
 private int attempts;
 private LocalDateTime availableAt,createdAt,updatedAt;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;if(availableAt==null)availableAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
