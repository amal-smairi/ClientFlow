package com.crm.sales.entity;
import javax.persistence.*;
@Entity @Table(name="deal_creation_keys",uniqueConstraints=@UniqueConstraint(name="uq_deal_request",columnNames={"company_id","request_key"})) @lombok.Data @lombok.NoArgsConstructor
public class DealCreationKey {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="company_id",nullable=false,length=36) private String companyId;
 @Column(name="request_key",nullable=false,length=100) private String requestKey;
 @Column(nullable=false,length=64) private String requestHash;
 @Column(nullable=false) private Long dealId;
}
