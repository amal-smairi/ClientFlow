package com.crm.platform.entity;
import javax.persistence.*;
@Entity @Table(name="organizations")
public class Organization {
 @Id @Column(length=36) public String companyId;
 @Column(nullable=false,length=200) public String name;
 @Column(length=30) public String phone;
 public Integer employeeCount;
 @Column(length=80) public String timeZone;
 @Column(length=40) public String language;
 @Column(length=3) public String currency;
 public boolean onboardingCompleted;
 @Column(columnDefinition="LONGTEXT") public String setupSteps;
 public String sampleDataState;
 @Version public long version;
}
