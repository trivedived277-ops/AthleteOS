package com.athleteos.dto;

import com.athleteos.enums.RegistrationStatus;
import com.athleteos.enums.TournamentStatus;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class TournamentDtos {
    private TournamentDtos() {}

    public record TournamentRequest(
        @NotNull @Positive Long sportId,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @Size(max = 255) String venue,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull LocalDateTime registrationDeadline,
        @Min(1) @Max(10000) int maxParticipants,
        TournamentStatus status
    ) {}

    public record TournamentUpdateRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @Size(max = 255) String venue,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull LocalDateTime registrationDeadline,
        @Min(1) @Max(10000) int maxParticipants,
        @NotNull TournamentStatus status
    ) {}

    public record TournamentResponse(
        Long id,
        Long sportId,
        String sportName,
        Long createdBy,
        String createdByName,
        String name,
        String description,
        String venue,
        LocalDate startDate,
        LocalDate endDate,
        LocalDateTime registrationDeadline,
        int maxParticipants,
        TournamentStatus status,
        long registeredCount,
        long approvedCount,
        long spotsRemaining,
        Long myRegistrationId,
        RegistrationStatus myRegistrationStatus,
        LocalDateTime createdAt
    ) {}

    public record RegistrationReviewRequest(
        @NotNull RegistrationStatus status
    ) {}

    public record ResultRequest(
        @Digits(integer = 8, fraction = 4) BigDecimal score,
        @Positive Integer rankingPosition,
        @Size(max = 500) String remarks
    ) {}

    public record ResultResponse(
        Long id,
        Long registrationId,
        Long tournamentId,
        String tournamentName,
        Long athleteId,
        String athleteName,
        BigDecimal score,
        Integer rankingPosition,
        String remarks,
        LocalDateTime recordedAt
    ) {}

    public record RegistrationResponse(
        Long id,
        Long tournamentId,
        String tournamentName,
        Long athleteId,
        String athleteName,
        String athleteEmail,
        String sportName,
        RegistrationStatus status,
        LocalDateTime registeredAt,
        ResultResponse result
    ) {}

    public record TournamentDetailResponse(
        TournamentResponse tournament,
        List<ResultResponse> standings
    ) {}
}
