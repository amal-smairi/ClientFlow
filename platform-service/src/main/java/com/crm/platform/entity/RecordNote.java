package com.crm.platform.entity;
import javax.persistence.*;import java.time.*;
@Entity @Table(name="record_notes",indexes=@Index(name="idx_note_scope",columnList="company_id,module_key,record_id"))
public class RecordNote {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(name="company_id",nullable=false,length=36) public String companyId;
 @Column(name="module_key",nullable=false,length=64) public String module;
 @Column(name="record_id",nullable=false) public long recordId;
 public long createdBy;
 @Column(length=16000,nullable=false) public String content;
 public LocalDateTime createdAt;
}
