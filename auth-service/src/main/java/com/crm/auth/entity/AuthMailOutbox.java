package com.crm.auth.entity;
import java.time.LocalDateTime;
import javax.persistence.*;
@Entity @Table(name="auth_mail_outbox") @lombok.Getter @lombok.Setter
public class AuthMailOutbox {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,length=100) private String recipient;
    @Column(nullable=false,length=36) private String companyId;
    @Column(nullable=false,columnDefinition="TEXT") private String encryptedPayload;
    @Column(nullable=false,length=16) private String status="PENDING";
    @Column(nullable=false) private int attempts;
    @Column(nullable=false) private LocalDateTime createdAt;
    @Column(nullable=false) private LocalDateTime nextAttemptAt;
    @Column(nullable=false) private LocalDateTime expiresAt;
    private LocalDateTime sentAt;
    @Column(length=200) private String errorMessage;
}
