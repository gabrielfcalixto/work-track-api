package br.com.gfctech.project_manager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import br.com.gfctech.project_manager.dto.UserDTO;
import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;
import br.com.gfctech.project_manager.exceptions.BusinessException;
import br.com.gfctech.project_manager.mail.EmailMessage;
import br.com.gfctech.project_manager.mail.EmailService;
import br.com.gfctech.project_manager.repository.UserRepository;
import br.com.gfctech.project_manager.security.CurrentUser;

class UserServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final EmailService email = mock(EmailService.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // custo baixo só pra teste
    private final CurrentUser currentUser = mock(CurrentUser.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);
    private final UserService service = new UserService(users, email, encoder, currentUser, clock);

    private UserEntity carla;

    @BeforeEach
    void setUp() {
        carla = new UserEntity("Carla", "carla", "carla@x.com", Role.USER);
        carla.setId(3L);
        carla.setPassword(encoder.encode("senha-antiga"));
        when(users.findById(3L)).thenReturn(Optional.of(carla));
        when(users.findByEmail("carla@x.com")).thenReturn(Optional.of(carla));
    }

    @Test
    void novoUsuarioNaoRecebeSenhaPorEmailERecebeCodigoComHash() {
        when(users.save(any())).thenAnswer(inv -> inv.getArgument(0));
        var dto = new UserDTO();
        dto.setName("Novo");
        dto.setLogin("novo");
        dto.setEmail("novo@x.com");
        dto.setRole("USER");

        service.addUser(dto);

        var salvo = ArgumentCaptor.forClass(UserEntity.class);
        verify(users).save(salvo.capture());
        assertThat(salvo.getValue().getPassword()).isNull();
        assertThat(salvo.getValue().getResetPasswordCode()).startsWith("$2a$"); // bcrypt, não o código puro

        var mensagem = ArgumentCaptor.forClass(EmailMessage.class);
        verify(email).sendAfterCommit(mensagem.capture());
        assertThat(mensagem.getValue().body()).doesNotContainIgnoringCase("senha:");
    }

    @Test
    void emailDuplicado() {
        when(users.existsByEmail("carla@x.com")).thenReturn(true);
        var dto = new UserDTO();
        dto.setEmail("carla@x.com");

        assertThatThrownBy(() -> service.addUser(dto)).isInstanceOf(BusinessException.class);
    }

    @Test
    void ninguemMudaAPropriaPermissao() {
        when(currentUser.isSelf(3L)).thenReturn(true);

        assertThatThrownBy(() -> service.updatePermissions(3L, "ADMIN")).isInstanceOf(BusinessException.class);
        assertThat(carla.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void desativarNaoApagaORegistro() {
        service.deleteUser(3L);

        assertThat(carla.isActive()).isFalse();
        verify(users, never()).delete(any());
    }

    @Test
    void trocaSenhaExigeASenhaAtualCorreta() {
        assertThatThrownBy(() -> service.changePassword(3L, "errada", "nova-senha-123"))
                .isInstanceOf(BusinessException.class);

        service.changePassword(3L, "senha-antiga", "nova-senha-123");
        assertThat(encoder.matches("nova-senha-123", carla.getPassword())).isTrue();
    }

    @Test
    void emailInexistenteNaRecuperacaoNaoDaErroNemEnviaNada() {
        when(users.findByEmail("ninguem@x.com")).thenReturn(Optional.empty());

        service.generatePasswordResetCode("ninguem@x.com");

        verify(email, never()).sendAfterCommit(any());
    }

    @Test
    void resetComCodigoCertoTrocaASenhaEInvalidaOCodigo() {
        carla.setResetPasswordCode(encoder.encode("123456"));
        carla.setCodeExpirationDate(LocalDateTime.of(2026, 12, 10, 12, 10));

        service.resetPassword("carla@x.com", "123456", "senha-nova-123");

        assertThat(encoder.matches("senha-nova-123", carla.getPassword())).isTrue();
        assertThat(carla.getResetPasswordCode()).isNull();
    }

    @Test
    void resetComCodigoExpirado() {
        carla.setResetPasswordCode(encoder.encode("123456"));
        carla.setCodeExpirationDate(LocalDateTime.of(2026, 12, 10, 11, 59));

        assertThatThrownBy(() -> service.resetPassword("carla@x.com", "123456", "senha-nova-123"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void resetComCodigoErrado() {
        carla.setResetPasswordCode(encoder.encode("123456"));
        carla.setCodeExpirationDate(LocalDateTime.of(2026, 12, 10, 12, 10));

        assertThatThrownBy(() -> service.resetPassword("carla@x.com", "654321", "senha-nova-123"))
                .isInstanceOf(BusinessException.class);
    }
}
