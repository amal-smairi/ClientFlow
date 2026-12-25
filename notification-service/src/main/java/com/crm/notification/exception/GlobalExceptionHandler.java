package com.crm.notification.exception;
import com.crm.common.api.ApiException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import java.util.*;
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ApiException.class) public ResponseEntity<Map<String,Object>> api(ApiException ex){return error(ex.getStatus(),ex.getCode(),ex.getMessage());}
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,Object>> status(ResponseStatusException ex){return error(ex.getStatus().value(),ex.getStatus().name(),ex.getReason());}
    @ExceptionHandler({IllegalArgumentException.class,MethodArgumentNotValidException.class}) public ResponseEntity<Map<String,Object>> invalid(Exception ex){return error(400,"VALIDATION_ERROR",ex instanceof IllegalArgumentException?ex.getMessage():"Please check the supplied fields");}
    @ExceptionHandler(RuntimeException.class) public ResponseEntity<Map<String,Object>> unexpected(RuntimeException ex){return error(500,"INTERNAL_ERROR","The operation failed. Try again or contact your administrator.");}
    private ResponseEntity<Map<String,Object>> error(int status,String code,String message){Map<String,Object> body=new LinkedHashMap<>();body.put("status",status);body.put("code",code);body.put("message",message);body.put("error",message);return ResponseEntity.status(status).body(body);}
}
