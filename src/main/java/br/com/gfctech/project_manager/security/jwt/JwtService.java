package br.com.gfctech.project_manager.security.jwt;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import br.com.gfctech.project_manager.security.UserDetailsImpl;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

/**
 * Gera e valida o access token. Ele é curto (15 min) de propósito:
 * quem renova a sessão é o refresh token, que fica no Redis e pode ser revogado.
 */
@Component
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private final SecretKey key;
    private final Duration ttl;
    private final Clock clock;

    public JwtService(WorktrackProperties props, Clock clock) {
        String secret = props.security().jwt().secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET não configurado. Gere com: openssl rand -base64 64");
        }
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
        this.ttl = props.security().jwt().accessTokenTtl();
        this.clock = clock;
    }

    public String generate(UserDetailsImpl user) {
        Instant now = clock.instant();
        return Jwts.builder()
                .subject(user.login())
                .claim("id", user.id())
                .claim("name", user.name())
                .claim("email", user.email())
                .claim("role", user.role().name())
                .claim("joinDate", user.joinDate() != null ? user.joinDate().toString() : null)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    /** Devolve o login (subject) se o token for válido. */
    public Optional<String> validateAndGetLogin(String token) {
        try {
            return Optional.of(Jwts.parser()
                    .verifyWith(key)
                    .clock(() -> Date.from(clock.instant()))
                    .build()
                    .parseSignedClaims(token)
                    .getPayload()
                    .getSubject());
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Token rejeitado: {}", e.getMessage());
            return Optional.empty();
        }
    }

    public Duration getTtl() {
        return ttl;
    }
}
