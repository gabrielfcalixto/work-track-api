package br.com.gfctech.project_manager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import br.com.gfctech.project_manager.entity.ProjectEntity;
import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import br.com.gfctech.project_manager.enums.ProjectStatus;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.repository.ProjectRepository;
import br.com.gfctech.project_manager.repository.TaskRepository;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.CurrentUser;
import br.com.gfctech.project_manager.security.UserDetailsImpl;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock TaskRepository tasks;
    @Mock ProjectRepository projects;
    @Mock UserRepository users;
    @Mock CurrentUser currentUser;
    @InjectMocks TaskService service;

    private ProjectEntity projeto;
    private TaskEntity tarefa;

    @BeforeEach
    void setUp() {
        projeto = new ProjectEntity();
        projeto.setId(1L);
        projeto.setStatus(ProjectStatus.EM_ANDAMENTO);
        tarefa = new TaskEntity();
        tarefa.setId(10L);
        tarefa.setProject(projeto);
        tarefa.setStatus(TaskStatus.EM_ANDAMENTO);
        var carla = new UserEntity("Carla", "carla", "c@x.com", Role.USER);
        carla.setId(3L);
        tarefa.getAssignedUsers().add(carla);
        when(tasks.findById(10L)).thenReturn(Optional.of(tarefa));
    }

    @Test
    void quemEstaNaTarefaPodeConcluirEProjetoFechaQuandoNaoSobraNada() {
        logado(3L, Role.USER);
        when(tasks.existsByProjectIdAndStatusNot(1L, TaskStatus.CONCLUIDA)).thenReturn(false);

        service.updateTaskStatus(10L, TaskStatus.CONCLUIDA);

        assertThat(tarefa.getStatus()).isEqualTo(TaskStatus.CONCLUIDA);
        assertThat(projeto.getStatus()).isEqualTo(ProjectStatus.CONCLUIDO);
    }

    @Test
    void projetoContinuaAbertoSeTemOutraTarefa() {
        logado(3L, Role.USER);
        when(tasks.existsByProjectIdAndStatusNot(1L, TaskStatus.CONCLUIDA)).thenReturn(true);

        service.updateTaskStatus(10L, TaskStatus.CONCLUIDA);

        assertThat(projeto.getStatus()).isEqualTo(ProjectStatus.EM_ANDAMENTO);
    }

    @Test
    void quemNaoEstaNaTarefaNaoMexe() {
        logado(42L, Role.USER);

        assertThatThrownBy(() -> service.updateTaskStatus(10L, TaskStatus.CONCLUIDA))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void tarefaConcluidaNaoReabre() {
        logado(1L, Role.ADMIN);
        tarefa.setStatus(TaskStatus.CONCLUIDA);

        assertThatThrownBy(() -> service.updateTaskStatus(10L, TaskStatus.EM_ANDAMENTO))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void naoExcluiTarefaIniciada() {
        assertThatThrownBy(() -> service.deleteTask(10L)).isInstanceOf(BusinessException.class);
    }

    private void logado(Long id, Role role) {
        when(currentUser.require()).thenReturn(
                new UserDetailsImpl(id, "x", "x", "x@x.com", "h", role, LocalDate.now(), true));
    }
}
