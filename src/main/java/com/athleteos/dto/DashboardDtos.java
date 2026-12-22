package com.athleteos.dto;

import com.athleteos.dto.AuthDtos.AthleteBrief;
import com.athleteos.dto.AuthDtos.CoachBrief;
import com.athleteos.dto.PerformanceDtos.PerformanceAnalyticsResponse;
import com.athleteos.dto.PerformanceDtos.PerformanceResponse;
import com.athleteos.dto.TournamentDtos.RegistrationResponse;
import com.athleteos.dto.TournamentDtos.ResultResponse;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.dto.TrainingDtos.TrainingResponse;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.enums.ExperienceLevel;
import com.athleteos.enums.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record AthleteProfileUpdateRequest(
        @NotNull ExperienceLevel experienceLevel,
        @Size(max = 500) String bio
    ) {}

    public record CoachProfileUpdateRequest(
        @Min(0) @Max(80) int experienceYears,
        @Size(max = 150) String specialization,
        @Size(max = 500) String bio
    ) {}

    public record AssignedCoachDto(
        Long coachId,
        String fullName,
        String email,
        String sportName,
        int experienceYears,
        String specialization
    ) {}

    public record AthleteDashboardResponse(
        AthleteBrief profile,
        List<AssignedCoachDto> coaches,
        PerformanceAnalyticsResponse analytics,
        List<TrainingResponse> training,
        List<PerformanceResponse> performance,
        List<TournamentResponse> tournaments,
        List<RegistrationResponse> registrations,
        List<ResultResponse> results
    ) {}

    public record CoachAthleteSummaryDto(
        Long athleteId,
        Long userId,
        String fullName,
        String email,
        Long sportId,
        String sportName,
        ExperienceLevel experienceLevel,
        int totalSessions,
        int completedSessions,
        int completedMinutes,
        int performanceCount,
        int tournamentCount,
        LocalDateTime assignedAt
    ) {}

    public record CoachAthleteDetailResponse(
        CoachAthleteSummaryDto athlete,
        PerformanceAnalyticsResponse analytics,
        List<TrainingResponse> training,
        List<PerformanceResponse> performance,
        List<RegistrationResponse> registrations,
        List<ResultResponse> results
    ) {}

    public record CoachDashboardResponse(
        CoachBrief profile,
        boolean adminView,
        int assignedAthletesCount,
        int totalSessionsCount,
        int completedSessionsCount,
        int activeTournamentsCount,
        long pendingRegistrationsCount,
        List<CoachAthleteSummaryDto> athletes,
        List<TrainingResponse> recentSessions,
        List<TournamentResponse> tournaments
    ) {}

    public record AdminUserResponse(
        Long id,
        String fullName,
        String email,
        boolean enabled,
        Set<String> roles,
        Long athleteId,
        Long coachId,
        Long sportId,
        String sportName,
        LocalDateTime createdAt
    ) {}

    public record AdminCreateUserRequest(
        @NotBlank @Size(min = 2, max = 120) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 12, max = 64) String password,
        @NotNull RoleName role,
        @Positive Long sportId,
        ExperienceLevel experienceLevel,
        @Min(0) @Max(80) Integer experienceYears,
        @Size(max = 150) String specialization,
        @Size(max = 500) String bio
    ) {}

    public record UserStatusRequest(
        @NotNull Boolean enabled
    ) {}

    public record CoachAssignmentRequest(
        @NotNull @Positive Long coachId,
        @NotNull @Positive Long athleteId
    ) {}

    public record CoachAssignmentResponse(
        Long coachId,
        String coachName,
        String coachEmail,
        Long athleteId,
        String athleteName,
        String athleteEmail,
        String sportName,
        LocalDateTime assignedAt
    ) {}

    public record SportRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description
    ) {}

    public record AuditLogResponse(
        Long id,
        Long userId,
        String userEmail,
        String action,
        String resourceType,
        Long resourceId,
        AuditOutcome outcome,
        LocalDateTime createdAt
    ) {}

    public record AdminDashboardResponse(
        long totalUsers,
        long activeUsers,
        long totalAthletes,
        long totalCoaches,
        long totalSports,
        long totalTournaments,
        long upcomingTournaments,
        long totalRegistrations,
        long pendingRegistrations,
        long totalTrainingSessions,
        long completedTrainingSessions,
        long totalPerformanceRecords,
        Map<String, Long> usersByRole,
        Map<String, Long> athletesBySport,
        List<AuditLogResponse> recentAuditLogs
    ) {}
}
