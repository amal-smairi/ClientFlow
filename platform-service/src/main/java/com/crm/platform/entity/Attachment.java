package com.crm.platform.entity;
import javax.persistence.*;import java.time.*;
@Entity @Table(name="record_attachments",indexes=@Index(name="idx_attachment_scope",columnList="company_id,module_key,record_id"))
public class Attachment {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(name="company_id",nullable=false,length=36) public String companyId;
 @Column(name="module_key",nullable=false,length=64) public String module;
 @Column(name="record_id",nullable=false) public long recordId;
 public long createdBy;
 @Column(length=200,nullable=false) public String name;
 @Column(length=100) public String contentType;
 @Column(length=80,nullable=false) public String storageKey;
 public long size;
 public LocalDateTime createdAt;
}
