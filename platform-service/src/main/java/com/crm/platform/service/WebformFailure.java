package com.crm.platform.service;

/** Safe, bounded operational evidence; provider bodies and tokens never enter receipts. */
public class WebformFailure extends RuntimeException {
 private static final long serialVersionUID=1L;
 public enum Kind { BLOCKED, TRANSIENT, PERMANENT }
 private final Kind kind;private final String code;
 public WebformFailure(Kind kind,String code,String message){super(message);this.kind=kind;this.code=code;}
 public Kind getKind(){return kind;}public String getCode(){return code;}
}
