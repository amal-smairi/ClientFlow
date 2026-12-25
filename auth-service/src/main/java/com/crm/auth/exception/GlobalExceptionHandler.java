package com.crm.auth.exception;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(AuthApiException.class) public ResponseEntity<Map<String,Object>> api(AuthApiException ex) {
        return error(ex.getStatus(),ex.getMessage());
    }
    @ExceptionHandler(AuthenticationException.class) public ResponseEntity<Map<String,Object>> auth(AuthenticationException ex) {
        return error(HttpStatus.UNAUTHORIZED,"Invalid username or password, or this account is unavailable.");
    }
    @ExceptionHandler(AccessDeniedException.class) public ResponseEntity<Map<String,Object>> denied(AccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN,"You do not have permission for this action.");
    }
    @ExceptionHandler(DataIntegrityViolationException.class) public ResponseEntity<Map<String,Object>> conflict(DataIntegrityViolationException ex) {
        return error(HttpStatus.CONFLICT,"The record conflicts with existing data.");
    }
    @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<Map<String,Object>> validation(MethodArgumentNotValidException ex) {
        Map<String,Object> body=body(HttpStatus.BAD_REQUEST,"Please check the highlighted fields.");
        Map<String,String> fields=new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(e -> fields.put(e.getField(),e.getDefaultMessage()));
        body.put("errors",fields);return ResponseEntity.badRequest().body(body);
    }
    @ExceptionHandler(RuntimeException.class) public ResponseEntity<Map<String,Object>> unexpected(RuntimeException ex) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR,"Unable to complete this request. Please try again.");
    }
    private ResponseEntity<Map<String,Object>> error(HttpStatus status,String message) {
        return ResponseEntity.status(status).body(body(status,message));
    }
    private Map<String,Object> body(HttpStatus status,String message) {
        Map<String,Object> body=new LinkedHashMap<>();body.put("timestamp",Instant.now().toString());
        body.put("status",status.value());body.put("message",message);body.put("error",message);return body;
    }
}
