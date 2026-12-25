package com.crm.auth.dto;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
@lombok.Data
public class InvitationRequest {
    @NotBlank @Email @Size(max=100) private String email;
    @Size(max=100) private String fullName;
    private String role;
}
