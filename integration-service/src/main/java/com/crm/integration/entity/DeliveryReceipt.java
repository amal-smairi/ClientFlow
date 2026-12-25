package com.crm.integration.entity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;
@Entity @Data
@Table(name="integration_deliveries",uniqueConstraints=@UniqueConstraint(name="uq_delivery_company_key",columnNames={"companyId","idempotencyKey"}))
public class DeliveryReceipt {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @JsonIgnore @Column(nullable=false,length=36) private String companyId;
    @Column(nullable=false,length=190) private String idempotencyKey;
    @JsonIgnore @Column(nullable=false,length=64) private String requestHash;
    @Column(nullable=false,length=40) private String provider;
    @Column(nullable=false,length=32) private String status="PENDING";
    private String target;
    @Column(length=500) private String errorMessage;
    private Integer httpStatus;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
    @PrePersist public void created() { createdAt=LocalDateTime.now(java.time.ZoneOffset.UTC); }
}
