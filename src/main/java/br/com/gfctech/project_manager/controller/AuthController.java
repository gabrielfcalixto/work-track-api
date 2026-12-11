package br.com.gfctech.project_manager.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.gfctech.project_manager.dto.LoginRequest;
import br.com.gfctech.project_manager.dto.RefreshTokenRequest;
import br.com.gfctech.project_manager.dto.ResetCodeRequest;
import br.com.gfctech.project_manager.dto.ResetPasswordDTO;
import br.com.gfctech.project_manager.dto.TokenResponse;
import br.com.gfctech.project_manager.security.RateLimiter;
import br.com.gfctech.project_manager.service.AuthService;
import br.com.gfctech.project_manager.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticação", description = "Login, renovação de sessão e recuperação de senha")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final RateLimiter rateLimiter;

    public AuthController(AuthService authService, UserService userService, RateLimiter rateLimiter) {
        this.authService = authService;
        this.userService = userService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/login")
    @Operation(summary = "Login", description = "Devolve um access token (JWT, 15 min) e um refresh token (7 dias).")
    public TokenResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return authService.login(request, http.getRemoteAddr());
    }

    @PostMapping("/refresh")
    @Operation(summary = "Renova a sessão", description = "O refresh token é de uso único: cada chamada devolve um novo.")
    public TokenResponse refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/generate-reset-code")
    @Operation(summary = "Envia código de recuperação",
            description = "Sempre responde 202, exista ou não o e-mail, pra não expor quem tem conta.")
    public ResponseEntity<Void> generateResetCode(@Valid @RequestBody ResetCodeRequest request, HttpServletRequest http) {
        rateLimiter.checkAndCount("reset-code", http.getRemoteAddr());
        userService.generatePasswordResetCode(request.email());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordDTO request) {
        // limita por e-mail: código de 6 dígitos sem limite de tentativa cai em força bruta
        rateLimiter.checkAndCount("reset-password", request.email());
        userService.resetPassword(request.email(), request.code(), request.newPassword());
        return ResponseEntity.noContent().build();
    }
}
