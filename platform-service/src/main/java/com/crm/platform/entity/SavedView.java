package com.crm.platform.entity;
import javax.persistence.*;
@Entity @Table(name="saved_views",uniqueConstraints=@UniqueConstraint(columnNames={"company_id","owner_id","module_key","name"}))
public class SavedView {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(name="company_id",nullable=false,length=36) public String companyId;
 @Column(name="owner_id",nullable=false) public long ownerId;
 @Column(name="module_key",nullable=false,length=64) public String module;
 @Column(nullable=false,length=100) public String name;
 @Column(columnDefinition="LONGTEXT") public String configuration;
}
