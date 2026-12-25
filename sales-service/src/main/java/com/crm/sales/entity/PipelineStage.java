package com.crm.sales.entity;
import javax.persistence.*;
@Entity @Table(name="pipeline_stages",uniqueConstraints=@UniqueConstraint(name="uq_pipeline_stage",columnNames={"pipeline_id","code"})) @lombok.Data @lombok.NoArgsConstructor
public class PipelineStage {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="pipeline_id",nullable=false) private Long pipelineId;
 @Column(nullable=false,length=30) private String code;
 @Column(nullable=false,length=100) private String label;
 private Integer probability;
 private boolean closed;
 private boolean won;
 private Integer position;
}
