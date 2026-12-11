package br.com.gfctech.project_manager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import br.com.gfctech.project_manager.dto.TimeEntryDTO;
import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.TimeEntryEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.repository.TaskRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.CurrentUser;
import br.com.gfctech.project_manager.security.UserDetailsImpl;

@ExtendWith(MockitoExtension.class)
class TimeEntryServiceTest {

    @Mock TimeEntryRepository entries;
    @Mock UserRepository users;
    @Mock TaskRepository tasks;
    @Mock CurrentUser currentUser;
    @InjectMocks TimeEntryService service;

    private final UserEntity carla = new UserEntity("Carla", "carla", "carla@x.com", Role.USER);
    private final TaskEntity tarefa = new TaskEntity();

    @BeforeEach
    void setUp() {
        carla.setId(3L);
        tarefa.setId(10L);
        tarefa.setStatus(TaskStatus.EM_ANDAMENTO);
    }

    @Test
    void lancaHorasDoProprioUsuarioESomaNaTarefaComUpdateAtomico() {
        logado(3L, Role.USER);
        when(users.findByIdForUpdate(3L)).thenReturn(Optional.of(carla));
        when(tasks.findById(10L)).thenReturn(Optional.of(tarefa));
        when(entries.save(any())).thenAnswer(inv -> {
            TimeEntryEntity e = inv.getArgument(0);
            e.setId(1L);
            e.setTotalHours(e.calculateHours());
            return e;
        });

        TimeEntryDTO salvo = service.saveTimeEntry(lancamento(null, "09:00", "11:30"));

        assertThat(salvo.getUserId()).isEqualTo(3L);
        assertThat(salvo.getTotalHours()).isEqualTo(2.5);
        verify(tasks).addHours(10L, 2.5);
    }

    @Test
    void usuarioComumNaoLancaHoraParaOutro() {
        logado(3L, Role.USER);

        assertThatThrownBy(() -> service.saveTimeEntry(lancamento(99L, "09:00", "10:00")))
                .isInstanceOf(AccessDeniedException.class);
        verify(entries, never()).save(any());
    }

    @Test
    void recusaHorarioSobreposto() {
        logado(3L, Role.USER);
        when(users.findByIdForUpdate(3L)).thenReturn(Optional.of(carla));
        when(tasks.findById(10L)).thenReturn(Optional.of(tarefa));
        when(entries.existsOverlap(3L, LocalDate.of(2026, 12, 1), LocalTime.of(9, 0), LocalTime.of(10, 0)))
                .thenReturn(true);

        assertThatThrownBy(() -> service.saveTimeEntry(lancamento(null, "09:00", "10:00")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("nesse horário");
    }

    @Test
    void recusaFimAntesDoInicio() {
        logado(3L, Role.USER);
        when(users.findByIdForUpdate(3L)).thenReturn(Optional.of(carla));
        when(tasks.findById(10L)).thenReturn(Optional.of(tarefa));

        assertThatThrownBy(() -> service.saveTimeEntry(lancamento(null, "11:00", "10:00")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void naoLancaEmTarefaCancelada() {
        logado(3L, Role.USER);
        tarefa.setStatus(TaskStatus.CANCELADA);
        when(users.findByIdForUpdate(3L)).thenReturn(Optional.of(carla));
        when(tasks.findById(10L)).thenReturn(Optional.of(tarefa));

        assertThatThrownBy(() -> service.saveTimeEntry(lancamento(null, "09:00", "10:00")))
                .isInstanceOf(BusinessException.class);
    }

    private void logado(Long id, Role role) {
        when(currentUser.require()).thenReturn(
                new UserDetailsImpl(id, "x", "x", "x@x.com", "hash", role, LocalDate.now(), true));
    }

    private TimeEntryDTO lancamento(Long userId, String inicio, String fim) {
        var dto = new TimeEntryDTO();
        dto.setTaskId(10L);
        dto.setUserId(userId);
        dto.setDescription("dev");
        dto.setEntryDate(LocalDate.of(2026, 12, 1));
        dto.setStartTime(LocalTime.parse(inicio));
        dto.setEndTime(LocalTime.parse(fim));
        return dto;
    }
}
