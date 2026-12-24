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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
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
            if (a == null || !t.getSportId().equals(a.getSportId())) continue;
            String aName = userNames.getOrDefault(a.getUserId(), "Unknown");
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

        // Scores from separate events (and units) are not comparable. Official
        // ranking_position is authoritative within each tournament.
        rawStandings.sort(Comparator.comparing(StandingEntry::tournamentName, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(StandingEntry::tournamentId)
            .thenComparing(s -> s.rankingPosition() == null ? Integer.MAX_VALUE : s.rankingPosition())
            .thenComparing(StandingEntry::athleteName, String.CASE_INSENSITIVE_ORDER));

        List<StandingEntry> standings = new ArrayList<>(rawStandings.size());
        Map<Long, Integer> eventRanks = new HashMap<>();
        for (StandingEntry s : rawStandings) {
            int rank = eventRanks.merge(s.tournamentId(), 1, Integer::sum);
            standings.add(new StandingEntry(
                rank, s.tournamentId(), s.tournamentName(), s.sportName(),
                s.athleteId(), s.athleteName(), s.score(), s.rankingPosition(), s.remarks(), s.recordedAt()
            ));
        }

        // 2. Top performers by metric
        List<PerformanceRecord> allRecords = sportId == null
            ? performance.findAllByOrderByRecordedAtDesc()
            : performance.findBySportIdOrderByRecordedAtDesc(sportId);

        // Ignore records whose stored sport disagrees with their athlete.
        allRecords = allRecords.stream().filter(r -> {
            Athlete a = athleteMap.get(r.getAthleteId());
            return a != null && r.getSportId().equals(a.getSportId())
                && (sportId == null || sportId.equals(r.getSportId()));
        }).toList();
        Set<String> availableMetrics = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (PerformanceRecord r : allRecords) availableMetrics.add(r.getMetricName().strip());

        String selectedMetric = (metricName != null && !metricName.isBlank())
            ? metricName.strip()
            : availableMetrics.stream().findFirst().orElse(null);

        // Never compare different units (or different sports), even if the metric labels match.
        record Group(Long sport, String unit) {}
        Map<Group, Map<Long, PerformanceRecord>> groups = new LinkedHashMap<>();
        if (selectedMetric != null) {
            for (PerformanceRecord r : allRecords) {
                if (!r.getMetricName().strip().equalsIgnoreCase(selectedMetric)) continue;
                Group key = new Group(r.getSportId(), MetricRanking.normalize(r.getUnit()));
                Map<Long, PerformanceRecord> best = groups.computeIfAbsent(key, ignored -> new HashMap<>());
                best.merge(r.getAthleteId(), r, (a, b) ->
                    MetricRanking.compare(selectedMetric, a.getMetricValue(), b.getMetricValue()) <= 0 ? a : b);
            }
        }
        List<TopPerformerEntry> topPerformers = new ArrayList<>();
        List<Group> orderedGroups = groups.keySet().stream()
            .sorted(Comparator.comparing(Group::sport).thenComparing(Group::unit)).toList();
        for (Group group : orderedGroups) {
            List<PerformanceRecord> sorted = new ArrayList<>(groups.get(group).values());
            sorted.sort((a, b) -> {
                int compare = MetricRanking.compare(selectedMetric, a.getMetricValue(), b.getMetricValue());
                return compare != 0 ? compare : a.getAthleteId().compareTo(b.getAthleteId());
            });
            for (int i = 0; i < sorted.size(); i++) {
                PerformanceRecord r = sorted.get(i);
                Athlete a = athleteMap.get(r.getAthleteId());
                topPerformers.add(new TopPerformerEntry(
                    i + 1, r.getAthleteId(), userNames.getOrDefault(a.getUserId(), "Unknown"),
                    r.getSportId(), sportNames.getOrDefault(r.getSportId(), "Unknown"),
                    r.getMetricName(), r.getMetricValue().stripTrailingZeros(), r.getUnit(),
                    r.getRecordedAt(), MetricRanking.lowerIsBetter(selectedMetric)
                ));
            }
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
            .thenComparing(Comparator.comparingInt(ConsistencyEntry::completedSessions).reversed())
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
