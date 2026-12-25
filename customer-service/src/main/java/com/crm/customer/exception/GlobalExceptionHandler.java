package com.crm.customer.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(javax.validation.ConstraintViolationException.class)
    public ResponseEntity<Map<String,Object>> constraints(javax.validation.ConstraintViolationException ex) {
        Map<String,Object> body=new java.util.LinkedHashMap<>();body.put("code","VALIDATION_ERROR");body.put("message","Please check the record fields.");Map<String,String> fields=new java.util.LinkedHashMap<>();ex.getConstraintViolations().forEach(v->fields.put(v.getPropertyPath().toString(),v.getMessage()));body.put("fields",fields);return ResponseEntity.badRequest().body(body);
    }
    @ExceptionHandler({javax.persistence.OptimisticLockException.class,org.hibernate.StaleObjectStateException.class})
    public ResponseEntity<Map<String,Object>> optimistic(RuntimeException ex) {Map<String,Object> body=new java.util.LinkedHashMap<>();body.put("code","CONFLICT");body.put("message","This record changed. Refresh and try again.");return ResponseEntity.status(HttpStatus.CONFLICT).body(body);}

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<Map<String, Object>> handleRuntimeException(RuntimeException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("error", "The request could not be completed. Please try again.");
        body.put("status", HttpStatus.INTERNAL_SERVER_ERROR.value());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationException(MethodArgumentNotValidException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpStatus.BAD_REQUEST.value());

        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                errors.put(error.getField(), error.getDefaultMessage()));
        body.put("errors", errors);

        return ResponseEntity.badRequest().body(body);
    }
}
