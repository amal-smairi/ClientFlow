package com.crm.auth.dto;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
@lombok.Data
public class ResetPasswordRequest {
    @NotBlank @Size(max=128) private String token;
    @NotBlank @Size(min=8,max=72) private String newPassword;
}
