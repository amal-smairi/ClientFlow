package com.crm.platform.entity;
import javax.persistence.*;
import java.time.*;
@Entity @Table(name="crm_module_metadata")
public class MetadataModule {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=36) public String companyId;
 @Column(name="module_key",nullable=false,length=64) public String moduleKey;
 @Column(nullable=false,length=200) public String label;
 @Column(name="module_group",nullable=false,length=40) public String group;
 @Column(nullable=false,length=30) public String permission;
 public boolean coreOverlay;
 @Column(nullable=false,length=20) public String status="DRAFT";
 @Column(nullable=false,columnDefinition="LONGTEXT") public String draftJson;
 @Column(columnDefinition="LONGTEXT") public String publishedJson;
 public int publishedVersion;
 public Long createdBy,publishedBy;
 private LocalDateTime createdAt,updatedAt;
 public LocalDateTime getCreatedAt(){return createdAt;}
 public LocalDateTime getUpdatedAt(){return updatedAt;}
 @Version public Long version;
 @PrePersist public void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;}
 @PreUpdate public void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
