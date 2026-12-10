package br.com.gfctech.project_manager.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import br.com.gfctech.project_manager.entity.UserEntity.Role;

class AuthFlowIT extends IntegrationTest {

    @Test
    void refreshTokenEhDeUsoUnico() {
        var user = novoUsuario(Role.USER);
        Map<String, Object> tokens = login(user.getLogin(), SENHA);
        String refresh = tokens.get("refreshToken").toString();

        var primeiro = refresh(refresh);
        var reuso = refresh(refresh);

        assertThat(primeiro.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(primeiro.getBody().get("refreshToken")).isNotEqualTo(refresh);
        assertThat(reuso.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void logoutRevogaORefreshToken() {
        var user = novoUsuario(Role.USER);
        String refresh = login(user.getLogin(), SENHA).get("refreshToken").toString();

        http().post().uri("/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("refreshToken", refresh)).retrieve().toBodilessEntity();

        assertThat(refresh(refresh).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void bloqueiaDepoisDeCincoSenhasErradas() {
        var user = novoUsuario(Role.USER);
        for (int i = 0; i < 5; i++) {
            assertThat(tentar(user.getLogin(), "errada").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        var bloqueado = tentar(user.getLogin(), SENHA); // nem a senha certa passa durante o bloqueio

        assertThat(bloqueado.getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(bloqueado.getHeaders().getFirst("Retry-After")).isNotBlank();
    }

    @Test
    void usuarioDesativadoPerdeOAcessoNaHora() {
        var user = novoUsuario(Role.USER);
        var api = as(user.getLogin());
        assertThat(api.get().uri("/project").retrieve().toBodilessEntity().getStatusCode()).isEqualTo(HttpStatus.OK);

        user.setActive(false);
        users.save(user);

        assertThat(api.get().uri("/project").retrieve().toBodilessEntity().getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void listaDeUsuariosNaoExpoeSenha() {
        var admin = novoUsuario(Role.ADMIN);

        String corpo = as(admin.getLogin()).get().uri("/user").retrieve().body(String.class);

        assertThat(corpo).doesNotContain("password").doesNotContain("$2a$");
    }

    @Test
    void usuarioComumNaoViraAdmin() {
        var user = novoUsuario(Role.USER);

        var resposta = as(user.getLogin()).patch().uri("/user/permissions/{id}", user.getId())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("role", "ADMIN"))
                .retrieve().toBodilessEntity();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private org.springframework.http.ResponseEntity<Map> refresh(String token) {
        return http().post().uri("/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("refreshToken", token)).retrieve().toEntity(Map.class);
    }

    private org.springframework.http.ResponseEntity<Void> tentar(String login, String senha) {
        return http().post().uri("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("login", login, "password", senha)).retrieve().toBodilessEntity();
    }
}
