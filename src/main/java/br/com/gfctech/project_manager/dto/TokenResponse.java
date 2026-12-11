package br.com.gfctech.project_manager.dto;

/**
 * "token" continua com esse nome porque o front já lê esse campo.
 * expiresIn em segundos.
 */
public record TokenResponse(String token, String refreshToken, long expiresIn) {
}
