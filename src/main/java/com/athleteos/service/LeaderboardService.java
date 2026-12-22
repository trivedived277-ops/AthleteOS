package com.athleteos.service;

import com.athleteos.dto.LeaderboardDtos.ConsistencyEntry;
import com.athleteos.dto.LeaderboardDtos.LeaderboardResponse;
import com.athleteos.dto.LeaderboardDtos.StandingEntry;
import com.athleteos.dto.LeaderboardDtos.TopPerformerEntry;
import com.athleteos.entity.Athlete;
import com.athleteos.entity.PerformanceRecord;
import com.athleteos.entity.Registration;
import com.athleteos.entity.Result;
import com.athleteos.entity.Sport;
import com.athleteos.entity.Tournament;
import com.athleteos.entity.TrainingSession;
import com.athleteos.entity.User;
import com.athleteos.enums.TrainingStatus;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.PerformanceRecordRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.ResultRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.TrainingSessionRepository;
import com.athleteos.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class LeaderboardService {

    private final SportRepository sports;
    private final UserRepository users;
    private final AthleteRepository athletes;
    private final TournamentRepository tournaments;
    private final RegistrationRepository registrations;
    private final ResultRepository results;
    private final PerformanceRecordRepository performance;
    private final TrainingSessionRepository training;

    public LeaderboardService(
            SportRepository sports,
            UserRepository users,
            AthleteRepository athletes,
            TournamentRepository tournaments,
            RegistrationRepository registrations,
            ResultRepository results,
            PerformanceRecordRepository performance,
            TrainingSessionRepository training) {
        this.sports = sports;
        this.users = users;
        this.athletes = athletes;
        this.tournaments = tournaments;
        this.registrations = registrations;
        this.results = results;
        this.performance = performance;
        this.training = training;
    }

    public LeaderboardResponse build(Long sportId, Long tournamentId, String metricName) {
        Map<Long, String> sportNames = sports.findAll().stream()
            .collect(Collectors.toMap(Sport::getId, Sport::getName));
        Map<Long, Athlete> athleteMap = athletes.findAll().stream()
            .collect(Collectors.toMap(Athlete::getId, a -> a));
        Set<Long> userIds = athleteMap.values().stream().map(Athlete::getUserId).collect(Collectors.toSet());
        Map<Long, String> userNames = userIds.isEmpty()
            ? Map.of()
            : users.findAllById(userIds).stream().collect(Collectors.toMap(User::getId, User::getFullName));

        // 1. Tournament standings from results
        Map<Long, Tournament> tournamentMap = tournaments.findAll().stream()
            .collect(Collectors.toMap(Tournament::getId, t -> t));
        Map<Long, Registration> regMap = registrations.findAll().stream()
            .collect(Collectors.toMap(Registration::getId, r -> r));

        List<StandingEntry> rawStandings = new ArrayList<>();
        for (Result res : results.findAll()) {
            Registration reg = regMap.get(res.getRegistrationId());
            if (reg == null) continue;
            Tournament t = tournamentMap.get(reg.getTournamentId());
            if (t == null) continue;
            if (sportId != null && !sportId.equals(t.getSportId())) continue;
            if (tournamentId != null && !tournamentId.equals(t.getId())) continue;
            Athlete a = athleteMap.get(reg.getAthleteId());
            String aName = a == null ? "Unknown" : userNames.getOrDefault(a.getUserId(), "Unknown");
            rawStandings.add(new StandingEntry(
                0,
                t.getId(),
                t.getName(),
                sportNames.getOrDefault(t.getSportId(), "Unknown"),
                reg.getAthleteId(),
                aName,
                res.getScore(),
                res.getRankingPosition(),
                res.getRemarks(),
                res.getRecordedAt()
            ));
        }

        rawStandings.sort(Comparator
            .comparing((StandingEntry s) -> s.rankingPosition() == null ? Integer.MAX_VALUE : s.rankingPosition())
            .thenComparing(s -> s.score() == null ? BigDecimal.valueOf(-999999999) : s.score(),
                Comparator.reverseOrder())
            .thenComparing(StandingEntry::athleteName, String.CASE_INSENSITIVE_ORDER));

        List<StandingEntry> standings = new ArrayList<>(rawStandings.size());
        for (int i = 0; i < rawStandings.size(); i++) {
            StandingEntry s = rawStandings.get(i);
            standings.add(new StandingEntry(
                i + 1, s.tournamentId(), s.tournamentName(), s.sportName(),
                s.athleteId(), s.athleteName(), s.score(), s.rankingPosition(), s.remarks(), s.recordedAt()
            ));
        }

        // 2. Top performers by metric
        List<PerformanceRecord> allRecords = sportId == null
            ? performance.findAllByOrderByRecordedAtDesc()
            : performance.findBySportIdOrderByRecordedAtDesc(sportId);

        Set<String> availableMetrics = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (PerformanceRecord r : allRecords) {
            availableMetrics.add(r.getMetricName().strip());
        }

        String selectedMetric = (metricName != null && !metricName.isBlank())
            ? metricName.strip()
            : availableMetrics.stream().findFirst().orElse(null);

        Map<Long, PerformanceRecord> bestByAthlete = new LinkedHashMap<>();
        if (selectedMetric != null) {
            for (PerformanceRecord r : allRecords) {
                if (!r.getMetricName().strip().equalsIgnoreCase(selectedMetric)) {
                    continue;
                }
                PerformanceRecord existing = bestByAthlete.get(r.getAthleteId());
                if (existing == null || r.getMetricValue().compareTo(existing.getMetricValue()) > 0) {
                    bestByAthlete.put(r.getAthleteId(), r);
                }
            }
        }

        List<PerformanceRecord> sortedBest = new ArrayList<>(bestByAthlete.values());
        sortedBest.sort(Comparator.comparing(PerformanceRecord::getMetricValue).reversed());

        List<TopPerformerEntry> topPerformers = new ArrayList<>(sortedBest.size());
        for (int i = 0; i < sortedBest.size(); i++) {
            PerformanceRecord r = sortedBest.get(i);
            Athlete a = athleteMap.get(r.getAthleteId());
            String aName = a == null ? "Unknown" : userNames.getOrDefault(a.getUserId(), "Unknown");
            topPerformers.add(new TopPerformerEntry(
                i + 1,
                r.getAthleteId(),
                aName,
                r.getSportId(),
                sportNames.getOrDefault(r.getSportId(), "Unknown"),
                r.getMetricName(),
                r.getMetricValue().stripTrailingZeros(),
                r.getUnit(),
                r.getRecordedAt()
            ));
        }

        // 3. Training consistency leaderboard
        Map<Long, int[]> sessionStats = new HashMap<>(); // [total, completed, completedMinutes]
        for (TrainingSession s : training.findAll()) {
            Athlete a = athleteMap.get(s.getAthleteId());
            if (a == null) continue;
            if (sportId != null && !sportId.equals(a.getSportId())) continue;
            int[] st = sessionStats.computeIfAbsent(a.getId(), ignored -> new int[]{0, 0, 0});
            st[0]++;
            if (s.getStatus() == TrainingStatus.COMPLETED) {
                st[1]++;
                st[2] += s.getDurationMinutes();
            }
        }

        List<ConsistencyEntry> rawConsistency = new ArrayList<>();
        for (Map.Entry<Long, int[]> e : sessionStats.entrySet()) {
            Athlete a = athleteMap.get(e.getKey());
            int[] st = e.getValue();
            double rate = st[0] == 0 ? 0.0 : Math.round((st[1] * 1000.0) / st[0]) / 10.0;
            rawConsistency.add(new ConsistencyEntry(
                0,
                a.getId(),
                userNames.getOrDefault(a.getUserId(), "Unknown"),
                a.getSportId(),
                sportNames.getOrDefault(a.getSportId(), "Unknown"),
                st[1],
                st[2],
                st[0],
                rate
            ));
        }

        rawConsistency.sort(Comparator
            .comparingInt(ConsistencyEntry::completedMinutes).reversed()
            .thenComparingInt(ConsistencyEntry::completedSessions).reversed()
            .thenComparing(ConsistencyEntry::athleteName, String.CASE_INSENSITIVE_ORDER));

        List<ConsistencyEntry> consistency = new ArrayList<>(rawConsistency.size());
        for (int i = 0; i < rawConsistency.size(); i++) {
            ConsistencyEntry c = rawConsistency.get(i);
            consistency.add(new ConsistencyEntry(
                i + 1, c.athleteId(), c.athleteName(), c.sportId(), c.sportName(),
                c.completedSessions(), c.completedMinutes(), c.totalSessions(), c.completionRate()
            ));
        }

        return new LeaderboardResponse(
            new ArrayList<>(availableMetrics),
            standings,
            topPerformers,
            consistency
        );
    }
}
