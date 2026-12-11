package br.com.gfctech.project_manager.security;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import br.com.gfctech.project_manager.entity.UserEntity;
import br.com.gfctech.project_manager.entity.UserEntity.Role;

/**
 * Usuário autenticado. Guarda só o necessário, sem a entidade JPA inteira,
 * pra não carregar entidade "solta" de uma request pra outra.
 */
public record UserDetailsImpl(
        Long id,
        String name,
        String login,
        String email,
        String password,
        Role role,
        LocalDate joinDate,
        boolean active) implements UserDetails {

    public static UserDetailsImpl from(UserEntity user) {
        return new UserDetailsImpl(user.getId(), user.getName(), user.getLogin(), user.getEmail(),
                user.getPassword(), user.getRole(), user.getJoinDate(), user.isActive());
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return login;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean isManagerOrAdmin() {
        return role == Role.ADMIN || role == Role.MANAGER;
    }
}
