package com.athleteos.config;

import com.athleteos.entity.Athlete;
import com.athleteos.entity.Role;
import com.athleteos.entity.Sport;
import com.athleteos.entity.User;
import com.athleteos.enums.ExperienceLevel;
import com.athleteos.enums.RoleName;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.CoachAthleteRepository;
import com.athleteos.repository.CoachRepository;
import com.athleteos.repository.PerformanceRecordRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.ResultRepository;
import com.athleteos.repository.RoleRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.TrainingSessionRepository;
import com.athleteos.repository.UserRepository;
import com.athleteos.service.AuditLogService;
import com.athleteos.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DemoDataSeederTest {

    @Test
    void skipsSafelyWhenTargetAthleteNotFound() {
        UserRepository users = mock(UserRepository.class);
        RoleRepository roles = mock(RoleRepository.class);
        SportRepository sports = mock(SportRepository.class);
        AthleteRepository athletes = mock(AthleteRepository.class);
        CoachRepository coaches = mock(CoachRepository.class);
        CoachAthleteRepository coachAthletes = mock(CoachAthleteRepository.class);
        TrainingSessionRepository training = mock(TrainingSessionRepository.class);
        PerformanceRecordRepository records = mock(PerformanceRecordRepository.class);
        TournamentRepository tournaments = mock(TournamentRepository.class);
        RegistrationRepository registrations = mock(RegistrationRepository.class);
        ResultRepository results = mock(ResultRepository.class);
        PasswordService passwords = mock(PasswordService.class);
        AuditLogService auditLogs = mock(AuditLogService.class);

        Sport karate = new Sport();
        ReflectionTestUtils.setField(karate, "id", 2L);
        karate.setName("Karate");
        Role rA = new Role(); rA.setName(RoleName.ROLE_ATHLETE);
        Role rC = new Role(); rC.setName(RoleName.ROLE_COACH);

        when(sports.findByNameIgnoreCase("Karate")).thenReturn(Optional.of(karate));
        when(roles.findByName(RoleName.ROLE_ATHLETE)).thenReturn(Optional.of(rA));
        when(roles.findByName(RoleName.ROLE_COACH)).thenReturn(Optional.of(rC));
        when(users.findAll()).thenReturn(List.of());

        DemoDataSeeder seeder = new DemoDataSeeder(
            users, roles, sports, athletes, coaches, coachAthletes,
            training, records, tournaments, registrations, results,
            passwords, auditLogs, ""
        );
        seeder.run(new DefaultApplicationArguments());

        verify(training, never()).save(any());
        verify(records, never()).save(any());
        verify(tournaments, never()).save(any());
        verify(users, never()).save(any());
        verify(users, never()).saveAndFlush(any());
    }
}
