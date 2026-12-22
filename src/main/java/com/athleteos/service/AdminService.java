package com.athleteos.service;

import com.athleteos.dto.DashboardDtos.AdminCreateUserRequest;
import com.athleteos.dto.DashboardDtos.AdminDashboardResponse;
import com.athleteos.dto.DashboardDtos.AdminUserResponse;
import com.athleteos.dto.DashboardDtos.AuditLogResponse;
import com.athleteos.dto.DashboardDtos.CoachAssignmentRequest;
import com.athleteos.dto.DashboardDtos.CoachAssignmentResponse;
import com.athleteos.dto.DashboardDtos.SportRequest;
import com.athleteos.dto.SportResponse;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.entity.Athlete;
import com.athleteos.entity.AuditLog;
import com.athleteos.entity.Coach;
import com.athleteos.entity.CoachAthlete;
import com.athleteos.entity.Role;
import com.athleteos.entity.Sport;
import com.athleteos.entity.Tournament;
import com.athleteos.entity.User;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.enums.ExperienceLevel;
import com.athleteos.enums.RegistrationStatus;
import com.athleteos.enums.RoleName;
import com.athleteos.enums.TournamentStatus;
import com.athleteos.enums.TrainingStatus;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.AuditLogRepository;
import com.athleteos.repository.CoachAthleteRepository;
import com.athleteos.repository.CoachRepository;
import com.athleteos.repository.PerformanceRecordRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.RoleRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.TrainingSessionRepository;
import com.athleteos.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class AdminService {

    private final UserRepository users;
    private final RoleRepository roles;
    private final SportRepository sports;
    private final AthleteRepository athletes;
    private final CoachRepository coaches;
    private final CoachAthleteRepository coachAthletes;
    private final TrainingSessionRepository training;
    private final PerformanceRecordRepository records;
    private final TournamentRepository tournaments;
    private final RegistrationRepository registrations;
    private final AuditLogRepository auditRepo;
    private final PasswordService passwords;
    private final TournamentService tournamentService;
    private final AuditLogService auditLogs;

    public AdminService(
            UserRepository users,
            RoleRepository roles,
            SportRepository sports,
            AthleteRepository athletes,
            CoachRepository coaches,
            CoachAthleteRepository coachAthletes,
            TrainingSessionRepository training,
            PerformanceRecordRepository records,
            TournamentRepository tournaments,
            RegistrationRepository registrations,
            AuditLogRepository auditRepo,
            PasswordService passwords,
            TournamentService tournamentService,
            AuditLogService auditLogs) {
        this.users = users;
        this.roles = roles;
        this.sports = sports;
        this.athletes = athletes;
        this.coaches = coaches;
        this.coachAthletes = coachAthletes;
        this.training = training;
        this.records = records;
        this.tournaments = tournaments;
        this.registrations = registrations;
        this.auditRepo = auditRepo;
        this.passwords = passwords;
        this.tournamentService = tournamentService;
        this.auditLogs = auditLogs;
    }

    @Transactional(readOnly = true)
    public AdminDashboardResponse dashboard() {
        List<User> allUsers = users.findAll();
        long activeUsers = allUsers.stream().filter(User::getEnabled).count();

        Map<String, Long> usersByRole = new LinkedHashMap<>();
        for (RoleName rn : RoleName.values()) {
            usersByRole.put(rn.name(), 0L);
        }
        for (User u : allUsers) {
            for (Role r : u.getRoles()) {
                usersByRole.merge(r.getName().name(), 1L, Long::sum);
            }
        }

        List<Sport> allSports = sports.findAllByOrderByNameAsc();
        Map<String, Long> athletesBySport = new LinkedHashMap<>();
        for (Sport s : allSports) {
            long cnt = athletes.countBySportId(s.getId());
            if (cnt > 0) {
                athletesBySport.put(s.getName(), cnt);
            }
        }

        return new AdminDashboardResponse(
            allUsers.size(),
            activeUsers,
            athletes.count(),
            coaches.count(),
            allSports.size(),
            tournaments.count(),
            tournaments.countByStatus(TournamentStatus.UPCOMING),
            registrations.count(),
            registrations.countByStatus(RegistrationStatus.PENDING),
            training.count(),
            training.countByStatus(TrainingStatus.COMPLETED),
            records.count(),
            usersByRole,
            athletesBySport,
            listAuditLogs(null, null)
        );
    }

    @Transactional(readOnly = true)
    public List<AdminUserResponse> listUsers() {
        List<User> all = users.findAllByOrderByCreatedAtDescIdDesc();
        Map<Long, Athlete> athleteByUser = athletes.findAll().stream()
            .collect(Collectors.toMap(Athlete::getUserId, a -> a));
        Map<Long, Coach> coachByUser = coaches.findAll().stream()
            .collect(Collectors.toMap(Coach::getUserId, c -> c));
        Map<Long, String> sportNames = sports.findAll().stream()
            .collect(Collectors.toMap(Sport::getId, Sport::getName));

        return all.stream().map(u -> {
            Athlete a = athleteByUser.get(u.getId());
            Coach c = coachByUser.get(u.getId());
            Long sportId = a != null ? a.getSportId() : (c != null ? c.getSportId() : null);
            String sportName = sportId == null ? null : sportNames.getOrDefault(sportId, "Unknown");
            Set<String> roleNames = u.getRoles().stream().map(r -> r.getName().name()).collect(Collectors.toSet());
            return new AdminUserResponse(
                u.getId(), u.getFullName(), u.getEmail(), u.getEnabled(), roleNames,
                a == null ? null : a.getId(), c == null ? null : c.getId(), sportId, sportName, u.getCreatedAt()
            );
        }).toList();
    }

    public AdminUserResponse createUser(String adminEmail, AdminCreateUserRequest req) {
        User admin = requireUser(adminEmail);
        String email = req.email().strip().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        Sport sport = null;
        if (req.role() == RoleName.ROLE_ATHLETE || req.role() == RoleName.ROLE_COACH) {
            if (req.sportId() == null) {
                throw new IllegalArgumentException("Sport selection is required for athlete and coach accounts.");
            }
            sport = sports.findById(req.sportId())
                .orElseThrow(() -> new IllegalArgumentException("Invalid sport selected."));
        }

        Role role = roles.findByName(req.role())
            .orElseThrow(() -> new IllegalStateException("Role definition missing: " + req.role()));

        User user = new User();
        user.setFullName(req.fullName().strip());
        user.setEmail(email);
        user.setPasswordHash(passwords.hashPassword(req.password()));
        user.setEnabled(true);
        user.setRoles(new HashSet<>(Set.of(role)));
        User saved = users.saveAndFlush(user);

        Long athleteId = null;
        Long coachId = null;
        if (req.role() == RoleName.ROLE_ATHLETE && sport != null) {
            Athlete a = new Athlete();
            a.setUserId(saved.getId());
            a.setSportId(sport.getId());
            a.setExperienceLevel(req.experienceLevel() == null ? ExperienceLevel.BEGINNER : req.experienceLevel());
            a.setBio(trimToNull(req.bio()));
            athleteId = athletes.save(a).getId();
        } else if (req.role() == RoleName.ROLE_COACH && sport != null) {
            Coach c = new Coach();
            c.setUserId(saved.getId());
            c.setSportId(sport.getId());
            c.setExperienceYears(req.experienceYears() == null ? 0 : req.experienceYears());
            c.setSpecialization(trimToNull(req.specialization()));
            c.setBio(trimToNull(req.bio()));
            coachId = coaches.save(c).getId();
        }

        auditLogs.record(admin.getId(), "CREATE_USER_" + req.role().name(), "USER", saved.getId(), AuditOutcome.SUCCESS);
        return new AdminUserResponse(
            saved.getId(), saved.getFullName(), saved.getEmail(), saved.getEnabled(),
            Set.of(req.role().name()), athleteId, coachId,
            sport == null ? null : sport.getId(), sport == null ? null : sport.getName(),
            saved.getCreatedAt()
        );
    }

    public AdminUserResponse updateUserStatus(String adminEmail, Long userId, boolean enabled) {
        User admin = requireUser(adminEmail);
        if (admin.getId().equals(userId) && !enabled) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot disable your own admin account.");
        }
        User target = users.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        target.setEnabled(enabled);
        users.save(target);
        auditLogs.record(admin.getId(), enabled ? "ENABLE_USER" : "DISABLE_USER",
            "USER", target.getId(), AuditOutcome.SUCCESS);
        return listUsers().stream().filter(u -> u.id().equals(userId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly = true)
    public List<CoachAssignmentResponse> listAssignments() {
        List<CoachAthlete> links = coachAthletes.findAll();
        if (links.isEmpty()) {
            return List.of();
        }
        Map<Long, Coach> coachMap = coaches.findAll().stream().collect(Collectors.toMap(Coach::getId, c -> c));
        Map<Long, Athlete> athleteMap = athletes.findAll().stream().collect(Collectors.toMap(Athlete::getId, a -> a));
        Map<Long, User> userMap = users.findAll().stream().collect(Collectors.toMap(User::getId, u -> u));
        Map<Long, String> sportNames = sports.findAll().stream().collect(Collectors.toMap(Sport::getId, Sport::getName));

        return links.stream().map(link -> {
            Coach c = coachMap.get(link.getCoachId());
            Athlete a = athleteMap.get(link.getAthleteId());
            User cu = c == null ? null : userMap.get(c.getUserId());
            User au = a == null ? null : userMap.get(a.getUserId());
            String sName = a == null ? "Unknown" : sportNames.getOrDefault(a.getSportId(), "Unknown");
            return new CoachAssignmentResponse(
                link.getCoachId(),
                cu == null ? "Unknown" : cu.getFullName(),
                cu == null ? "" : cu.getEmail(),
                link.getAthleteId(),
                au == null ? "Unknown" : au.getFullName(),
                au == null ? "" : au.getEmail(),
                sName,
                link.getAssignedAt()
            );
        }).toList();
    }

    public CoachAssignmentResponse assignCoachAthlete(String adminEmail, CoachAssignmentRequest req) {
        User admin = requireUser(adminEmail);
        Coach coach = coaches.findById(req.coachId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coach not found."));
        Athlete athlete = athletes.findById(req.athleteId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Athlete not found."));

        if (coachAthletes.existsByCoachIdAndAthleteId(coach.getId(), athlete.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This coach is already assigned to this athlete.");
        }

        CoachAthlete link = new CoachAthlete();
        link.setCoachId(coach.getId());
        link.setAthleteId(athlete.getId());
        coachAthletes.saveAndFlush(link);

        auditLogs.record(admin.getId(), "ASSIGN_COACH_ATHLETE", "COACH_ATHLETE", athlete.getId(), AuditOutcome.SUCCESS);
        return listAssignments().stream()
            .filter(l -> l.coachId().equals(coach.getId()) && l.athleteId().equals(athlete.getId()))
            .findFirst().orElseThrow();
    }

    public void unassignCoachAthlete(String adminEmail, Long coachId, Long athleteId) {
        User admin = requireUser(adminEmail);
        if (!coachAthletes.existsByCoachIdAndAthleteId(coachId, athleteId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found.");
        }
        coachAthletes.deleteByCoachIdAndAthleteId(coachId, athleteId);
        auditLogs.record(admin.getId(), "UNASSIGN_COACH_ATHLETE", "COACH_ATHLETE", athleteId, AuditOutcome.SUCCESS);
    }

    public SportResponse createSport(String adminEmail, SportRequest req) {
        User admin = requireUser(adminEmail);
        String name = req.name().strip();
        if (sports.findByNameIgnoreCase(name).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A sport with this name already exists.");
        }
        Sport s = new Sport();
        s.setName(name);
        s.setDescription(trimToNull(req.description()));
        Sport saved = sports.save(s);
        auditLogs.record(admin.getId(), "CREATE_SPORT", "SPORT", saved.getId(), AuditOutcome.SUCCESS);
        return new SportResponse(saved.getId(), saved.getName(), saved.getDescription());
    }

    public SportResponse updateSport(String adminEmail, Long sportId, SportRequest req) {
        User admin = requireUser(adminEmail);
        Sport s = sports.findById(sportId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sport not found."));
        String name = req.name().strip();
        sports.findByNameIgnoreCase(name).ifPresent(existing -> {
            if (!existing.getId().equals(sportId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Another sport already uses this name.");
            }
        });
        s.setName(name);
        s.setDescription(trimToNull(req.description()));
        Sport saved = sports.save(s);
        auditLogs.record(admin.getId(), "UPDATE_SPORT", "SPORT", saved.getId(), AuditOutcome.SUCCESS);
        return new SportResponse(saved.getId(), saved.getName(), saved.getDescription());
    }

    public void deleteSport(String adminEmail, Long sportId) {
        User admin = requireUser(adminEmail);
        Sport s = sports.findById(sportId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sport not found."));
        if (athletes.countBySportId(sportId) > 0 || coaches.countBySportId(sportId) > 0
                || !tournaments.findBySportIdOrderByStartDateDesc(sportId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot delete a sport that has associated athletes, coaches, or tournaments.");
        }
        sports.delete(s);
        auditLogs.record(admin.getId(), "DELETE_SPORT", "SPORT", sportId, AuditOutcome.SUCCESS);
    }

    @Transactional(readOnly = true)
    public List<TournamentResponse> listTournaments() {
        return tournamentService.toResponses(tournaments.findAllByOrderByStartDateDesc(), null);
    }

    public void deleteTournament(String adminEmail, Long tournamentId) {
        User admin = requireUser(adminEmail);
        Tournament t = tournaments.findById(tournamentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));
        tournaments.delete(t);
        auditLogs.record(admin.getId(), "DELETE_TOURNAMENT", "TOURNAMENT", tournamentId, AuditOutcome.SUCCESS);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> listAuditLogs(AuditOutcome outcome, String action) {
        String filterAction = action == null ? null : action.strip();
        boolean hasAction = filterAction != null && !filterAction.isEmpty();

        List<AuditLog> entries;
        if (outcome != null && hasAction) {
            entries = auditRepo.findTop100ByOutcomeAndActionContainingIgnoreCaseOrderByCreatedAtDescIdDesc(
                outcome, filterAction);
        } else if (outcome != null) {
            entries = auditRepo.findTop100ByOutcomeOrderByCreatedAtDescIdDesc(outcome);
        } else if (hasAction) {
            entries = auditRepo.findTop100ByActionContainingIgnoreCaseOrderByCreatedAtDescIdDesc(filterAction);
        } else {
            entries = auditRepo.findTop100ByOrderByCreatedAtDescIdDesc();
        }

        Set<Long> userIds = entries.stream()
            .map(AuditLog::getUserId)
            .filter(id -> id != null)
            .collect(Collectors.toSet());
        Map<Long, String> userEmails = userIds.isEmpty()
            ? Map.of()
            : users.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, User::getEmail));

        return entries.stream().map(e -> new AuditLogResponse(
            e.getId(),
            e.getUserId(),
            e.getUserId() == null ? "anonymous" : userEmails.getOrDefault(e.getUserId(), "deleted"),
            e.getAction(),
            e.getResourceType(),
            e.getResourceId(),
            e.getOutcome(),
            e.getCreatedAt()
        )).toList();
    }

    private User requireUser(String email) {
        return users.findByEmailIgnoreCase(email.strip())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required."));
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String t = value.strip();
        return t.isEmpty() ? null : t;
    }
}
