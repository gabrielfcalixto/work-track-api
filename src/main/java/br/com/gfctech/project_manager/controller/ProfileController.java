package br.com.gfctech.project_manager.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import br.com.gfctech.project_manager.dto.ProfileDTO;
import br.com.gfctech.project_manager.service.ProfileService;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/profile")
@Tag(name = "Perfil")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public ProfileDTO getProfile(@PathVariable Long userId) {
        return profileService.getProfile(userId);
    }
}
