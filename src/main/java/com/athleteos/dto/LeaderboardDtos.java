package com.athleteos.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class LeaderboardDtos {
    private LeaderboardDtos() {}

    public record StandingEntry(
        int rank,
        Long tournamentId,
        String tournamentName,
        String sportName,
        Long athleteId,
        String athleteName,
        BigDecimal score,
        Integer rankingPosition,
        String remarks,
        LocalDateTime recordedAt
    ) {}

    public record TopPerformerEntry(
        int rank,
        Long athleteId,
        String athleteName,
        Long sportId,
        String sportName,
        String metricName,
        BigDecimal bestValue,
        String unit,
        LocalDateTime recordedAt,
        boolean lowerIsBetter
    ) {}

    public record ConsistencyEntry(
        int rank,
        Long athleteId,
        String athleteName,
        Long sportId,
        String sportName,
        int completedSessions,
        int completedMinutes,
        int totalSessions,
        double completionRate
    ) {}

    public record LeaderboardResponse(
        List<String> availableMetrics,
        List<StandingEntry> tournamentStandings,
        List<TopPerformerEntry> topPerformers,
        List<ConsistencyEntry> trainingConsistency
    ) {}
}
