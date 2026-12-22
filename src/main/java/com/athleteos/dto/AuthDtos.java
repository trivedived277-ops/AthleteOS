package com.athleteos.dto;

import com.athleteos.enums.ExperienceLevel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public final class AuthDtos {
    private AuthDtos() {}

    public record CsrfResponse(
        String token,
        String headerName,
        String parameterName
    ) {}

    public record AthleteBrief(
        Long id,
        Long sportId,
        String sportName,
        ExperienceLevel experienceLevel,
        String bio
    ) {}

    public record CoachBrief(
        Long id,
        Long sportId,
        String sportName,
        int experienceYears,
        String specialization,
        String bio
    ) {}

    public record CurrentUserResponse(
        Long id,
        String fullName,
        String email,
        boolean enabled,
        Set<String> roles,
        AthleteBrief athlete,
        CoachBrief coach
    ) {}

    public record PasswordChangeRequest(
        @NotBlank @Size(max = 64) String currentPassword,
        @NotBlank @Size(min = 12, max = 64) String newPassword
    ) {}
}
