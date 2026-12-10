package br.com.gfctech.project_manager.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;

import org.junit.jupiter.api.Test;

import br.com.gfctech.project_manager.config.WorktrackProperties;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import br.com.gfctech.project_manager.security.jwt.JwtService;

class JwtServiceTest {

    static final String SECRET = Base64.getEncoder().encodeToString(new byte[64]);
    private final UserDetailsImpl carla =
            new UserDetailsImpl(3L, "Carla", "carla", "c@x.com", "h", Role.USER, LocalDate.of(2026, 1, 1), true);

    @Test
    void geraEValidaToken() {
        var jwt = service(Clock.systemUTC(), SECRET);

        String token = jwt.generate(carla);

        assertThat(jwt.validateAndGetLogin(token)).contains("carla");
    }

    @Test
    void tokenExpiradoNaoPassa() {
        var emissao = Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);
        var depois = Clock.fixed(Instant.parse("2026-12-10T10:16:00Z"), ZoneOffset.UTC);

        String token = service(emissao, SECRET).generate(carla);

        assertThat(service(depois, SECRET).validateAndGetLogin(token)).isEmpty();
    }

    @Test
    void tokenAssinadoComOutraChaveNaoPassa() {
        String outra = Base64.getEncoder().encodeToString("x".repeat(64).getBytes());
        String token = service(Clock.systemUTC(), outra).generate(carla);

        assertThat(service(Clock.systemUTC(), SECRET).validateAndGetLogin(token)).isEmpty();
    }

    @Test
    void lixoNaoPassa() {
        assertThat(service(Clock.systemUTC(), SECRET).validateAndGetLogin("abc.def.ghi")).isEmpty();
    }

    @Test
    void semSegredoNaoSobe() {
        assertThatThrownBy(() -> service(Clock.systemUTC(), "")).isInstanceOf(IllegalStateException.class);
    }

    private JwtService service(Clock clock, String secret) {
        var props = new WorktrackProperties(null,
                new WorktrackProperties.Security(new WorktrackProperties.Security.Jwt(secret, Duration.ofMinutes(15)),
                        Duration.ofDays(7), null),
                null, null, null, null, null, null, null);
        return new JwtService(props, clock);
    }
}
