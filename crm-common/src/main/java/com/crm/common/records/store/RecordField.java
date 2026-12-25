package com.crm.common.records.store;
import javax.persistence.*;import java.math.BigDecimal;import java.time.LocalDateTime;
@Entity @Table(name="crm_record_fields",uniqueConstraints=@UniqueConstraint(columnNames={"record_id","field_key"}),indexes=@Index(name="idx_record_field_search",columnList="field_key,text_value"))
public class RecordField {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="record_id",nullable=false) private StoredRecord record;
 @Column(name="field_key",nullable=false,length=64) private String key;
 @Column(name="text_value",columnDefinition="LONGTEXT") private String text;
 @Column(name="number_value",precision=28,scale=8) private BigDecimal number;
 @Column(name="date_value") private LocalDateTime date;
 public String getKey(){return key;}
 public void clearValue(){text=null;number=null;date=null;}
 @edu.umd.cs.findbugs.annotations.SuppressFBWarnings(value="EI_EXPOSE_REP2",justification="A JPA child must retain its managed parent association.") public void setRecord(StoredRecord r){record=r;}public void setKey(String v){key=v;}public void setText(String v){text=v;}public void setNumber(BigDecimal v){number=v;}public void setDate(LocalDateTime v){date=v;}
}
