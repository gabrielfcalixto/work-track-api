package br.com.gfctech.project_manager.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.gfctech.project_manager.dto.ChangePasswordRequest;
import br.com.gfctech.project_manager.dto.UserDTO;
import br.com.gfctech.project_manager.service.UserService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/user")
@Tag(name = "Usuários")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public List<UserDTO> getAllUsers() {
        return userService.getAllUsers();
    }

    @PostMapping("/add")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public UserDTO addUser(@Valid @RequestBody UserDTO user) {
        return userService.addUser(user);
    }

    @GetMapping("/{id}")
    @PreAuthorize("@authz.isSelfOrManager(#id)")
    public UserDTO getUserById(@PathVariable Long id) {
        return userService.getUserById(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@authz.isSelfOrAdmin(#id)")
    public UserDTO updateUser(@PathVariable Long id, @Valid @RequestBody UserDTO user) {
        return userService.updateUser(id, user);
    }

    @PatchMapping("/permissions/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDTO updatePermissions(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return userService.updatePermissions(id, body.get("role"));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDTO reactivate(@PathVariable Long id) {
        return userService.reactivate(id);
    }

    @PutMapping("/{id}/change-password")
    @PreAuthorize("@authz.isSelf(#id)")
    public Map<String, String> changePassword(@PathVariable Long id, @Valid @RequestBody ChangePasswordRequest body) {
        userService.changePassword(id, body.oldPassword(), body.newPassword());
        return Map.of("message", "Senha alterada com sucesso!");
    }
}
