package com.crm.common.records.store;
import javax.persistence.*;import java.time.*;import java.util.*;
@Entity @Table(name="crm_records",indexes={@Index(name="idx_record_scope",columnList="company_id,module_key,is_deleted"),@Index(name="idx_record_conversion",columnList="conversion_key",unique=true)})
public class StoredRecord {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="company_id",nullable=false,length=36) private String companyId;
 @Column(name="module_key",nullable=false,length=64) private String module;
 @Column(name="display_name",nullable=false,length=300) private String displayName;
 @Column(name="data_json",nullable=false,columnDefinition="LONGTEXT") private String dataJson;
 @Column(name="search_text",columnDefinition="LONGTEXT") private String searchText;
 @Column(name="assigned_to",nullable=false) private Long assignedTo;
 @Column(name="created_by",nullable=false) private Long createdBy;
 @Column(name="is_deleted",nullable=false) private boolean deleted;
 @Column(name="created_at",nullable=false) private LocalDateTime createdAt;
 @Column(name="updated_at",nullable=false) private LocalDateTime updatedAt;
 @Column(name="deleted_at") private LocalDateTime deletedAt;
 @Column(name="conversion_key",unique=true,length=180) private String conversionKey;
 @Version private long version;
 @OneToMany(mappedBy="record",cascade=CascadeType.ALL,orphanRemoval=true) private List<RecordField> fields=new ArrayList<>();
 public Long getId(){return id;}public String getCompanyId(){return companyId;}public void setCompanyId(String v){companyId=v;}public String getModule(){return module;}public void setModule(String v){module=v;}public String getDisplayName(){return displayName;}public void setDisplayName(String v){displayName=v;}public String getDataJson(){return dataJson;}public void setDataJson(String v){dataJson=v;}public String getSearchText(){return searchText;}public void setSearchText(String v){searchText=v;}public Long getAssignedTo(){return assignedTo;}public void setAssignedTo(Long v){assignedTo=v;}public Long getCreatedBy(){return createdBy;}public void setCreatedBy(Long v){createdBy=v;}public boolean isDeleted(){return deleted;}public void setDeleted(boolean v){deleted=v;}public LocalDateTime getCreatedAt(){return createdAt;}public void setCreatedAt(LocalDateTime v){createdAt=v;}public LocalDateTime getUpdatedAt(){return updatedAt;}public void setUpdatedAt(LocalDateTime v){updatedAt=v;}public LocalDateTime getDeletedAt(){return deletedAt;}public void setDeletedAt(LocalDateTime v){deletedAt=v;}public long getVersion(){return version;}public String getConversionKey(){return conversionKey;}public void setConversionKey(String v){conversionKey=v;}
 public void clearFields(){fields.clear();}
 public RecordField field(String key){for(RecordField f:fields)if(f.getKey().equals(key))return f;RecordField f=new RecordField();f.setKey(key);addField(f);return f;}
 public void retainFields(Set<String> keys){fields.removeIf(f->!keys.contains(f.getKey()));}
 public void addField(RecordField f){f.setRecord(this);fields.add(f);}
}
