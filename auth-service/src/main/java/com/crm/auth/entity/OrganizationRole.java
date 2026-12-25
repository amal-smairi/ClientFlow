package com.crm.auth.entity;
import javax.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="identity_organization_roles") @lombok.Data @lombok.NoArgsConstructor
public class OrganizationRole {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false,length=100) private String name;
 private Long parentId;
 private boolean isDeleted;
 private Long createdBy;
 private LocalDateTime createdAt;
 private LocalDateTime updatedAt;
 @Version private long rowVersion;
}
