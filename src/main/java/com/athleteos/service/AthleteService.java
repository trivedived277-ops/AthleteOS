package com.athleteos.service;

import com.athleteos.dto.AuthDtos.AthleteBrief;
import com.athleteos.dto.DashboardDtos.AssignedCoachDto;
import com.athleteos.dto.DashboardDtos.AthleteDashboardResponse;
import com.athleteos.dto.DashboardDtos.AthleteProfileUpdateRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceAnalyticsResponse;
import com.athleteos.dto.PerformanceDtos.PerformanceRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceResponse;
import com.athleteos.dto.TournamentDtos.RegistrationResponse;
import com.athleteos.dto.TournamentDtos.ResultResponse;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.dto.TrainingDtos.TrainingRequest;
import com.athleteos.dto.TrainingDtos.TrainingResponse;
import com.athleteos.entity.Athlete;
import com.athleteos.entity.Coach;
import com.athleteos.entity.CoachAthlete;
import com.athleteos.entity.PerformanceRecord;
import com.athleteos.entity.Registration;
import com.athleteos.entity.Sport;
import com.athleteos.entity.Tournament;
import com.athleteos.entity.TrainingSession;
import com.athleteos.entity.User;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.enums.RegistrationStatus;
import com.athleteos.enums.TournamentStatus;
import com.athleteos.enums.TrainingStatus;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.CoachAthleteRepository;
import com.athleteos.repository.CoachRepository;
import com.athleteos.repository.PerformanceRecordRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.TrainingSessionRepository;
import com.athleteos.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class AthleteService {

    private final UserRepository users;
    private final AthleteRepository athletes;
    private final CoachRepository coaches;
    private final CoachAthleteRepository coachAthletes;
    private final SportRepository sports;
    private final TrainingSessionRepository training;
    private final PerformanceRecordRepository records;
    private final TournamentRepository tournaments;
    private final RegistrationRepository registrations;
    private final AnalyticsService analytics;
    private final TournamentService tournamentService;
    private final AuditLogService auditLogs;

    public AthleteService(
            UserRepository users,
            AthleteRepository athletes,
            CoachRepository coaches,
            CoachAthleteRepository coachAthletes,
            SportRepository sports,
            TrainingSessionRepository training,
            PerformanceRecordRepository records,
            TournamentRepository tournaments,
            RegistrationRepository registrations,
            AnalyticsService analytics,
            TournamentService tournamentService,
            AuditLogService auditLogs) {
        this.users = users;
        this.athletes = athletes;
        this.coaches = coaches;
        this.coachAthletes = coachAthletes;
        this.sports = sports;
        this.training = training;
        this.records = records;
        this.tournaments = tournaments;
        this.registrations = registrations;
        this.analytics = analytics;
        this.tournamentService = tournamentService;
        this.auditLogs = auditLogs;
    }

    @Transactional(readOnly = true)
    public AthleteDashboardResponse dashboard(String email) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        String sportName = sports.findById(a.getSportId()).map(Sport::getName).orElse("Unknown");

        AthleteBrief brief = new AthleteBrief(a.getId(), a.getSportId(), sportName, a.getExperienceLevel(), a.getBio());

        List<CoachAthlete> links = coachAthletes.findByAthleteId(a.getId());
        List<AssignedCoachDto> assignedCoaches = loadAssignedCoaches(links);

        List<TrainingSession> sessionEntities = training.findByAthleteIdOrderBySessionDateDesc(a.getId());
        List<PerformanceRecord> recordEntities = records.findByAthleteIdOrderByRecordedAtDesc(a.getId());
        PerformanceAnalyticsResponse analyticsData = analytics.compute(sessionEntities, recordEntities);

        List<TrainingResponse> sessionDtos = toTrainingResponses(sessionEntities, user.getFullName());
        List<PerformanceResponse> recordDtos = toPerformanceResponses(recordEntities, user.getFullName(), sportName);

        List<TournamentResponse> tournamentDtos = tournamentService.toResponses(
            tournaments.findBySportIdOrderByStartDateDesc(a.getSportId()), a.getId());

        List<Registration> myRegs = registrations.findByAthleteIdOrderByRegisteredAtDesc(a.getId());
        List<RegistrationResponse> regDtos = tournamentService.toRegistrationResponses(myRegs);
        List<ResultResponse> myResults = regDtos.stream()
            .map(RegistrationResponse::result)
            .filter(r -> r != null)
            .toList();

        return new AthleteDashboardResponse(
            brief,
            assignedCoaches,
            analyticsData,
            sessionDtos,
            recordDtos,
            tournamentDtos,
            regDtos,
            myResults
        );
    }

    public AthleteBrief updateProfile(String email, AthleteProfileUpdateRequest req) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        a.setExperienceLevel(req.experienceLevel());
        a.setBio(trimToNull(req.bio()));
        athletes.save(a);
        auditLogs.record(user.getId(), "UPDATE_ATHLETE_PROFILE", "ATHLETE", a.getId(), AuditOutcome.SUCCESS);
        String sportName = sports.findById(a.getSportId()).map(Sport::getName).orElse("Unknown");
        return new AthleteBrief(a.getId(), a.getSportId(), sportName, a.getExperienceLevel(), a.getBio());
    }

    @Transactional(readOnly = true)
    public List<TrainingResponse> listTraining(String email) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        return toTrainingResponses(training.findByAthleteIdOrderBySessionDateDesc(a.getId()), user.getFullName());
    }

    public TrainingResponse addTraining(String email, TrainingRequest req) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());

        TrainingSession t = new TrainingSession();
        t.setAthleteId(a.getId());
        t.setTitle(req.title().strip());
        t.setDescription(trimToNull(req.description()));
        t.setSessionDate(req.sessionDate());
        t.setDurationMinutes(req.durationMinutes());
        t.setIntensity(req.intensity());
        t.setStatus(TrainingStatus.SCHEDULED);
        TrainingSession saved = training.save(t);

        auditLogs.record(user.getId(), "CREATE_TRAINING", "TRAINING_SESSION", saved.getId(), AuditOutcome.SUCCESS);
        return toTrainingResponses(List.of(saved), user.getFullName()).get(0);
    }

    public TrainingResponse updateTraining(String email, Long sessionId, TrainingRequest req) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        TrainingSession t = training.findById(sessionId)
            .filter(v -> a.getId().equals(v.getAthleteId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Training session not found."));

        if (t.getStatus() != TrainingStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only scheduled sessions can be edited.");
        }

        t.setTitle(req.title().strip());
        t.setDescription(trimToNull(req.description()));
        t.setSessionDate(req.sessionDate());
        t.setDurationMinutes(req.durationMinutes());
        t.setIntensity(req.intensity());
        TrainingSession saved = training.save(t);

        auditLogs.record(user.getId(), "UPDATE_TRAINING", "TRAINING_SESSION", saved.getId(), AuditOutcome.SUCCESS);
        return toTrainingResponses(List.of(saved), user.getFullName()).get(0);
    }

    public TrainingResponse complete(String email, Long sessionId) {
        return transitionStatus(email, sessionId, TrainingStatus.COMPLETED, "COMPLETE_TRAINING");
    }

    public TrainingResponse cancelTraining(String email, Long sessionId) {
        return transitionStatus(email, sessionId, TrainingStatus.CANCELLED, "CANCEL_TRAINING");
    }

    public void deleteTraining(String email, Long sessionId) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        TrainingSession t = training.findById(sessionId)
            .filter(v -> a.getId().equals(v.getAthleteId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Training session not found."));
        training.delete(t);
        auditLogs.record(user.getId(), "DELETE_TRAINING", "TRAINING_SESSION", sessionId, AuditOutcome.SUCCESS);
    }

    @Transactional(readOnly = true)
    public List<PerformanceResponse> listPerformance(String email, String metricName) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        String sportName = sports.findById(a.getSportId()).map(Sport::getName).orElse("Unknown");
        List<PerformanceRecord> list = (metricName != null && !metricName.isBlank())
            ? records.findByAthleteIdAndMetricNameIgnoreCaseOrderByRecordedAtDesc(a.getId(), metricName.strip())
            : records.findByAthleteIdOrderByRecordedAtDesc(a.getId());
        return toPerformanceResponses(list, user.getFullName(), sportName);
    }

    public PerformanceResponse addMetric(String email, PerformanceRequest req) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        String sportName = sports.findById(a.getSportId()).map(Sport::getName).orElse("Unknown");

        PerformanceRecord r = new PerformanceRecord();
        r.setAthleteId(a.getId());
        r.setSportId(a.getSportId());
        r.setMetricName(req.metricName().strip());
        r.setMetricValue(req.metricValue());
        r.setUnit(req.unit().strip());
        r.setRecordedAt(req.recordedAt());
        r.setNotes(trimToNull(req.notes()));
        PerformanceRecord saved = records.save(r);

        auditLogs.record(user.getId(), "LOG_PERFORMANCE", "PERFORMANCE_RECORD", saved.getId(), AuditOutcome.SUCCESS);
        return toPerformanceResponses(List.of(saved), user.getFullName(), sportName).get(0);
    }

    public void deleteMetric(String email, Long recordId) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        PerformanceRecord r = records.findById(recordId)
            .filter(v -> a.getId().equals(v.getAthleteId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Performance record not found."));
        records.delete(r);
        auditLogs.record(user.getId(), "DELETE_PERFORMANCE", "PERFORMANCE_RECORD", recordId, AuditOutcome.SUCCESS);
    }

    @Transactional(readOnly = true)
    public PerformanceAnalyticsResponse getAnalytics(String email) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        return analytics.compute(
            training.findByAthleteIdOrderBySessionDateDesc(a.getId()),
            records.findByAthleteIdOrderByRecordedAtDesc(a.getId()));
    }

    public RegistrationResponse join(String email, Long tournamentId) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());

        Tournament t = tournaments.lockById(tournamentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));

        if (!a.getSportId().equals(t.getSportId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This tournament is for a different sport.");
        }
        if (t.getStatus() != TournamentStatus.UPCOMING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration is only open for upcoming tournaments.");
        }
        if (t.getRegistrationDeadline().isBefore(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The registration deadline has passed.");
        }
        if (registrations.existsByTournamentIdAndAthleteId(tournamentId, a.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already registered for this tournament.");
        }
        long taken = registrations.countByTournamentIdAndStatusIn(
            tournamentId, List.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED));
        if (taken >= t.getMaxParticipants()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This tournament has reached maximum capacity.");
        }

        Registration r = new Registration();
        r.setAthleteId(a.getId());
        r.setTournamentId(tournamentId);
        r.setStatus(RegistrationStatus.PENDING);
        Registration saved = registrations.save(r);

        auditLogs.record(user.getId(), "REGISTER_TOURNAMENT", "REGISTRATION", saved.getId(), AuditOutcome.SUCCESS);
        return tournamentService.toRegistrationResponses(List.of(saved)).get(0);
    }

    public RegistrationResponse cancelRegistration(String email, Long registrationId) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());

        Registration reg = registrations.findById(registrationId)
            .filter(r -> a.getId().equals(r.getAthleteId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found."));

        if (reg.getStatus() != RegistrationStatus.PENDING && reg.getStatus() != RegistrationStatus.APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This registration cannot be cancelled.");
        }

        Tournament t = tournaments.findById(reg.getTournamentId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));
        if (t.getStatus() == TournamentStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot cancel registration for a completed tournament.");
        }

        reg.setStatus(RegistrationStatus.CANCELLED);
        Registration saved = registrations.save(reg);
        auditLogs.record(user.getId(), "CANCEL_REGISTRATION", "REGISTRATION", saved.getId(), AuditOutcome.SUCCESS);
        return tournamentService.toRegistrationResponses(List.of(saved)).get(0);
    }

    private TrainingResponse transitionStatus(String email, Long sessionId, TrainingStatus target, String action) {
        User user = requireUser(email);
        Athlete a = requireAthlete(user.getId());
        TrainingSession t = training.findById(sessionId)
            .filter(v -> a.getId().equals(v.getAthleteId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Training session not found."));

        if (t.getStatus() != TrainingStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only scheduled sessions can be updated.");
        }
        t.setStatus(target);
        TrainingSession saved = training.save(t);
        auditLogs.record(user.getId(), action, "TRAINING_SESSION", saved.getId(), AuditOutcome.SUCCESS);
        return toTrainingResponses(List.of(saved), user.getFullName()).get(0);
    }

    private List<AssignedCoachDto> loadAssignedCoaches(List<CoachAthlete> links) {
        if (links.isEmpty()) {
            return List.of();
        }
        List<Long> coachIds = links.stream().map(CoachAthlete::getCoachId).distinct().toList();
        List<Coach> coachEntities = coaches.findAllById(coachIds);
        Set<Long> userIds = coachEntities.stream().map(Coach::getUserId).collect(Collectors.toSet());
        Map<Long, User> userMap = users.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, u -> u));
        Map<Long, String> sportNames = sports.findAll().stream().collect(Collectors.toMap(Sport::getId, Sport::getName));

        return coachEntities.stream().map(c -> {
            User u = userMap.get(c.getUserId());
            return new AssignedCoachDto(
                c.getId(),
                u == null ? "Coach" : u.getFullName(),
                u == null ? "" : u.getEmail(),
                sportNames.getOrDefault(c.getSportId(), "Unknown"),
                c.getExperienceYears(),
                c.getSpecialization()
            );
        }).toList();
    }

    private List<TrainingResponse> toTrainingResponses(List<TrainingSession> sessions, String athleteName) {
        Set<Long> coachIds = sessions.stream()
            .map(TrainingSession::getCoachId)
            .filter(id -> id != null)
            .collect(Collectors.toSet());
        Map<Long, String> coachNames = Map.of();
        if (!coachIds.isEmpty()) {
            List<Coach> coachEntities = coaches.findAllById(coachIds);
            Set<Long> userIds = coachEntities.stream().map(Coach::getUserId).collect(Collectors.toSet());
            Map<Long, String> userNames = users.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getFullName));
            coachNames = coachEntities.stream().collect(Collectors.toMap(
                Coach::getId, c -> userNames.getOrDefault(c.getUserId(), "Coach")));
        }

        Map<Long, String> finalCoachNames = coachNames;
        return sessions.stream().map(s -> new TrainingResponse(
            s.getId(),
            s.getAthleteId(),
            athleteName,
            s.getCoachId(),
            s.getCoachId() == null ? null : finalCoachNames.getOrDefault(s.getCoachId(), "Coach"),
            s.getTitle(),
            s.getDescription(),
            s.getSessionDate(),
            s.getDurationMinutes(),
            s.getIntensity(),
            s.getStatus(),
            s.getCreatedAt()
        )).toList();
    }

    private List<PerformanceResponse> toPerformanceResponses(
            List<PerformanceRecord> list, String athleteName, String sportName) {
        return list.stream().map(r -> new PerformanceResponse(
            r.getId(),
            r.getAthleteId(),
            athleteName,
            r.getSportId(),
            sportName,
            r.getMetricName(),
            r.getMetricValue().stripTrailingZeros(),
            r.getUnit(),
            r.getRecordedAt(),
            r.getNotes(),
            r.getCreatedAt()
        )).toList();
    }

    private User requireUser(String email) {
        return users.findByEmailIgnoreCase(email.strip())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required."));
    }

    private Athlete requireAthlete(Long userId) {
        return athletes.findByUserId(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Athlete profile required."));
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String t = value.strip();
        return t.isEmpty() ? null : t;
    }
}
