package br.com.gfctech.project_manager.dto;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank @JsonAlias("username") String login,
        @NotBlank String password) {
}
