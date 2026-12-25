package com.crm.auth.dto;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
@lombok.Data
public class ForgotPasswordRequest {
    @NotBlank @Email @Size(max=100) private String email;
}
