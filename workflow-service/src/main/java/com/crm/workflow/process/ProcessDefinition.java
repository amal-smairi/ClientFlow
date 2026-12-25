package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_definitions")
@Getter @Setter @NoArgsConstructor
public class ProcessDefinition {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false,length=200) private String name;
 @Column(nullable=false,length=20) private String kind;
 @Column(name="module_key",nullable=false,length=30) private String module;
 @Column(nullable=false,columnDefinition="LONGTEXT") private String definition;
 @Column(nullable=false,length=20) private String status="DRAFT";
 private int publishedVersion;
 private Long createdBy;
 private boolean deleted;
 private LocalDateTime createdAt,updatedAt;
 @Version private Long version;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt;}
 @PreUpdate protected void update(){updatedAt=LocalDateTime.now(ZoneOffset.UTC);}
}
