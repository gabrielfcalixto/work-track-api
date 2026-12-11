package br.com.gfctech.project_manager.config;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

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
 * Popula o banco com dados de demonstração quando DEMO_DATA=true e o banco está vazio.
 * Gera horas no mês passado, pra já dar pra testar o fechamento e a NFS-e.
 * A senha dos usuários vem de DEMO_PASSWORD; não tem senha no código.
 */
@Component
@ConditionalOnProperty(name = "worktrack.demo.enabled", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    private final UserRepository users;
    private final ClientRepository clients;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final TimeEntryRepository entries;
    private final PasswordEncoder encoder;
    private final WorktrackProperties props;
    private final Clock clock;

    public DemoDataLoader(UserRepository users, ClientRepository clients, ProjectRepository projects,
            TaskRepository tasks, TimeEntryRepository entries, PasswordEncoder encoder, WorktrackProperties props,
            Clock clock) {
        this.users = users;
        this.clients = clients;
        this.projects = projects;
        this.tasks = tasks;
        this.entries = entries;
        this.encoder = encoder;
        this.props = props;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        String password = props.demo().password();
        if (password == null || password.length() < 8) {
            throw new IllegalStateException("DEMO_DATA=true exige DEMO_PASSWORD com pelo menos 8 caracteres");
        }
        String hash = encoder.encode(password);

        UserEntity admin = user("Ana Admin", "admin", "admin@worktrack.local", Role.ADMIN, hash);
        UserEntity gestor = user("Bruno Gestor", "gestor", "gestor@worktrack.local", Role.MANAGER, hash);
        UserEntity dev = user("Carla Dev", "dev", "dev@worktrack.local", Role.USER, hash);
        UserEntity dev2 = user("Diego Dev", "diego", "diego@worktrack.local", Role.USER, hash);

        ClientEntity padaria = client("Padaria Pão Quente", "Padaria Pão Quente Ltda", "11222333000181",
                "financeiro@paoquente.local");
        ClientEntity clinica = client("Clínica Sorriso", "Clínica Sorriso S/S", "45723174000110",
                "contato@clinicasorriso.local");
        ClientEntity instavel = client("Loja Instavel", "Loja Instavel ME", "19876543000103", "loja@instavel.local");

        YearMonth lastMonth = YearMonth.now(clock).minusMonths(1);
        ProjectEntity app = project("App de delivery", padaria, gestor, Set.of(dev, dev2), "150.00", lastMonth);
        ProjectEntity site = project("Site institucional", clinica, gestor, Set.of(dev), "120.00", lastMonth);
        ProjectEntity ecommerce = project("E-commerce", instavel, gestor, Set.of(dev2), "130.00", lastMonth);

        TaskEntity login = task(app, "Tela de login e cadastro", TaskStatus.CONCLUIDA, Set.of(dev), lastMonth);
        TaskEntity pedidos = task(app, "Fluxo de pedidos", TaskStatus.EM_ANDAMENTO, Set.of(dev, dev2), lastMonth);
        TaskEntity agenda = task(site, "Agenda online", TaskStatus.EM_ANDAMENTO, Set.of(dev), lastMonth);
        TaskEntity carrinho = task(ecommerce, "Carrinho de compras", TaskStatus.EM_ANDAMENTO, Set.of(dev2), lastMonth);
        task(site, "Página de contato", TaskStatus.NAO_INICIADA, Set.of(dev), lastMonth);

        // horas em dias úteis do mês passado e do começo deste mês
        logWeekdays(lastMonth, dev, List.of(login, pedidos, agenda));
        logWeekdays(lastMonth, dev2, List.of(pedidos, carrinho));
        logWeekdays(YearMonth.now(clock), dev, List.of(pedidos, agenda));

        log.info("Dados de demonstração criados. Logins: admin, gestor, dev, diego (senha em DEMO_PASSWORD)");
    }

    private UserEntity user(String name, String login, String email, Role role, String hash) {
        UserEntity u = new UserEntity(name, login, email, role);
        u.setPassword(hash);
        u.setJoinDate(LocalDate.now(clock).minusMonths(6));
        return users.save(u);
    }

    private ClientEntity client(String name, String razao, String cnpj, String email) {
        ClientEntity c = new ClientEntity();
        c.setName(name);
        c.setRazaoSocial(razao);
        c.setCnpj(cnpj);
        c.setEmail(email);
        c.setPhone("41999990000");
        c.setAddress("Curitiba - PR");
        return clients.save(c);
    }

    private ProjectEntity project(String name, ClientEntity client, UserEntity manager, Set<UserEntity> team,
            String rate, YearMonth start) {
        ProjectEntity p = new ProjectEntity();
        p.setName(name);
        p.setDescription(name + " para " + client.getName());
        p.setHours(200f);
        p.setStatus(ProjectStatus.EM_ANDAMENTO);
        p.setClient(client);
        p.setManager(manager);
        p.setTeamMembers(new java.util.HashSet<>(team));
        p.setStartDate(start.atDay(1));
        p.setDeadline(start.plusMonths(4).atEndOfMonth());
        p.setHourlyRate(new BigDecimal(rate));
        return projects.save(p);
    }

    private TaskEntity task(ProjectEntity project, String name, TaskStatus status, Set<UserEntity> assigned,
            YearMonth start) {
        TaskEntity t = new TaskEntity();
        t.setProject(project);
        t.setName(name);
        t.setDescription(name);
        t.setEstimatedHours(40.0);
        t.setStatus(status);
        t.setPriority(TaskPriority.MEDIA);
        t.setStartDate(start.atDay(1));
        t.setDeadline(LocalDate.now(clock).plusDays(status == TaskStatus.EM_ANDAMENTO ? 2 : 30));
        t.setAssignedUsers(new java.util.HashSet<>(assigned));
        return tasks.save(t);
    }

    private void logWeekdays(YearMonth month, UserEntity user, List<TaskEntity> taskList) {
        LocalDate today = LocalDate.now(clock);
        int i = 0;
        for (LocalDate d = month.atDay(1); !d.isAfter(month.atEndOfMonth()) && d.isBefore(today); d = d.plusDays(1)) {
            if (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            TaskEntity task = taskList.get(i++ % taskList.size());
            TimeEntryEntity e = new TimeEntryEntity();
            e.setUser(user);
            e.setTaskEntity(task);
            e.setEntryDate(d);
            e.setStartTime(LocalTime.of(9, 0));
            e.setEndTime(LocalTime.of(12, 30));
            e.setDescription("Desenvolvimento - " + task.getName());
            entries.save(e);
            task.setTotalHours(task.getTotalHours() + 3.5);
        }
    }
}
