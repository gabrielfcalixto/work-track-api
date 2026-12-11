package br.com.gfctech.project_manager.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import br.com.gfctech.project_manager.entity.ProjectEntity;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.enums.ProjectStatus;

public interface ProjectRepository extends JpaRepository<ProjectEntity, Long> {

    long countByManager(UserEntity manager);

    long countByManagerId(Long managerId);

    long countByStatus(ProjectStatus status);

    boolean existsByClientId(Long clientId);
}
