package com.athleteos.service;

import com.athleteos.dto.AuthDtos.AthleteBrief;
import com.athleteos.dto.AuthDtos.CoachBrief;
import com.athleteos.dto.AuthDtos.CurrentUserResponse;
import com.athleteos.dto.AuthDtos.PasswordChangeRequest;
import com.athleteos.dto.RegisterRequest;
import com.athleteos.dto.UserResponse;
import com.athleteos.entity.Athlete;
import com.athleteos.entity.Coach;
import com.athleteos.entity.Role;
import com.athleteos.entity.Sport;
import com.athleteos.entity.User;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.enums.ExperienceLevel;
import com.athleteos.enums.RoleName;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.CoachRepository;
import com.athleteos.repository.RoleRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final SportRepository sports;
    private final AthleteRepository athletes;
    private final CoachRepository coaches;
    private final PasswordService passwords;
    private final AuditLogService auditLogs;

    public AuthService(
            UserRepository users,
            RoleRepository roles,
            SportRepository sports,
            AthleteRepository athletes,
            CoachRepository coaches,
            PasswordService passwords,
            AuditLogService auditLogs) {
        this.users = users;
        this.roles = roles;
        this.sports = sports;
        this.athletes = athletes;
        this.coaches = coaches;
        this.passwords = passwords;
        this.auditLogs = auditLogs;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);

        if (users.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Unable to register with this email.");
        }

        Sport sport = sports.findById(request.sportId())
            .orElseThrow(() -> new IllegalArgumentException("Invalid sport selected."));

        Role role = roles.findByName(RoleName.ROLE_ATHLETE)
            .orElseThrow(() -> new IllegalStateException("Default role is missing."));

        User user = new User();
        user.setFullName(request.fullName().strip());
        user.setEmail(email);
        user.setPasswordHash(passwords.hashPassword(request.password()));
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));

        User saved = users.saveAndFlush(user);

        Athlete athlete = new Athlete();
        athlete.setUserId(saved.getId());
        athlete.setSportId(sport.getId());
        athlete.setExperienceLevel(ExperienceLevel.BEGINNER);
        athletes.save(athlete);

        auditLogs.record(saved.getId(), "REGISTER", "USER", saved.getId(), AuditOutcome.SUCCESS);

        return new UserResponse(
            saved.getId(),
            saved.getFullName(),
            saved.getEmail(),
            saved.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet()));
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse currentUser(String email) {
        User user = users.findByEmailIgnoreCase(email.strip())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session not found."));

        AthleteBrief athleteBrief = athletes.findByUserId(user.getId())
            .map(a -> {
                String sportName = sports.findById(a.getSportId()).map(Sport::getName).orElse("Unknown");
                return new AthleteBrief(a.getId(), a.getSportId(), sportName, a.getExperienceLevel(), a.getBio());
            })
            .orElse(null);

        CoachBrief coachBrief = coaches.findByUserId(user.getId())
            .map(c -> {
                String sportName = sports.findById(c.getSportId()).map(Sport::getName).orElse("Unknown");
                return new CoachBrief(c.getId(), c.getSportId(), sportName,
                    c.getExperienceYears(), c.getSpecialization(), c.getBio());
            })
            .orElse(null);

        Set<String> roleNames = user.getRoles().stream()
            .map(r -> r.getName().name())
            .collect(Collectors.toSet());

        return new CurrentUserResponse(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getEnabled(),
            roleNames,
            athleteBrief,
            coachBrief
        );
    }

    @Transactional
    public void changePassword(String email, PasswordChangeRequest request) {
        User user = users.findByEmailIgnoreCase(email.strip())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session not found."));

        if (!passwords.verifyPassword(request.currentPassword(), user.getPasswordHash())) {
            auditLogs.record(user.getId(), "CHANGE_PASSWORD", "USER", user.getId(), AuditOutcome.FAILURE);
            throw new IllegalArgumentException("Current password is incorrect.");
        }

        if (request.currentPassword().equals(request.newPassword())) {
            throw new IllegalArgumentException("New password must be different from your current password.");
        }

        user.setPasswordHash(passwords.hashPassword(request.newPassword()));
        users.save(user);
        auditLogs.record(user.getId(), "CHANGE_PASSWORD", "USER", user.getId(), AuditOutcome.SUCCESS);
    }
}
