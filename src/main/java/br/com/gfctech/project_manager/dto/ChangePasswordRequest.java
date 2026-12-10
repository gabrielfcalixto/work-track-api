package br.com.gfctech.project_manager.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank String oldPassword,
        @NotBlank @Size(min = 8, message = "a senha precisa ter pelo menos 8 caracteres") String newPassword) {
}
