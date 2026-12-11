package br.com.gfctech.project_manager.service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.Audited;
import br.com.gfctech.project_manager.dto.ProjectDTO;
import br.com.gfctech.project_manager.entity.ProjectEntity;
import br.com.gfctech.project_manager.enums.ProjectStatus;
import br.com.gfctech.project_manager.exceptions.ResourceNotFoundException;
import br.com.gfctech.project_manager.repository.ClientRepository;
import br.com.gfctech.project_manager.repository.ProjectRepository;
import br.com.gfctech.project_manager.repository.UserRepository;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ClientRepository clientRepository;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository,
            ClientRepository clientRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.clientRepository = clientRepository;
    }

    @Transactional(readOnly = true)
    public List<ProjectDTO> getAllProjects() {
        return projectRepository.findAll().stream().map(ProjectDTO::new).toList();
    }

    @Transactional(readOnly = true)
    public ProjectDTO getProjectById(Long id) {
        return new ProjectDTO(find(id));
    }

    @Transactional
    @Audited(action = "PROJETO_CRIADO", entity = "PROJETO")
    public ProjectDTO addProject(ProjectDTO dto) {
        ProjectEntity project = new ProjectEntity();
        apply(dto, project);
        return new ProjectDTO(projectRepository.save(project));
    }

    @Transactional
    @Audited(action = "PROJETO_ATUALIZADO", entity = "PROJETO")
    public ProjectDTO updateProject(Long id, ProjectDTO dto) {
        ProjectEntity project = find(id);
        apply(dto, project);
        return new ProjectDTO(project);
    }

    @Transactional
    @Audited(action = "PROJETO_STATUS", entity = "PROJETO")
    public ProjectDTO updateStatus(Long id, String status) {
        ProjectEntity project = find(id);
        try {
            project.setStatus(ProjectStatus.valueOf(status.toUpperCase()));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("Status inválido: " + status);
        }
        return new ProjectDTO(project);
    }

    @Transactional
    @Audited(action = "PROJETO_REMOVIDO", entity = "PROJETO")
    public void deleteProject(Long id) {
        projectRepository.delete(find(id));
    }

    private void apply(ProjectDTO dto, ProjectEntity project) {
        if (dto.getStartDate().isAfter(dto.getDeadline())) {
            throw new IllegalArgumentException("A data de início não pode ser depois do prazo.");
        }
        project.setName(dto.getName());
        project.setDescription(dto.getDescription());
        project.setHours(dto.getHours());
        project.setStatus(dto.getStatus());
        project.setStartDate(dto.getStartDate());
        project.setDeadline(dto.getDeadline());
        project.setHourlyRate(dto.getHourlyRate() == null ? BigDecimal.ZERO : dto.getHourlyRate());
        project.setManager(userRepository.findById(dto.getManagerId())
                .orElseThrow(() -> ResourceNotFoundException.of("Gestor", dto.getManagerId())));
        project.setClient(clientRepository.findById(dto.getClientId())
                .orElseThrow(() -> ResourceNotFoundException.of("Cliente", dto.getClientId())));
        project.setTeamMembers(new HashSet<>(userRepository.findAllById(
                dto.getTeamMemberIds() == null ? List.of() : dto.getTeamMemberIds())));
    }

    private ProjectEntity find(Long id) {
        return projectRepository.findById(id).orElseThrow(() -> ResourceNotFoundException.of("Projeto", id));
    }
}
