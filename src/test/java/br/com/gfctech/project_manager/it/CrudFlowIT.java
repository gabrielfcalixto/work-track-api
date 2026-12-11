package br.com.gfctech.project_manager.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import br.com.gfctech.project_manager.entity.UserEntity.Role;

/** Caminho feliz do dia a dia de um gestor e as validações que o front depende. */
class CrudFlowIT extends IntegrationTest {

    @Test
    @SuppressWarnings("unchecked")
    void gestorCadastraClienteProjetoETarefaEDevLancaHoras() {
        var gestor = novoUsuario(Role.MANAGER);
        var dev = novoUsuario(Role.USER);
        RestClient api = as(gestor.getLogin());

        Map<String, Object> cliente = api.post().uri("/clients").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Mercado Central", "cnpj", "12.345.678/0001-95", "email", "m@central.local",
                        "phone", "4133334444"))
                .retrieve().body(Map.class);
        assertThat(cliente.get("cnpj")).isEqualTo("12345678000195");

        Map<String, Object> projeto = api.post().uri("/project/add").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "PDV", "description", "Sistema de caixa", "hours", 120, "status", "EM_ANDAMENTO",
                        "managerId", gestor.getId(), "clientId", cliente.get("id"),
                        "teamMemberIds", List.of(dev.getId()), "startDate", LocalDate.now().minusDays(10).toString(),
                        "deadline", LocalDate.now().plusMonths(2).toString(), "hourlyRate", 135.5))
                .retrieve().body(Map.class);
        assertThat(projeto.get("hourlyRate")).isEqualTo(135.5);

        Map<String, Object> tarefa = api.post().uri("/task/add").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Tela de vendas", "description", "x", "estimatedHours", 16, "status", "NAO_INICIADA",
                        "priority", "ALTA", "projectId", projeto.get("id"), "assignedUserIds", List.of(dev.getId()),
                        "startDate", LocalDate.now().minusDays(5).toString(),
                        "deadline", LocalDate.now().plusDays(1).toString()))
                .retrieve().body(Map.class);

        RestClient devApi = as(dev.getLogin());
        var status = devApi.patch().uri("/task/update-status/{id}", tarefa.get("id"))
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("status", "EM_ANDAMENTO"))
                .retrieve().toBodilessEntity();
        assertThat(status.getStatusCode()).isEqualTo(HttpStatus.OK);

        var lancamento = devApi.post().uri("/time-entries/add").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("taskId", tarefa.get("id"), "description", "layout", "entryDate",
                        LocalDate.now().toString(), "startTime", "08:00", "endTime", "12:00"))
                .retrieve().toEntity(Map.class);
        assertThat(lancamento.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        Double horasMes = devApi.get().uri("/dashboard/user-hours-month/{id}", dev.getId()).retrieve().body(Double.class);
        assertThat(horasMes).isEqualTo(4.0);
        Map<String, Object> dash = devApi.get().uri("/dashboard").retrieve().body(Map.class);
        assertThat(dash.get("tasksInProgress")).isEqualTo(1);
        Map<String, Object> distribuicao = devApi.get().uri("/dashboard/tasks/distribution/{id}", dev.getId())
                .retrieve().body(Map.class);
        assertThat(distribuicao.get("EM_ANDAMENTO")).isEqualTo(1);
        assertThat(devApi.get().uri("/time-entries/user/{id}", dev.getId()).retrieve().body(List.class)).hasSize(1);
        assertThat(devApi.get().uri("/task/usertask/{id}", dev.getId()).retrieve().body(List.class)).hasSize(1);

        Map<String, Object> preview = api.get()
                .uri("/invoices/preview?clientId={c}&month={m}", cliente.get("id"), YearMonth.now().toString())
                .retrieve().body(Map.class);
        assertThat(preview.get("amount")).isEqualTo(542.0); // 4h x 135,50
    }

    @Test
    @SuppressWarnings("unchecked")
    void validacaoDevolveProblemDetailComOsCampos() {
        var gestor = novoUsuario(Role.MANAGER);

        var resposta = as(gestor.getLogin()).post().uri("/clients").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "", "email", "nao-e-email"))
                .retrieve().toEntity(Map.class);

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(resposta.getHeaders().getContentType().toString()).contains("problem+json");
        var campos = (Map<String, Object>) resposta.getBody().get("fields");
        assertThat(campos).containsKeys("name", "email", "phone");
    }

    @Test
    void cnpjInvalidoERecusado() {
        var gestor = novoUsuario(Role.MANAGER);

        var resposta = as(gestor.getLogin()).post().uri("/clients").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "X", "cnpj", "11.111.111/1111-11", "email", "x@x.com", "phone", "1"))
                .retrieve().toBodilessEntity();

        assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void recursoInexistenteDa404() {
        var gestor = novoUsuario(Role.MANAGER);

        assertThat(as(gestor.getLogin()).get().uri("/project/999999").retrieve().toBodilessEntity().getStatusCode())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @SuppressWarnings("unchecked")
    void adminVeMetricasAuditoriaEEventos() {
        var admin = novoUsuario(Role.ADMIN);
        RestClient api = as(admin.getLogin());
        api.post().uri("/user/add").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", "Nova Pessoa", "login", "nova.pessoa", "email", "nova@teste.local", "role", "USER"))
                .retrieve().toBodilessEntity();

        Map<String, Object> metricas = api.get().uri("/admin/metrics").retrieve().body(Map.class);
        Map<String, Object> auditoria = api.get().uri("/admin/audit?actor={a}", admin.getLogin()).retrieve().body(Map.class);
        var eventos = api.get().uri("/admin/events").retrieve().toBodilessEntity();
        var job = api.post().uri("/admin/jobs/deadline-alerts").retrieve().toBodilessEntity();

        assertThat((Integer) metricas.get("activeUsers")).isPositive();
        assertThat((List<Map<String, Object>>) auditoria.get("content"))
                .extracting(m -> m.get("action")).contains("USUARIO_CRIADO");
        assertThat(eventos.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(job.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void endpointsAdminSaoSoDeAdmin() {
        var gestor = novoUsuario(Role.MANAGER);

        assertThat(as(gestor.getLogin()).get().uri("/admin/metrics").retrieve().toBodilessEntity().getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void healthEPrometheusAbertos() {
        assertThat(http().get().uri("/actuator/health").retrieve().toBodilessEntity().getStatusCode())
                .isEqualTo(HttpStatus.OK);
        assertThat(http().get().uri("/actuator/prometheus").retrieve().body(String.class))
                .contains("jvm_memory_used_bytes");
    }
}
