package br.com.gfctech.project_manager.security;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Acesso ao usuário logado e regras de "é o próprio usuário ou é admin".
 * É usado nos @PreAuthorize como @authz.
 */
@Component("authz")
public class CurrentUser {

    public Optional<UserDetailsImpl> get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserDetailsImpl user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public UserDetailsImpl require() {
        return get().orElseThrow(() -> new IllegalStateException("Nenhum usuário autenticado"));
    }

    public Long id() {
        return require().id();
    }

    public boolean isSelf(Long userId) {
        return get().map(u -> u.id().equals(userId)).orElse(false);
    }

    public boolean isSelfOrAdmin(Long userId) {
        return get().map(u -> u.isAdmin() || u.id().equals(userId)).orElse(false);
    }

    public boolean isSelfOrManager(Long userId) {
        return get().map(u -> u.isManagerOrAdmin() || u.id().equals(userId)).orElse(false);
    }

    /** Nome usado na auditoria; "sistema" quando roda num job agendado. */
    public String auditName() {
        return get().map(UserDetailsImpl::login).orElse("sistema");
    }
}
