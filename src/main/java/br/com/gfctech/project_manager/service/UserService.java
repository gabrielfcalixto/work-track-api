package br.com.gfctech.project_manager.service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import br.com.gfctech.project_manager.audit.Audited;
import br.com.gfctech.project_manager.dto.UserDTO;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.exceptions.UsuarioNaoEncontradoException;
import br.com.gfctech.project_manager.mail.EmailMessage;
import br.com.gfctech.project_manager.mail.EmailService;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.CurrentUser;

@Service
public class UserService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int RESET_CODE_MINUTES = 15;
    private static final int FIRST_ACCESS_CODE_HOURS = 24;

    private final UserRepository userRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUser currentUser;
    private final Clock clock;

    public UserService(UserRepository userRepository, EmailService emailService, PasswordEncoder passwordEncoder,
            CurrentUser currentUser, Clock clock) {
        this.userRepository = userRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<UserDTO> getAllUsers() {
        return userRepository.findAll().stream().map(UserDTO::new).toList();
    }

    @Transactional(readOnly = true)
    public UserDTO getUserById(Long id) {
        return new UserDTO(find(id));
    }

    /**
     * Cria o usuário sem senha e manda um código de primeiro acesso por e-mail.
     * (Antes a senha era gerada e enviada em texto puro no e-mail.)
     */
    @Transactional
    @Audited(action = "USUARIO_CRIADO", entity = "USUARIO")
    public UserDTO addUser(UserDTO dto) {
        if (userRepository.existsByEmail(dto.getEmail())) {
            throw new BusinessException("O e-mail já está em uso.");
        }
        if (userRepository.existsByLogin(dto.getLogin())) {
            throw new BusinessException("O login já está em uso.");
        }
        UserEntity user = new UserEntity(dto.getName(), dto.getLogin(), dto.getEmail(),
                dto.getRole() == null ? Role.USER : Role.valueOf(dto.getRole()));
        user.setJoinDate(LocalDate.now(clock));
        String code = newCode();
        user.setResetPasswordCode(passwordEncoder.encode(code));
        user.setCodeExpirationDate(LocalDateTime.now(clock).plusHours(FIRST_ACCESS_CODE_HOURS));
        userRepository.save(user);

        emailService.sendAfterCommit(EmailMessage.text(user.getEmail(), "Bem-vindo ao WorkTrack", """
                Olá, %s!

                Seu acesso ao WorkTrack foi criado. Seu login é: %s

                Para definir sua senha, use a opção "Esqueci minha senha" na tela de login
                com este código: %s (válido por %d horas).
                """.formatted(user.getName(), user.getLogin(), code, FIRST_ACCESS_CODE_HOURS)));
        return new UserDTO(user);
    }

    /** Atualiza dados cadastrais. Papel e senha têm endpoints próprios. */
    @Transactional
    @Audited(action = "USUARIO_ATUALIZADO", entity = "USUARIO")
    public UserDTO updateUser(Long id, UserDTO dto) {
        UserEntity user = find(id);
        userRepository.findByEmail(dto.getEmail())
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> { throw new BusinessException("O e-mail já está em uso."); });
        user.setName(dto.getName());
        user.setLogin(dto.getLogin());
        user.setEmail(dto.getEmail());
        if (dto.getRole() != null && currentUser.require().isAdmin()) {
            user.setRole(Role.valueOf(dto.getRole()));
        }
        return new UserDTO(user);
    }

    @Transactional
    @Audited(action = "PERMISSAO_ALTERADA", entity = "USUARIO")
    public UserDTO updatePermissions(Long id, String role) {
        if (currentUser.isSelf(id)) {
            throw new BusinessException("Você não pode alterar a própria permissão.");
        }
        UserEntity user = find(id);
        try {
            user.setRole(Role.valueOf(role.toUpperCase()));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalArgumentException("Permissão inválida: " + role + ". Use ADMIN, MANAGER ou USER.");
        }
        return new UserDTO(user);
    }

    /**
     * Não apaga de verdade: usuário com horas lançadas e faturas emitidas
     * precisa continuar existindo no histórico. Só perde o acesso.
     */
    @Transactional
    @Audited(action = "USUARIO_DESATIVADO", entity = "USUARIO")
    public void deleteUser(Long id) {
        if (currentUser.isSelf(id)) {
            throw new BusinessException("Você não pode desativar o próprio usuário.");
        }
        find(id).setActive(false);
    }

    @Transactional
    @Audited(action = "USUARIO_REATIVADO", entity = "USUARIO")
    public UserDTO reactivate(Long id) {
        UserEntity user = find(id);
        user.setActive(true);
        return new UserDTO(user);
    }

    @Transactional
    @Audited(action = "SENHA_ALTERADA", entity = "USUARIO")
    public void changePassword(Long userId, String oldPassword, String newPassword) {
        UserEntity user = find(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("A senha atual está incorreta.");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BusinessException("A nova senha deve ser diferente da atual.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        emailService.sendAfterCommit(EmailMessage.text(user.getEmail(), "Sua senha foi alterada", """
                Olá, %s.

                A senha da sua conta no WorkTrack acabou de ser alterada.
                Se não foi você, fale com o administrador.
                """.formatted(user.getName())));
    }

    /**
     * Gera o código de recuperação. Se o e-mail não existe, não faz nada e não avisa:
     * responder "usuário não encontrado" deixa qualquer um descobrir quem tem conta.
     */
    @Transactional
    public void generatePasswordResetCode(String email) {
        userRepository.findByEmail(email).filter(UserEntity::isActive).ifPresent(user -> {
            String code = newCode();
            user.setResetPasswordCode(passwordEncoder.encode(code)); // código também não fica em texto puro
            user.setCodeExpirationDate(LocalDateTime.now(clock).plusMinutes(RESET_CODE_MINUTES));
            emailService.sendAfterCommit(EmailMessage.text(user.getEmail(), "Recuperação de senha", """
                    Olá, %s.

                    Seu código de recuperação é: %s
                    Ele vale por %d minutos.
                    """.formatted(user.getName(), code, RESET_CODE_MINUTES)));
        });
    }

    @Transactional
    public void resetPassword(String email, String code, String newPassword) {
        UserEntity user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("Código inválido ou expirado."));
        boolean valid = user.getResetPasswordCode() != null
                && user.getCodeExpirationDate() != null
                && user.getCodeExpirationDate().isAfter(LocalDateTime.now(clock))
                && passwordEncoder.matches(code, user.getResetPasswordCode());
        if (!valid) {
            throw new BusinessException("Código inválido ou expirado.");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setResetPasswordCode(null);
        user.setCodeExpirationDate(null);
    }

    private UserEntity find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new UsuarioNaoEncontradoException("Usuário não encontrado: " + id));
    }

    private static String newCode() {
        return String.format("%06d", RANDOM.nextInt(1_000_000));
    }
}
