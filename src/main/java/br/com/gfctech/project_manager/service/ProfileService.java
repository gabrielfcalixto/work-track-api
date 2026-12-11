package br.com.gfctech.project_manager.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.dto.ProfileDTO;
import br.com.gfctech.project_manager.exceptions.UsuarioNaoEncontradoException;
import br.com.gfctech.project_manager.repository.UserRepository;

@Service
public class ProfileService {

    private final UserRepository userRepository;

    public ProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public ProfileDTO getProfile(Long userId) {
        var user = userRepository.findById(userId)
                .orElseThrow(() -> new UsuarioNaoEncontradoException("Usuário não encontrado: " + userId));
        return new ProfileDTO(user.getId(), user.getName(), user.getLogin(), user.getEmail(),
                user.getRole().name(), user.getJoinDate());
    }
}
