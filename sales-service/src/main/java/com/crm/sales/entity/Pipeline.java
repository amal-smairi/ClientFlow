package com.crm.sales.entity;
import javax.persistence.*;
import java.time.*;
@Entity @Table(name="pipelines") @lombok.Data @lombok.NoArgsConstructor
public class Pipeline {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=36) private String companyId;
 @Column(nullable=false,length=100) private String name;
 private Long createdBy;
 private LocalDateTime createdAt;
 @Version private long rowVersion;
}
