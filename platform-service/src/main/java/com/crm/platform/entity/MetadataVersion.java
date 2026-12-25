package com.crm.platform.entity;
import javax.persistence.*;
import java.time.*;
@Entity @Table(name="crm_module_metadata_versions")
public class MetadataVersion {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=36) public String companyId;
 @Column(nullable=false) public Long metadataId;
 @Column(name="module_key",nullable=false,length=64) public String moduleKey;
 public int versionNumber;
 @Column(nullable=false,columnDefinition="LONGTEXT") public String schemaJson;
 public Long publishedBy;
 private LocalDateTime createdAt;
 public LocalDateTime getCreatedAt(){return createdAt;}
 @PrePersist public void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);}
}
