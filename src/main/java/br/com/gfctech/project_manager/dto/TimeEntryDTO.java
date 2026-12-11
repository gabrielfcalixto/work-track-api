package br.com.gfctech.project_manager.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;

import br.com.gfctech.project_manager.entity.TimeEntryEntity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class TimeEntryDTO {

    private Long id;

    @NotNull
    private Long taskId;

    /** Opcional: se vier vazio, o lançamento é do usuário logado. */
    private Long userId;

    @NotBlank
    private String description;

    @NotNull
    @PastOrPresent(message = "não dá pra lançar hora no futuro")
    private LocalDate entryDate;

    @NotNull
    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @NotNull
    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    private Double totalHours;

    public TimeEntryDTO(TimeEntryEntity entry) {
        this.id = entry.getId();
        this.taskId = entry.getTaskEntity().getId();
        this.userId = entry.getUser().getId();
        this.description = entry.getDescription();
        this.entryDate = entry.getEntryDate();
        this.startTime = entry.getStartTime();
        this.endTime = entry.getEndTime();
        this.totalHours = entry.getTotalHours();
    }
}
