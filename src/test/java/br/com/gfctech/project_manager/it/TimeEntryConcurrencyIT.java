package br.com.gfctech.project_manager.it;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import br.com.gfctech.project_manager.entity.UserEntity.Role;

/**
 * Teste de concorrência de verdade, contra o MySQL: várias requisições ao mesmo tempo.
 */
class TimeEntryConcurrencyIT extends IntegrationTest {

    @Test
    void mesmoHorarioEnviadoDezVezesAoMesmoTempoSoGravaUm() throws Exception {
        var gestor = novoUsuario(Role.MANAGER);
        var dev = novoUsuario(Role.USER);
        var tarefa = projetoComTarefa(novoCliente("Concorrencia A", "33445566000186"), gestor, dev, "100");
        RestClient api = as(dev.getLogin());
        LocalDate dia = LocalDate.now().minusDays(1);

        List<Integer> status = emParalelo(10, () -> api.post().uri("/time-entries/add")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("taskId", tarefa.getId(), "description", "dev", "entryDate", dia.toString(),
                        "startTime", "09:00", "endTime", "10:00"))
                .retrieve().toBodilessEntity().getStatusCode().value());

        assertThat(status).filteredOn(s -> s == 201).hasSize(1);
        assertThat(status).filteredOn(s -> s == 422).hasSize(9);
        assertThat(entries.findByUserId(dev.getId())).hasSize(1);
    }

    @Test
    void totalDeHorasDaTarefaNaoPerdeLancamentoConcorrente() throws Exception {
        var gestor = novoUsuario(Role.MANAGER);
        var tarefa = projetoComTarefa(novoCliente("Concorrencia B", "11444777000161"),
                gestor, gestor, "100");
        // 8 pessoas diferentes lançando 1h na mesma tarefa ao mesmo tempo
        List<RestClient> devs = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            var dev = novoUsuario(Role.USER);
            tarefa.getAssignedUsers().add(dev);
            devs.add(as(dev.getLogin()));
        }
        tasks.save(tarefa);
        LocalDate dia = LocalDate.now().minusDays(1);

        var fila = new java.util.concurrent.ConcurrentLinkedQueue<>(devs);
        emParalelo(8, () -> fila.poll().post().uri("/time-entries/add").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("taskId", tarefa.getId(), "description", "dev", "entryDate", dia.toString(),
                        "startTime", "14:00", "endTime", "15:00"))
                .retrieve().toBodilessEntity().getStatusCode().value());

        assertThat(tasks.findById(tarefa.getId()).orElseThrow().getTotalHours()).isEqualTo(8.0);
    }

    private <T> List<T> emParalelo(int n, Callable<T> tarefa) throws Exception {
        var largada = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(n)) {
            List<Future<T>> futuros = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                futuros.add(pool.submit(() -> {
                    largada.await();
                    return tarefa.call();
                }));
            }
            largada.countDown();
            List<T> resultados = new ArrayList<>();
            for (Future<T> f : futuros) {
                resultados.add(f.get());
            }
            return resultados;
        }
    }
}
