package br.com.gfctech.project_manager.service;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.dto.LoginRequest;
import br.com.gfctech.project_manager.dto.TokenResponse;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.RateLimiter;
import br.com.gfctech.project_manager.security.RefreshTokenService;
import br.com.gfctech.project_manager.security.UserDetailsImpl;
import br.com.gfctech.project_manager.security.jwt.JwtService;

@Service
public class AuthService {

    private static final String LOGIN_SCOPE = "login";

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokens;
    private final RateLimiter rateLimiter;
    private final UserRepository userRepository;
    private final Clock clock;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService,
            RefreshTokenService refreshTokens, RateLimiter rateLimiter, UserRepository userRepository, Clock clock) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.rateLimiter = rateLimiter;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional
    public TokenResponse login(LoginRequest request, String clientIp) {
        String limitKey = clientIp + ":" + request.login();
        rateLimiter.checkAndCount(LOGIN_SCOPE, limitKey);

        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.login(), request.password()));
        UserDetailsImpl user = (UserDetailsImpl) auth.getPrincipal();
        rateLimiter.reset(LOGIN_SCOPE, limitKey);

        userRepository.findById(user.id()).ifPresent(u -> u.setUltimoLogin(LocalDateTime.now(clock)));
        return tokensFor(user);
    }

    /** Troca um refresh token válido por um par novo (rotação). */
    @Transactional(readOnly = true)
    public TokenResponse refresh(String refreshToken) {
        Long userId = refreshTokens.consume(refreshToken)
                .orElseThrow(() -> new BadCredentialsException("Refresh token inválido ou expirado"));
        UserEntity user = userRepository.findById(userId)
                .filter(UserEntity::isActive)
                .orElseThrow(() -> new BadCredentialsException("Usuário inativo"));
        return tokensFor(UserDetailsImpl.from(user));
    }

    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    private TokenResponse tokensFor(UserDetailsImpl user) {
        return new TokenResponse(jwtService.generate(user), refreshTokens.issue(user.id()),
                jwtService.getTtl().toSeconds());
    }
}
