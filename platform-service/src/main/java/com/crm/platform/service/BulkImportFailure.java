package com.crm.platform.service;
public final class BulkImportFailure extends RuntimeException {
 private static final long serialVersionUID=1L;
 public enum Kind { TRANSIENT,PERMANENT,BLOCKED }
 private final Kind kind;
 private final String code;
 public BulkImportFailure(Kind kind,String code,String message){super(message);this.kind=kind;this.code=code;}
 public Kind getKind(){return kind;}
 public String getCode(){return code;}
}
