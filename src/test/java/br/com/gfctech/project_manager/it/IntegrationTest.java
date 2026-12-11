package br.com.gfctech.project_manager.it;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetup;

import br.com.gfctech.project_manager.entity.ClientEntity;
import br.com.gfctech.project_manager.entity.ProjectEntity;
import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.TimeEntryEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import br.com.gfctech.project_manager.enums.ProjectStatus;
import br.com.gfctech.project_manager.enums.TaskPriority;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.repository.ClientRepository;
import br.com.gfctech.project_manager.repository.ProjectRepository;
import br.com.gfctech.project_manager.repository.TaskRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.repository.UserRepository;

/**
 * Base dos testes de integração: sobe a aplicação inteira numa porta aleatória,
 * com MySQL, Redis e Kafka em container e um SMTP em memória (GreenMail).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfig.class)
@ActiveProfiles("it")
public abstract class IntegrationTest {

    protected static final String SENHA = "senha-de-teste-123";

    @RegisterExtension
    protected static GreenMailExtension smtp = new GreenMailExtension(new ServerSetup(3025, null, "smtp"))
            .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication())
            .withPerMethodLifecycle(false);

    @LocalServerPort
    int port;

    @Autowired protected UserRepository users;
    @Autowired protected ClientRepository clients;
    @Autowired protected ProjectRepository projects;
    @Autowired protected TaskRepository tasks;
    @Autowired protected TimeEntryRepository entries;
    @Autowired protected PasswordEncoder encoder;

    protected RestClient http() {
        return RestClient.builder().baseUrl("http://localhost:" + port)
                .defaultStatusHandler(s -> true, (req, res) -> { }) // deixa o teste olhar o status
                .build();
    }

    protected RestClient as(String login) {
        String token = login(login, SENHA).get("token").toString();
        return http().mutate().defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token).build();
    }

    @SuppressWarnings("unchecked")
    protected Map<String, Object> login(String login, String senha) {
        return http().post().uri("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("login", login, "password", senha)).retrieve().body(Map.class);
    }

    protected UserEntity novoUsuario(Role role) {
        String login = role.name().toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 8);
        UserEntity u = new UserEntity("Pessoa " + login, login, login + "@teste.local", role);
        u.setPassword(encoder.encode(SENHA));
        return users.save(u);
    }

    protected ClientEntity novoCliente(String nome, String cnpj) {
        ClientEntity c = new ClientEntity();
        c.setName(nome);
        c.setRazaoSocial(nome + " Ltda");
        c.setCnpj(cnpj);
        c.setEmail(nome.toLowerCase().replace(' ', '.') + "@cliente.local");
        c.setPhone("41999990000");
        return clients.save(c);
    }

    protected TaskEntity projetoComTarefa(ClientEntity cliente, UserEntity gestor, UserEntity dev, String valorHora) {
        ProjectEntity p = new ProjectEntity();
        p.setName("Projeto " + cliente.getName());
        p.setDescription("teste");
        p.setHours(100f);
        p.setStatus(ProjectStatus.EM_ANDAMENTO);
        p.setClient(cliente);
        p.setManager(gestor);
        p.setStartDate(LocalDate.now().minusMonths(3));
        p.setDeadline(LocalDate.now().plusMonths(3));
        p.setHourlyRate(new BigDecimal(valorHora));
        p.setTeamMembers(new HashSet<>(Set.of(dev)));
        projects.save(p);

        TaskEntity t = new TaskEntity();
        t.setProject(p);
        t.setName("Tarefa");
        t.setDescription("teste");
        t.setEstimatedHours(10.0);
        t.setStatus(TaskStatus.EM_ANDAMENTO);
        t.setPriority(TaskPriority.ALTA);
        t.setStartDate(LocalDate.now().minusMonths(3));
        t.setDeadline(LocalDate.now().plusMonths(1));
        t.setAssignedUsers(new HashSet<>(Set.of(dev)));
        return tasks.save(t);
    }

    protected void lancar(UserEntity dev, TaskEntity tarefa, LocalDate dia, String inicio, String fim) {
        TimeEntryEntity e = new TimeEntryEntity();
        e.setUser(dev);
        e.setTaskEntity(tarefa);
        e.setDescription("dev");
        e.setEntryDate(dia);
        e.setStartTime(LocalTime.parse(inicio));
        e.setEndTime(LocalTime.parse(fim));
        entries.save(e);
    }
}
