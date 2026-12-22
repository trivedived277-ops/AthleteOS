package com.athleteos.service;

import com.athleteos.dto.TournamentDtos.RegistrationResponse;
import com.athleteos.dto.TournamentDtos.ResultResponse;
import com.athleteos.dto.TournamentDtos.TournamentDetailResponse;
import com.athleteos.dto.TournamentDtos.TournamentRequest;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.dto.TournamentDtos.TournamentUpdateRequest;
import com.athleteos.entity.Athlete;
import com.athleteos.entity.Registration;
import com.athleteos.entity.Result;
import com.athleteos.entity.Sport;
import com.athleteos.entity.Tournament;
import com.athleteos.entity.User;
import com.athleteos.enums.RegistrationStatus;
import com.athleteos.enums.TournamentStatus;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.ResultRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class TournamentService {

    private static final List<RegistrationStatus> ACTIVE_REGISTRATION_STATUSES =
        List.of(RegistrationStatus.PENDING, RegistrationStatus.APPROVED);

    private final TournamentRepository tournaments;
    private final RegistrationRepository registrations;
    private final ResultRepository results;
    private final SportRepository sports;
    private final AthleteRepository athletes;
    private final UserRepository users;

    public TournamentService(
            TournamentRepository tournaments,
            RegistrationRepository registrations,
            ResultRepository results,
            SportRepository sports,
            AthleteRepository athletes,
            UserRepository users) {
        this.tournaments = tournaments;
        this.registrations = registrations;
        this.results = results;
        this.sports = sports;
        this.athletes = athletes;
        this.users = users;
    }

    public List<TournamentResponse> listTournaments(Long sportId, TournamentStatus status, String viewerEmail) {
        List<Tournament> list;
        if (sportId != null && status != null) {
            list = tournaments.findBySportIdAndStatusOrderByStartDateAsc(sportId, status);
        } else if (sportId != null) {
            list = tournaments.findBySportIdOrderByStartDateDesc(sportId);
        } else if (status != null) {
            list = tournaments.findByStatusOrderByStartDateAsc(status);
        } else {
            list = tournaments.findAllByOrderByStartDateDesc();
        }

        Long viewerAthleteId = resolveAthleteId(viewerEmail);
        return toResponses(list, viewerAthleteId);
    }

    public TournamentDetailResponse getDetail(Long tournamentId, String viewerEmail) {
        Tournament t = tournaments.findById(tournamentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tournament not found."));

        Long viewerAthleteId = resolveAthleteId(viewerEmail);
        TournamentResponse summary = toResponses(List.of(t), viewerAthleteId).get(0);

        List<Registration> regs = registrations.findByTournamentIdOrderByRegisteredAtAsc(t.getId());
        Map<Long, Registration> regById = regs.stream().collect(Collectors.toMap(Registration::getId, r -> r));

        List<Long> athleteIds = regs.stream().map(Registration::getAthleteId).distinct().toList();
        Map<Long, Athlete> athleteMap = athleteIds.isEmpty()
            ? Map.of()
            : athletes.findByIdIn(athleteIds).stream().collect(Collectors.toMap(Athlete::getId, a -> a));

        Map<Long, String> userNames = loadUserNames(athleteMap.values().stream()
            .map(Athlete::getUserId).collect(Collectors.toSet()));

        List<ResultResponse> standings = regById.isEmpty()
            ? List.of()
            : results.findByRegistrationIdIn(regById.keySet()).stream()
                .map(res -> {
                    Registration reg = regById.get(res.getRegistrationId());
                    Athlete a = athleteMap.get(reg.getAthleteId());
                    String name = a == null ? "Unknown" : userNames.getOrDefault(a.getUserId(), "Unknown");
                    return new ResultResponse(
                        res.getId(),
                        res.getRegistrationId(),
                        t.getId(),
                        t.getName(),
                        reg.getAthleteId(),
                        name,
                        res.getScore(),
                        res.getRankingPosition(),
                        res.getRemarks(),
                        res.getRecordedAt()
                    );
                })
                .sorted(standingComparator())
                .toList();

        return new TournamentDetailResponse(summary, standings);
    }

    public List<TournamentResponse> toResponses(List<Tournament> list, Long viewerAthleteId) {
        if (list.isEmpty()) {
            return List.of();
        }

        Map<Long, String> sportNames = sports.findAll().stream()
            .collect(Collectors.toMap(Sport::getId, Sport::getName));

        Set<Long> creatorIds = list.stream()
            .map(Tournament::getCreatedBy)
            .filter(id -> id != null)
            .collect(Collectors.toSet());
        Map<Long, String> creatorNames = loadUserNames(creatorIds);

        List<Long> tournamentIds = list.stream().map(Tournament::getId).toList();
        List<Registration> allRegs = registrations.findByTournamentIdIn(tournamentIds);

        Map<Long, Long> activeCounts = new HashMap<>();
        Map<Long, Long> approvedCounts = new HashMap<>();
        Map<Long, Registration> myRegs = new HashMap<>();

        for (Registration r : allRegs) {
            if (ACTIVE_REGISTRATION_STATUSES.contains(r.getStatus())) {
                activeCounts.merge(r.getTournamentId(), 1L, Long::sum);
            }
            if (r.getStatus() == RegistrationStatus.APPROVED) {
                approvedCounts.merge(r.getTournamentId(), 1L, Long::sum);
            }
            if (viewerAthleteId != null && viewerAthleteId.equals(r.getAthleteId())) {
                myRegs.put(r.getTournamentId(), r);
            }
        }

        return list.stream().map(t -> {
            long registered = activeCounts.getOrDefault(t.getId(), 0L);
            long approved = approvedCounts.getOrDefault(t.getId(), 0L);
            long spots = Math.max(0L, t.getMaxParticipants() - registered);
            Registration myReg = myRegs.get(t.getId());
            return new TournamentResponse(
                t.getId(),
                t.getSportId(),
                sportNames.getOrDefault(t.getSportId(), "Unknown"),
                t.getCreatedBy(),
                t.getCreatedBy() == null ? "System" : creatorNames.getOrDefault(t.getCreatedBy(), "Unknown"),
                t.getName(),
                t.getDescription(),
                t.getVenue(),
                t.getStartDate(),
                t.getEndDate(),
                t.getRegistrationDeadline(),
                t.getMaxParticipants(),
                t.getStatus(),
                registered,
                approved,
                spots,
                myReg == null ? null : myReg.getId(),
                myReg == null ? null : myReg.getStatus(),
                t.getCreatedAt()
            );
        }).toList();
    }

    public List<RegistrationResponse> toRegistrationResponses(List<Registration> regs) {
        if (regs.isEmpty()) {
            return List.of();
        }

        Set<Long> tournamentIds = regs.stream().map(Registration::getTournamentId).collect(Collectors.toSet());
        Map<Long, Tournament> tournamentMap = tournaments.findAllById(tournamentIds).stream()
            .collect(Collectors.toMap(Tournament::getId, t -> t));

        Map<Long, String> sportNames = sports.findAll().stream()
            .collect(Collectors.toMap(Sport::getId, Sport::getName));

        Set<Long> athleteIds = regs.stream().map(Registration::getAthleteId).collect(Collectors.toSet());
        Map<Long, Athlete> athleteMap = athletes.findByIdIn(athleteIds).stream()
            .collect(Collectors.toMap(Athlete::getId, a -> a));

        Set<Long> userIds = athleteMap.values().stream().map(Athlete::getUserId).collect(Collectors.toSet());
        Map<Long, User> userMap = users.findAllById(userIds).stream()
            .collect(Collectors.toMap(User::getId, u -> u));

        List<Long> regIds = regs.stream().map(Registration::getId).toList();
        Map<Long, Result> resultMap = results.findByRegistrationIdIn(regIds).stream()
            .collect(Collectors.toMap(Result::getRegistrationId, r -> r));

        return regs.stream().map(r -> {
            Tournament t = tournamentMap.get(r.getTournamentId());
            Athlete a = athleteMap.get(r.getAthleteId());
            User u = a == null ? null : userMap.get(a.getUserId());
            String tName = t == null ? "Unknown" : t.getName();
            String sName = t == null ? "Unknown" : sportNames.getOrDefault(t.getSportId(), "Unknown");
            String aName = u == null ? "Unknown" : u.getFullName();
            String aEmail = u == null ? "" : u.getEmail();

            Result res = resultMap.get(r.getId());
            ResultResponse resDto = res == null ? null : new ResultResponse(
                res.getId(),
                res.getRegistrationId(),
                r.getTournamentId(),
                tName,
                r.getAthleteId(),
                aName,
                res.getScore(),
                res.getRankingPosition(),
                res.getRemarks(),
                res.getRecordedAt()
            );

            return new RegistrationResponse(
                r.getId(),
                r.getTournamentId(),
                tName,
                r.getAthleteId(),
                aName,
                aEmail,
                sName,
                r.getStatus(),
                r.getRegisteredAt(),
                resDto
            );
        }).toList();
    }

    public static void validateDates(LocalDate startDate, LocalDate endDate, LocalDateTime registrationDeadline) {
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("End date must be on or after the start date.");
        }
        if (registrationDeadline.toLocalDate().isAfter(startDate)) {
            throw new IllegalArgumentException("Registration deadline must be on or before the tournament start date.");
        }
    }

    public static Comparator<ResultResponse> standingComparator() {
        return Comparator
            .comparing((ResultResponse r) -> r.rankingPosition() == null ? Integer.MAX_VALUE : r.rankingPosition())
            .thenComparing(r -> r.score() == null ? java.math.BigDecimal.valueOf(-999999999) : r.score(),
                Comparator.reverseOrder())
            .thenComparing(ResultResponse::athleteName, String.CASE_INSENSITIVE_ORDER);
    }

    public static void applyCreate(Tournament target, TournamentRequest req, Long createdBy) {
        validateDates(req.startDate(), req.endDate(), req.registrationDeadline());
        target.setSportId(req.sportId());
        target.setCreatedBy(createdBy);
        target.setName(req.name().strip());
        target.setDescription(trimToNull(req.description()));
        target.setVenue(trimToNull(req.venue()));
        target.setStartDate(req.startDate());
        target.setEndDate(req.endDate());
        target.setRegistrationDeadline(req.registrationDeadline());
        target.setMaxParticipants(req.maxParticipants());
        target.setStatus(req.status() == null ? TournamentStatus.UPCOMING : req.status());
    }

    public static void applyUpdate(Tournament target, TournamentUpdateRequest req) {
        validateDates(req.startDate(), req.endDate(), req.registrationDeadline());
        target.setName(req.name().strip());
        target.setDescription(trimToNull(req.description()));
        target.setVenue(trimToNull(req.venue()));
        target.setStartDate(req.startDate());
        target.setEndDate(req.endDate());
        target.setRegistrationDeadline(req.registrationDeadline());
        target.setMaxParticipants(req.maxParticipants());
        target.setStatus(req.status());
    }

    private Long resolveAthleteId(String viewerEmail) {
        if (viewerEmail == null || viewerEmail.isBlank()) {
            return null;
        }
        return users.findByEmailIgnoreCase(viewerEmail)
            .flatMap(u -> athletes.findByUserId(u.getId()))
            .map(Athlete::getId)
            .orElse(null);
    }

    private Map<Long, String> loadUserNames(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return users.findAllById(userIds).stream()
            .collect(Collectors.toMap(User::getId, User::getFullName));
    }

    private static String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
