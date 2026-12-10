package br.com.gfctech.project_manager.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import br.com.gfctech.project_manager.config.WorktrackProperties;

/**
 * Refresh token opaco guardado no Redis.
 *
 * - No Redis vai só o hash SHA-256 do token. Se alguém ler o Redis, não leva sessão nenhuma.
 * - Cada uso gera um token novo (rotação) e apaga o antigo com GETDEL, que é atômico:
 *   duas abas tentando renovar com o mesmo token ao mesmo tempo, só uma ganha.
 * - O TTL do Redis cuida da expiração, não preciso de job de limpeza.
 */
@Service
public class RefreshTokenService {

    private static final String PREFIX = "worktrack:refresh:";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public RefreshTokenService(StringRedisTemplate redis, WorktrackProperties props) {
        this.redis = redis;
        this.ttl = props.security().refreshTokenTtl();
    }

    public String issue(Long userId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue().set(key(token), userId.toString(), ttl);
        return token;
    }

    /** Consome o token (uso único). Devolve o id do usuário se ele era válido. */
    public Optional<Long> consume(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(redis.opsForValue().getAndDelete(key(token))).map(Long::valueOf);
    }

    public void revoke(String token) {
        if (token != null && !token.isBlank()) {
            redis.delete(key(token));
        }
    }

    private String key(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return PREFIX + HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
