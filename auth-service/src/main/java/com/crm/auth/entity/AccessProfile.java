package com.crm.auth.entity;
import javax.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="identity_access_profiles") @lombok.Data @lombok.NoArgsConstructor
public class AccessProfile {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false,length=100) private String name;
 @Column(length=1000) private String description;
 @Column(nullable=false,columnDefinition="TEXT") private String permissionsJson;
 @Column(nullable=false,columnDefinition="TEXT") private String fieldPermissionsJson;
 private boolean isDeleted;
 private Long createdBy;
 private LocalDateTime createdAt;
 private LocalDateTime updatedAt;
 @Version private long rowVersion;
}
