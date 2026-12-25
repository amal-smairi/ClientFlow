package com.crm.integration.entity;
import lombok.Data;
import javax.persistence.*;
import java.time.LocalDateTime;
@Entity @Data
@Table(name="integration_connections",uniqueConstraints=@UniqueConstraint(name="uq_connection_company_provider",columnNames={"companyId","provider"}))
public class IntegrationConnection {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=36) private String companyId;
    @Column(nullable=false,length=40) private String provider;
    private String label;
    @Column(nullable=false,length=16) private String mode="SANDBOX";
    @Column(nullable=false,length=32) private String state="DISCONNECTED";
    private boolean enabled;
    private LocalDateTime lastTestedAt;
    @Column(length=500) private String lastError;
    private LocalDateTime updatedAt;
    @Version private Long version;
    @PrePersist @PreUpdate public void changed() { updatedAt=LocalDateTime.now(java.time.ZoneOffset.UTC); }
}
