package com.crm.platform.entity;
import javax.persistence.*;import java.time.*;
@Entity @Table(name="public_inquiries")
public class PublicInquiry {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(nullable=false,length=36) public String companyId;
 @Column(length=100) public String firstName;
 @Column(length=100) public String lastName;
 @Column(length=254) public String email;
 @Column(length=200) public String subject;
 @Column(length=8000) public String message;
 public boolean consent;
 public LocalDateTime createdAt;
}
