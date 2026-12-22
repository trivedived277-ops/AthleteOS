package com.athleteos.service;

import com.athleteos.dto.AuthDtos.CoachBrief;
import com.athleteos.dto.DashboardDtos.CoachAthleteDetailResponse;
import com.athleteos.dto.DashboardDtos.CoachAthleteSummaryDto;
import com.athleteos.dto.DashboardDtos.CoachDashboardResponse;
import com.athleteos.dto.DashboardDtos.CoachProfileUpdateRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceAnalyticsResponse;
import com.athleteos.dto.PerformanceDtos.PerformanceRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceResponse;
import com.athleteos.dto.TournamentDtos.RegistrationResponse;
import com.athleteos.dto.TournamentDtos.RegistrationReviewRequest;
import com.athleteos.dto.TournamentDtos.ResultRequest;
import com.athleteos.dto.TournamentDtos.ResultResponse;
import com.athleteos.dto.TournamentDtos.TournamentRequest;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.dto.TournamentDtos.TournamentUpdateRequest;
import com.athleteos.dto.TrainingDtos.TrainingRequest;
import com.athleteos.dto.TrainingDtos.TrainingResponse;
import com.athleteos.entity.Athlete;
import com.athleteos.entity.Coach;
import com.athleteos.entity.CoachAthlete;
import com.athleteos.entity.PerformanceRecord;
import com.athleteos.entity.Registration;
import com.athleteos.entity.Result;
import com.athleteos.entity.Sport;
import com.athleteos.entity.Tournament;
import com.athleteos.entity.TrainingSession;
import com.athleteos.entity.User;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.enums.RegistrationStatus;
import com.athleteos.enums.RoleName;
import com.athleteos.enums.TournamentStatus;
import com.athleteos.enums.TrainingStatus;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.CoachAthleteRepository;
import com.athleteos.repository.CoachRepository;
import com.athleteos.repository.PerformanceRecordRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.ResultRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.TrainingSessionRepository;
import com.athleteos.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class CoachService {

    private final UserRepository users;
    private final CoachRepository coaches;
    private final AthleteRepository athletes;
    private final CoachAthleteRepository coachAthletes;
    private final SportRepository sports;
    private final TrainingSessionRepository training;
    private final PerformanceRecordRepository records;
    private final TournamentRepository tournaments;
    private final RegistrationRepository registrations;
    private final ResultRepository results;
    private final AnalyticsService analytics;
    private final TournamentService tournamentService;
    private final AuditLogService auditLogs;

    public CoachService(
            UserRepository users,
            CoachRepository coaches,
            AthleteRepository athletes,
            CoachAthleteRepository coachAthletes,
            SportRepository sports,
            TrainingSessionRepository training,
            PerformanceRecordRepository records,
            TournamentRepository tournaments,
            RegistrationRepository registrations,
            ResultRepository results,
            AnalyticsService analytics,
            TournamentService tournamentService,
            AuditLogService auditLogs) {
        this.users = users;
        this.coaches = coaches;
        this.athletes = athletes;
        this.coachAthletes = coachAthletes;
        this.sports = sports;
        this.training = training;
        this.records = records;
        this.tournaments = tournaments;
        this.registrations = registrations;
        this.results = results;
        this.analytics = analytics;
        this.tournamentService = tournamentService;
        this.auditLogs = auditLogs;
    }

    @Transactional(readOnly = true)
    public CoachDashboardResponse dashboard(String email) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        if (coach == null && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Coach profile not found.");
        }

        Map<Long, String> sportNames = loadSportNames();
        CoachBrief brief = coach == null ? null : new CoachBrief(
            coach.getId(), coach.getSportId(), sportNames.getOrDefault(coach.getSportId(), "Unknown"),
            coach.getExperienceYears(), coach.getSpecialization(), coach.getBio());

        List<CoachAthleteSummaryDto> athleteSummaries = loadAccessibleAthletes(coach, isAdmin, sportNames);
        List<Long> athleteIds = athleteSummaries.stream().map(CoachAthleteSummaryDto::athleteId).toList();

        List<TrainingSession> sessionEntities = athleteIds.isEmpty()
            ? List.of()
            : training.findByAthleteIdInOrderBySessionDateDesc(athleteIds);

        int totalSessions = sessionEntities.size();
        int completedSessions = (int) sessionEntities.stream()
            .filter(s -> s.getStatus() == TrainingStatus.COMPLETED).count();

        List<TrainingResponse> recentSessions = toTrainingResponses(
            sessionEntities.stream().limit(25).toList());

        List<Tournament> accessibleTournaments = (isAdmin || coach == null)
            ? tournaments.findAllByOrderByStartDateDesc()
            : tournaments.findBySportIdOrderByStartDateDesc(coach.getSportId());
        List<TournamentResponse> tournamentDtos = tournamentService.toResponses(accessibleTournaments, null);

        int activeTournaments = (int) accessibleTournaments.stream()
            .filter(t -> t.getStatus() == TournamentStatus.UPCOMING || t.getStatus() == TournamentStatus.ONGOING)
            .count();

        List<Long> tIds = accessibleTournaments.stream().map(Tournament::getId).toList();
        long pendingRegs = tIds.isEmpty()
            ? 0L
            : registrations.findByTournamentIdIn(tIds).stream()
                .filter(r -> r.getStatus() == RegistrationStatus.PENDING).count();

        return new CoachDashboardResponse(
            brief,
            isAdmin && coach == null,
            athleteSummaries.size(),
            totalSessions,
            completedSessions,
            activeTournaments,
            pendingRegs,
            athleteSummaries,
            recentSessions,
            tournamentDtos
        );
    }

    public CoachBrief updateProfile(String email, CoachProfileUpdateRequest req) {
        User user = requireUser(email);
        Coach coach = coaches.findByUserId(user.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Coach profile required."));
        coach.setExperienceYears(req.experienceYears());
        coach.setSpecialization(trimToNull(req.specialization()));
        coach.setBio(trimToNull(req.bio()));
        coaches.save(coach);
        auditLogs.record(user.getId(), "UPDATE_COACH_PROFILE", "COACH", coach.getId(), AuditOutcome.SUCCESS);
        String sportName = sports.findById(coach.getSportId()).map(Sport::getName).orElse("Unknown");
        return new CoachBrief(coach.getId(), coach.getSportId(), sportName,
            coach.getExperienceYears(), coach.getSpecialization(), coach.getBio());
    }

    @Transactional(readOnly = true)
    public List<CoachAthleteSummaryDto> listAthletes(String email) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);
        if (coach == null && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Coach profile not found.");
        }
        return loadAccessibleAthletes(coach, isAdmin, loadSportNames());
    }

    @Transactional(readOnly = true)
    public CoachAthleteDetailResponse athleteDetail(String email, Long athleteId) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        Athlete athlete = requireAccessibleAthlete(coach, isAdmin, athleteId);
        Map<Long, String> sportNames = loadSportNames();
        CoachAthleteSummaryDto summary = buildSummary(athlete, null, sportNames);

        List<TrainingSession> sessions = training.findByAthleteIdOrderBySessionDateDesc(athlete.getId());
        List<PerformanceRecord> perf = records.findByAthleteIdOrderByRecordedAtDesc(athlete.getId());
        PerformanceAnalyticsResponse analyticsData = analytics.compute(sessions, perf);

        String athleteName = summary.fullName();
        String sportName = summary.sportName();
        List<Registration> regs = registrations.findByAthleteIdOrderByRegisteredAtDesc(athlete.getId());
        List<RegistrationResponse> regDtos = tournamentService.toRegistrationResponses(regs);
        List<ResultResponse> resDtos = regDtos.stream().map(RegistrationResponse::result).filter(r -> r != null).toList();

        List<PerformanceResponse> perfDtos = perf.stream().map(r -> new PerformanceResponse(
            r.getId(), r.getAthleteId(), athleteName, r.getSportId(), sportName,
            r.getMetricName(), r.getMetricValue().stripTrailingZeros(), r.getUnit(),
            r.getRecordedAt(), r.getNotes(), r.getCreatedAt()
        )).toList();

        return new CoachAthleteDetailResponse(
            summary, analyticsData, toTrainingResponses(sessions), perfDtos, regDtos, resDtos);
    }

    public TrainingResponse assignTraining(String email, Long athleteId, TrainingRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);
        Athlete athlete = requireAccessibleAthlete(coach, isAdmin, athleteId);

        TrainingSession t = new TrainingSession();
        t.setAthleteId(athlete.getId());
        t.setCoachId(coach == null ? null : coach.getId());
        t.setTitle(req.title().strip());
        t.setDescription(trimToNull(req.description()));
        t.setSessionDate(req.sessionDate());
        t.setDurationMinutes(req.durationMinutes());
        t.setIntensity(req.intensity());
        t.setStatus(TrainingStatus.SCHEDULED);
        TrainingSession saved = training.save(t);

        auditLogs.record(user.getId(), "ASSIGN_TRAINING", "TRAINING_SESSION", saved.getId(), AuditOutcome.SUCCESS);
        return toTrainingResponses(List.of(saved)).get(0);
    }

    public TrainingResponse updateTraining(String email, Long sessionId, TrainingRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);
        TrainingSession t = training.findById(sessionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Training session not found."));
        requireAccessibleAthlete(coach, isAdmin, t.getAthleteId());

        if (t.getStatus() != TrainingStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only scheduled sessions can be edited.");
        }

        t.setTitle(req.title().strip());
        t.setDescription(trimToNull(req.description()));
        t.setSessionDate(req.sessionDate());
        t.setDurationMinutes(req.durationMinutes());
        t.setIntensity(req.intensity());
        TrainingSession saved = training.save(t);
        auditLogs.record(user.getId(), "COACH_UPDATE_TRAINING", "TRAINING_SESSION", saved.getId(), AuditOutcome.SUCCESS);
        return toTrainingResponses(List.of(saved)).get(0);
    }

    public TrainingResponse updateTrainingStatus(String email, Long sessionId, TrainingStatus status) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);
        TrainingSession t = training.findById(sessionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Training session not found."));
        requireAccessibleAthlete(coach, isAdmin, t.getAthleteId());

        if (t.getStatus() != TrainingStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only scheduled sessions can be updated.");
        }
        t.setStatus(status);
        TrainingSession saved = training.save(t);
        auditLogs.record(user.getId(), "COACH_" + status.name() + "_TRAINING",
            "TRAINING_SESSION", saved.getId(), AuditOutcome.SUCCESS);
        return toTrainingResponses(List.of(saved)).get(0);
    }

    public PerformanceResponse recordPerformance(String email, Long athleteId, PerformanceRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);
        Athlete athlete = requireAccessibleAthlete(coach, isAdmin, athleteId);

        PerformanceRecord r = new PerformanceRecord();
        r.setAthleteId(athlete.getId());
        r.setSportId(athlete.getSportId());
        r.setMetricName(req.metricName().strip());
        r.setMetricValue(req.metricValue());
        r.setUnit(req.unit().strip());
        r.setRecordedAt(req.recordedAt());
        r.setNotes(trimToNull(req.notes()));
        PerformanceRecord saved = records.save(r);

        String athleteName = users.findById(athlete.getUserId()).map(User::getFullName).orElse("Unknown");
        String sportName = sports.findById(athlete.getSportId()).map(Sport::getName).orElse("Unknown");
        auditLogs.record(user.getId(), "COACH_LOG_PERFORMANCE", "PERFORMANCE_RECORD", saved.getId(), AuditOutcome.SUCCESS);

        return new PerformanceResponse(
            saved.getId(), saved.getAthleteId(), athleteName, saved.getSportId(), sportName,
            saved.getMetricName(), saved.getMetricValue().stripTrailingZeros(), saved.getUnit(),
            saved.getRecordedAt(), saved.getNotes(), saved.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public List<TournamentResponse> listTournaments(String email) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);
        List<Tournament> list = (isAdmin || coach == null)
            ? tournaments.findAllByOrderByStartDateDesc()
            : tournaments.findBySportIdOrderByStartDateDesc(coach.getSportId());
        return tournamentService.toResponses(list, null);
    }

    public TournamentResponse createTournament(String email, TournamentRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        if (!sports.existsById(req.sportId())) {
            throw new IllegalArgumentException("Invalid sport selected.");
        }
        if (!isAdmin && (coach == null || !coach.getSportId().equals(req.sportId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Coaches can only create tournaments for their assigned sport.");
        }

        Tournament t = new Tournament();
        TournamentService.applyCreate(t, req, user.getId());
        Tournament saved = tournaments.save(t);
        auditLogs.record(user.getId(), "CREATE_TOURNAMENT", "TOURNAMENT", saved.getId(), AuditOutcome.SUCCESS);
        return tournamentService.toResponses(List.of(saved), null).get(0);
    }

    public TournamentResponse updateTournament(String email, Long tournamentId, TournamentUpdateRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        Tournament t = tournaments.findById(tournamentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));

        if (!isAdmin && (coach == null || !coach.getSportId().equals(t.getSportId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You can only manage tournaments in your assigned sport.");
        }

        TournamentService.applyUpdate(t, req);
        Tournament saved = tournaments.save(t);
        auditLogs.record(user.getId(), "UPDATE_TOURNAMENT", "TOURNAMENT", saved.getId(), AuditOutcome.SUCCESS);
        return tournamentService.toResponses(List.of(saved), null).get(0);
    }

    @Transactional(readOnly = true)
    public List<RegistrationResponse> listRegistrations(String email, Long tournamentId) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        Tournament t = tournaments.findById(tournamentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));
        if (!isAdmin && (coach == null || !coach.getSportId().equals(t.getSportId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You can only view registrations for tournaments in your sport.");
        }

        return tournamentService.toRegistrationResponses(
            registrations.findByTournamentIdOrderByRegisteredAtAsc(tournamentId));
    }

    public RegistrationResponse reviewRegistration(String email, Long registrationId, RegistrationReviewRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        if (req.status() != RegistrationStatus.APPROVED && req.status() != RegistrationStatus.REJECTED) {
            throw new IllegalArgumentException("Status must be APPROVED or REJECTED.");
        }

        Registration reg = registrations.findById(registrationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found."));

        Tournament t = tournaments.lockById(reg.getTournamentId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));

        if (!isAdmin && (coach == null || !coach.getSportId().equals(t.getSportId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You can only review registrations for tournaments in your sport.");
        }

        if (reg.getStatus() == RegistrationStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot review a cancelled registration.");
        }

        if (req.status() == RegistrationStatus.APPROVED && reg.getStatus() != RegistrationStatus.APPROVED) {
            long approvedCount = registrations.countByTournamentIdAndStatusIn(
                t.getId(), List.of(RegistrationStatus.APPROVED));
            if (approvedCount >= t.getMaxParticipants()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Tournament participant limit reached.");
            }
        }

        reg.setStatus(req.status());
        Registration saved = registrations.save(reg);
        auditLogs.record(user.getId(), "REVIEW_REGISTRATION_" + req.status().name(),
            "REGISTRATION", saved.getId(), AuditOutcome.SUCCESS);
        return tournamentService.toRegistrationResponses(List.of(saved)).get(0);
    }

    public ResultResponse recordResult(String email, Long registrationId, ResultRequest req) {
        User user = requireUser(email);
        boolean isAdmin = hasRole(user, RoleName.ROLE_ADMIN);
        Coach coach = coaches.findByUserId(user.getId()).orElse(null);

        Registration reg = registrations.findById(registrationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found."));

        Tournament t = tournaments.findById(reg.getTournamentId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));

        if (!isAdmin && (coach == null || !coach.getSportId().equals(t.getSportId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "You can only record results for tournaments in your sport.");
        }

        if (reg.getStatus() != RegistrationStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Results can only be recorded for approved registrations.");
        }

        Result result = results.findByRegistrationId(registrationId).orElseGet(() -> {
            Result r = new Result();
            r.setRegistrationId(registrationId);
            return r;
        });
        result.setScore(req.score());
        result.setRankingPosition(req.rankingPosition());
        result.setRemarks(trimToNull(req.remarks()));
        Result saved = results.save(result);

        Athlete a = athletes.findById(reg.getAthleteId()).orElse(null);
        String athleteName = a == null ? "Unknown" : users.findById(a.getUserId()).map(User::getFullName).orElse("Unknown");

        auditLogs.record(user.getId(), "RECORD_RESULT", "RESULT", saved.getId(), AuditOutcome.SUCCESS);
        return new ResultResponse(
            saved.getId(), saved.getRegistrationId(), t.getId(), t.getName(),
            reg.getAthleteId(), athleteName, saved.getScore(), saved.getRankingPosition(),
            saved.getRemarks(), saved.getRecordedAt()
        );
    }

    private List<CoachAthleteSummaryDto> loadAccessibleAthletes(
            Coach coach, boolean isAdmin, Map<Long, String> sportNames) {
        Map<Long, LocalDateTime> assignedAtMap = new HashMap<>();
        List<Athlete> list;
        if (isAdmin && coach == null) {
            list = athletes.findAll();
        } else if (coach != null) {
            List<CoachAthlete> links = coachAthletes.findByCoachId(coach.getId());
            if (isAdmin && links.isEmpty()) {
                list = athletes.findAll();
            } else {
                for (CoachAthlete ca : links) {
                    assignedAtMap.put(ca.getAthleteId(), ca.getAssignedAt());
                }
                list = links.isEmpty()
                    ? List.of()
                    : athletes.findByIdIn(assignedAtMap.keySet());
            }
        } else {
            list = List.of();
        }

        return list.stream()
            .map(a -> buildSummary(a, assignedAtMap.get(a.getId()), sportNames))
            .sorted(Comparator.comparing(CoachAthleteSummaryDto::fullName, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    private CoachAthleteSummaryDto buildSummary(
            Athlete a, LocalDateTime assignedAt, Map<Long, String> sportNames) {
        User u = users.findById(a.getUserId()).orElse(null);
        List<TrainingSession> sessions = training.findByAthleteIdOrderBySessionDateDesc(a.getId());
        int completed = 0;
        int minutes = 0;
        for (TrainingSession s : sessions) {
            if (s.getStatus() == TrainingStatus.COMPLETED) {
                completed++;
                minutes += s.getDurationMinutes();
            }
        }
        int perfCount = records.findByAthleteIdOrderByRecordedAtDesc(a.getId()).size();
        int tourCount = registrations.findByAthleteId(a.getId()).size();

        return new CoachAthleteSummaryDto(
            a.getId(),
            a.getUserId(),
            u == null ? "Unknown" : u.getFullName(),
            u == null ? "" : u.getEmail(),
            a.getSportId(),
            sportNames.getOrDefault(a.getSportId(), "Unknown"),
            a.getExperienceLevel(),
            sessions.size(),
            completed,
            minutes,
            perfCount,
            tourCount,
            assignedAt
        );
    }

    private List<TrainingResponse> toTrainingResponses(List<TrainingSession> sessions) {
        if (sessions.isEmpty()) {
            return List.of();
        }
        Set<Long> athleteIds = sessions.stream().map(TrainingSession::getAthleteId).collect(Collectors.toSet());
        Map<Long, Athlete> athleteMap = athletes.findByIdIn(athleteIds).stream()
            .collect(Collectors.toMap(Athlete::getId, a -> a));

        Set<Long> coachIds = sessions.stream()
            .map(TrainingSession::getCoachId).filter(id -> id != null).collect(Collectors.toSet());
        Map<Long, Coach> coachMap = coachIds.isEmpty() ? Map.of()
            : coaches.findAllById(coachIds).stream().collect(Collectors.toMap(Coach::getId, c -> c));

        Set<Long> userIds = athleteMap.values().stream().map(Athlete::getUserId).collect(Collectors.toSet());
        coachMap.values().forEach(c -> userIds.add(c.getUserId()));
        Map<Long, String> userNames = users.findAllById(userIds).stream()
            .collect(Collectors.toMap(User::getId, User::getFullName));

        return sessions.stream().map(s -> {
            Athlete a = athleteMap.get(s.getAthleteId());
            Coach c = s.getCoachId() == null ? null : coachMap.get(s.getCoachId());
            return new TrainingResponse(
                s.getId(),
                s.getAthleteId(),
                a == null ? "Unknown" : userNames.getOrDefault(a.getUserId(), "Unknown"),
                s.getCoachId(),
                c == null ? null : userNames.getOrDefault(c.getUserId(), "Coach"),
                s.getTitle(),
                s.getDescription(),
                s.getSessionDate(),
                s.getDurationMinutes(),
                s.getIntensity(),
                s.getStatus(),
                s.getCreatedAt()
            );
        }).toList();
    }

    private Athlete requireAccessibleAthlete(Coach coach, boolean isAdmin, Long athleteId) {
        Athlete athlete = athletes.findById(athleteId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Athlete not found."));
        if (isAdmin) {
            return athlete;
        }
        if (coach == null || !coachAthletes.existsByCoachIdAndAthleteId(coach.getId(), athleteId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "This athlete is not assigned to you.");
        }
        return athlete;
    }

    private Map<Long, String> loadSportNames() {
        return sports.findAll().stream().collect(Collectors.toMap(Sport::getId, Sport::getName));
    }

    private User requireUser(String email) {
        return users.findByEmailIgnoreCase(email.strip())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required."));
    }

    private boolean hasRole(User user, RoleName roleName) {
        return user.getRoles().stream().anyMatch(r -> r.getName() == roleName);
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String t = value.strip();
        return t.isEmpty() ? null : t;
    }
}
