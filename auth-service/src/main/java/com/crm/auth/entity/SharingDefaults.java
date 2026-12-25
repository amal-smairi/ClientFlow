package com.crm.auth.entity;
import javax.persistence.*;
@Entity @Table(name="identity_sharing_defaults") @lombok.Data @lombok.NoArgsConstructor
public class SharingDefaults {
 @Id @Column(length=36) private String companyId;
 @Column(nullable=false,columnDefinition="TEXT") private String configurationJson;
 @Version private long rowVersion;
}
