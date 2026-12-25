package com.crm.auth.entity;
import java.time.LocalDateTime;
import javax.persistence.*;
@Entity @Table(name="auth_recovery_tokens") @lombok.Getter @lombok.Setter
public class PasswordResetToken {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(nullable=false,unique=true,length=64) private String tokenHash;
    @Column(nullable=false) private Long userId;
    @Column(nullable=false,length=16) private String purpose;
    @Column(nullable=false) private LocalDateTime createdAt;
    @Column(nullable=false) private LocalDateTime expiresAt;
    private LocalDateTime usedAt;
}
