package com.crm.workflow.process;
import javax.persistence.*;
import java.time.*;
import lombok.*;
@Entity @Table(name="process_versions")
@Getter @Setter @NoArgsConstructor
public class ProcessVersion {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(name="definition_id",nullable=false) private Long definitionId;
 @Column(name="version_number",nullable=false) private int versionNumber;
 @Column(nullable=false,columnDefinition="LONGTEXT") private String definition;
 private Long publishedBy;
 private LocalDateTime createdAt;
 @PrePersist protected void create(){createdAt=LocalDateTime.now(ZoneOffset.UTC);}
}
