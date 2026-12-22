package com.athleteos.dto;

import com.athleteos.enums.Intensity;
import com.athleteos.enums.TrainingStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class TrainingDtos {
    private TrainingDtos() {}

    public record TrainingRequest(
        @NotBlank @Size(max = 150) String title,
        @Size(max = 1000) String description,
        @NotNull LocalDateTime sessionDate,
        @Min(1) @Max(1440) int durationMinutes,
        @NotNull Intensity intensity
    ) {}

    public record TrainingResponse(
        Long id,
        Long athleteId,
        String athleteName,
        Long coachId,
        String coachName,
        String title,
        String description,
        LocalDateTime sessionDate,
        int durationMinutes,
        Intensity intensity,
        TrainingStatus status,
        LocalDateTime createdAt
    ) {}
}
