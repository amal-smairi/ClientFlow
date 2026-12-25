package com.crm.marketing.entity;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="campaign_members",uniqueConstraints=@UniqueConstraint(name="uq_campaign_member",columnNames={"company_id","campaign_id","module_key","record_id"}))
@Getter @Setter @NoArgsConstructor
public class CampaignMember {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="company_id",nullable=false,length=36) private String companyId;
 @Column(name="campaign_id",nullable=false) private Long campaignId;
 @Column(name="module_key",nullable=false,length=20) private String module;
 @Column(name="record_id",nullable=false) private Long recordId;
 @Column(nullable=false,length=254) private String email;
 @Column(length=300) private String displayName;
 @Column(nullable=false,length=20) private String status="ACTIVE";
 private LocalDateTime createdAt,updatedAt;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
