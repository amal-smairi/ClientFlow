package com.crm.common.api;
import org.springframework.core.Ordered;import org.springframework.core.annotation.Order;import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.dao.*;import java.util.*;
@RestControllerAdvice @Order(Ordered.HIGHEST_PRECEDENCE)
public class SharedExceptionHandler {
 @ExceptionHandler(CreationReplay.class) public ResponseEntity<Map<String,Object>> replay(CreationReplay e){Map<String,Object> body=new LinkedHashMap<>();body.put("id",e.getRecordId());body.put("idempotentReplay",true);return ResponseEntity.ok(body);}
 @ExceptionHandler(ApiException.class) public ResponseEntity<Map<String,Object>> api(ApiException e){return error(e.getStatus(),e.getCode(),e.getMessage());}
 @ExceptionHandler({IllegalArgumentException.class,org.springframework.http.converter.HttpMessageNotReadableException.class})
 public ResponseEntity<Map<String,Object>> invalid(Exception e){return error(400,"VALIDATION_ERROR","The request contains an invalid value.");}
 @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<Map<String,Object>> validation(MethodArgumentNotValidException e){Map<String,Object> out=new LinkedHashMap<>();out.put("code","VALIDATION_ERROR");out.put("message","Please check the highlighted fields.");Map<String,String> fields=new LinkedHashMap<>();e.getBindingResult().getFieldErrors().forEach(f->fields.putIfAbsent(f.getField(),f.getDefaultMessage()));out.put("fields",fields);return ResponseEntity.badRequest().body(out);}
 @ExceptionHandler({DataIntegrityViolationException.class,OptimisticLockingFailureException.class}) public ResponseEntity<Map<String,Object>> conflict(Exception e){return error(409,"CONFLICT","The record changed or conflicts with another record. Refresh and try again.");}
 private ResponseEntity<Map<String,Object>> error(int status,String code,String message){Map<String,Object> out=new LinkedHashMap<>();out.put("code",code);out.put("message",message);return ResponseEntity.status(status).body(out);}
}
