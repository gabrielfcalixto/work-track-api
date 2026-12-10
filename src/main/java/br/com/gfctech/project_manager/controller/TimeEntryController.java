package br.com.gfctech.project_manager.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import br.com.gfctech.project_manager.dto.TimeEntryDTO;
import br.com.gfctech.project_manager.service.TimeEntryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/time-entries")
@Tag(name = "Lançamento de horas")
public class TimeEntryController {

    private final TimeEntryService timeEntryService;

    public TimeEntryController(TimeEntryService timeEntryService) {
        this.timeEntryService = timeEntryService;
    }

    @PostMapping("/add")
    @ResponseStatus(HttpStatus.CREATED)
    public TimeEntryDTO createTimeEntry(@Valid @RequestBody TimeEntryDTO entry) {
        return timeEntryService.saveTimeEntry(entry);
    }

    @GetMapping("/user/{userId}")
    @PreAuthorize("@authz.isSelfOrManager(#userId)")
    public List<TimeEntryDTO> getUserTimeEntries(@PathVariable Long userId) {
        return timeEntryService.getTimeEntriesByUserId(userId);
    }
}
