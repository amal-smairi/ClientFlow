package com.crm.sales.entity;
import javax.persistence.*;
import java.time.*;
import java.math.*;
@Entity @Table(name="deal_stage_history") @lombok.Data @lombok.NoArgsConstructor
public class DealStageHistory {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 private Long dealId;
 private Long pipelineId;
 @Column(length=36) private String companyId;
 @Column(length=30) private String fromStage;
 @Column(length=30) private String toStage;
 private Long changedBy;
 private LocalDateTime changedAt;
 @Column(precision=28,scale=8) private BigDecimal value;
 private Integer probability;
 @Column(length=3) private String currency;
}
