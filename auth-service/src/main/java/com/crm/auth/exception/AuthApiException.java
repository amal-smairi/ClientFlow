package com.crm.auth.exception;
import org.springframework.http.HttpStatus;
public class AuthApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final HttpStatus status;
    public AuthApiException(HttpStatus status, String message) { super(message); this.status = status; }
    public HttpStatus getStatus() { return status; }
}
