package com.crm.marketing.entity;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="campaign_suppressions",uniqueConstraints=@UniqueConstraint(name="uq_campaign_suppression",columnNames={"companyId","email"}))
@Getter @Setter @NoArgsConstructor
public class CampaignSuppression {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false,length=254) private String email;
 @Column(nullable=false,length=20) private String status="PENDING";
 private int attempts;
 private LocalDateTime availableAt,createdAt,registeredAt;
 @Column(length=500) private String error;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);if(availableAt==null)availableAt=createdAt;}
}
