package br.com.gfctech.project_manager.security;

import java.time.Duration;
import java.util.List;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Component;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import br.com.gfctech.project_manager.exceptions.TooManyRequestsException;

/**
 * Limita tentativas (login, código de recuperação de senha) com janela fixa no Redis.
 *
 * Fica no Redis e não em memória porque, com mais de uma instância da API,
 * cada uma teria seu contador e o limite real viraria N vezes maior.
 */
@Component
public class RateLimiter {

    private static final String PREFIX = "worktrack:rate-limit:";

    // INCR e EXPIRE num script Lua pra serem atômicos. Feito em dois comandos,
    // se a API cair entre um e outro a chave fica sem TTL e o usuário bloqueado pra sempre.
    private static final RedisScript<Long> INCR_WITH_TTL = new DefaultRedisScript<>("""
            local n = redis.call('INCR', KEYS[1])
            if n == 1 then redis.call('EXPIRE', KEYS[1], ARGV[1]) end
            return n
            """, Long.class);

    private final StringRedisTemplate redis;
    private final int maxAttempts;
    private final Duration window;

    public RateLimiter(StringRedisTemplate redis, WorktrackProperties props) {
        this.redis = redis;
        this.maxAttempts = props.security().loginRateLimit().maxAttempts();
        this.window = props.security().loginRateLimit().window();
    }

    public void checkAndCount(String scope, String key) {
        String redisKey = key(scope, key);
        Long attempts = redis.execute(INCR_WITH_TTL, List.of(redisKey), String.valueOf(window.toSeconds()));
        if (attempts != null && attempts > maxAttempts) {
            Long ttl = redis.getExpire(redisKey);
            Duration retry = ttl != null && ttl > 0 ? Duration.ofSeconds(ttl) : window;
            throw new TooManyRequestsException(
                    "Muitas tentativas. Tente de novo em " + retry.toSeconds() + "s.", retry);
        }
    }

    public void reset(String scope, String key) {
        redis.delete(key(scope, key));
    }

    private String key(String scope, String key) {
        return PREFIX + scope + ":" + (key == null ? "" : key.toLowerCase());
    }
}
