package br.com.gfctech.project_manager.dto;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonProperty;

import br.com.gfctech.project_manager.entity.UserEntity;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UserDTO {

    private Long id;

    @NotBlank
    private String name;

    @NotBlank
    @Pattern(regexp = "^[a-zA-Z0-9._-]{3,50}$", message = "use de 3 a 50 letras, números, ponto, hífen ou _")
    private String login;

    // o GET de usuários devolvia o hash da senha. Agora ela só entra, nunca sai.
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @NotBlank
    @Email
    private String email;

    @Pattern(regexp = "ADMIN|MANAGER|USER", message = "deve ser ADMIN, MANAGER ou USER")
    private String role;

    private LocalDate joinDate;

    private Boolean active;

    public UserDTO(UserEntity user) {
        this.id = user.getId();
        this.name = user.getName();
        this.login = user.getLogin();
        this.email = user.getEmail();
        this.role = user.getRole().name();
        this.joinDate = user.getJoinDate();
        this.active = user.isActive();
    }
}
