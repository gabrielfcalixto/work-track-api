package br.com.gfctech.project_manager.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordDTO(
        @NotBlank @Email String email,
        @NotBlank String code,
        @NotBlank @Size(min = 8, message = "a senha precisa ter pelo menos 8 caracteres") String newPassword) {
}
