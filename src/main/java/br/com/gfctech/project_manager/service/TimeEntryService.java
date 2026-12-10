package br.com.gfctech.project_manager.service;

import java.util.List;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.Audited;
import br.com.gfctech.project_manager.config.CacheNames;
import br.com.gfctech.project_manager.dto.TimeEntryDTO;
import br.com.gfctech.project_manager.entity.TaskEntity;
import br.com.gfctech.project_manager.entity.TimeEntryEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.enums.TaskStatus;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.exceptions.ResourceNotFoundException;
import br.com.gfctech.project_manager.repository.TaskRepository;
import br.com.gfctech.project_manager.repository.TimeEntryRepository;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.CurrentUser;
import br.com.gfctech.project_manager.security.UserDetailsImpl;

@Service
public class TimeEntryService {

    private final TimeEntryRepository timeEntryRepository;
    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final CurrentUser currentUser;

    public TimeEntryService(TimeEntryRepository timeEntryRepository, UserRepository userRepository,
            TaskRepository taskRepository, CurrentUser currentUser) {
        this.timeEntryRepository = timeEntryRepository;
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.currentUser = currentUser;
    }

    /**
     * Lança horas. Duas regras que antes não existiam:
     * - ninguém lança hora em nome de outro (só admin);
     * - a mesma pessoa não pode ter dois lançamentos sobrepostos no mesmo dia.
     *
     * Pra checagem de sobreposição não ter corrida (duas abas salvando juntas),
     * a linha do usuário é travada com SELECT ... FOR UPDATE antes de checar.
     */
    @Transactional
    @Audited(action = "HORAS_LANCADAS", entity = "LANCAMENTO")
    @CacheEvict(cacheNames = CacheNames.DASHBOARD, allEntries = true)
    public TimeEntryDTO saveTimeEntry(TimeEntryDTO dto) {
        UserDetailsImpl me = currentUser.require();
        Long userId = dto.getUserId() == null ? me.id() : dto.getUserId();
        if (!userId.equals(me.id()) && !me.isAdmin()) {
            throw new AccessDeniedException("Você só pode lançar horas para você mesmo.");
        }

        UserEntity user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("Usuário", userId));
        TaskEntity task = taskRepository.findById(dto.getTaskId())
                .orElseThrow(() -> ResourceNotFoundException.of("Tarefa", dto.getTaskId()));
        if (task.getStatus() == TaskStatus.CANCELADA) {
            throw new BusinessException("Não dá pra lançar horas em tarefa cancelada.");
        }
        if (!dto.getEndTime().isAfter(dto.getStartTime())) {
            throw new IllegalArgumentException("O horário de término precisa ser depois do início.");
        }
        if (timeEntryRepository.existsOverlap(userId, dto.getEntryDate(), dto.getStartTime(), dto.getEndTime())) {
            throw new BusinessException("Já existe um lançamento seu nesse horário.");
        }

        TimeEntryEntity entry = new TimeEntryEntity();
        entry.setUser(user);
        entry.setTaskEntity(task);
        entry.setDescription(dto.getDescription());
        entry.setEntryDate(dto.getEntryDate());
        entry.setStartTime(dto.getStartTime());
        entry.setEndTime(dto.getEndTime());

        // A ordem aqui importa. O INSERT do lançamento pega um lock compartilhado na
        // tarefa (checagem da FK) e o UPDATE precisa de lock exclusivo nela. Com o
        // INSERT primeiro, duas pessoas lançando na mesma tarefa davam deadlock no MySQL
        // (o TimeEntryConcurrencyIT pegou isso). Fazendo o UPDATE antes, quem chega
        // depois só espera.
        taskRepository.addHours(task.getId(), entry.calculateHours());
        entry = timeEntryRepository.save(entry);
        return new TimeEntryDTO(entry);
    }

    @Transactional(readOnly = true)
    public List<TimeEntryDTO> getTimeEntriesByUserId(Long userId) {
        return timeEntryRepository.findByUserId(userId).stream().map(TimeEntryDTO::new).toList();
    }
}
