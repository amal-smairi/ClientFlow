package com.crm.customer.entity;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import javax.persistence.*;
import javax.validation.constraints.*;
@Entity @Table(name="accounts") @lombok.Data @lombok.NoArgsConstructor
public class Account {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @NotBlank @Size(max=200) @Column(nullable=false,length=200) private String name;
 @Column(nullable=false,length=36) private String companyId;
 @Size(max=255) private String website;
 @Size(max=20) @Column(length=20) private String phone;
 @Size(max=100) @Column(length=100) private String industry;
 @DecimalMin("0") private BigDecimal annualRevenue;
 @Min(0) private Integer employeeCount;
 private Long parentAccountId;
 private Long assignedTo;
 private Long createdBy;
 @Size(max=1000) @Column(length=1000) private String billingAddress;
 @Size(max=1000) @Column(length=1000) private String shippingAddress;
 @Size(max=4000) @Column(length=4000) private String description;
 private boolean isDeleted;
 @Column(nullable=false) private boolean isSample=false;
 private LocalDateTime deletedAt;
 @Column(updatable=false) private LocalDateTime createdAt;
 private LocalDateTime updatedAt;
 @Version private long rowVersion;
 @PrePersist void create() { createdAt=LocalDateTime.now(ZoneOffset.UTC);updatedAt=createdAt; }
 @PreUpdate void update() { updatedAt=LocalDateTime.now(ZoneOffset.UTC); }
}
