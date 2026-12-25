package com.crm.common.api;
public class ApiException extends RuntimeException {
 private static final long serialVersionUID=1L;
 private final int status; private final String code;
 public ApiException(int status,String code,String message){super(message);this.status=status;this.code=code;}
 public int getStatus(){return status;} public String getCode(){return code;}
 public static ApiException forbidden(){return new ApiException(403,"FORBIDDEN","You do not have access to this record or action.");}
 public static ApiException notFound(){return new ApiException(404,"NOT_FOUND","Record not found.");}
 public static ApiException invalid(String message){return new ApiException(400,"VALIDATION_ERROR",message);}
}
