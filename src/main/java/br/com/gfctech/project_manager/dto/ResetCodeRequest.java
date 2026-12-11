package br.com.gfctech.project_manager.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ResetCodeRequest(@NotBlank @Email String email) {
}
