package com.athleteos.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class PerformanceDtos {
    private PerformanceDtos() {}

    public record PerformanceRequest(
        @NotBlank @Size(max = 100) String metricName,
        @NotNull @Digits(integer = 8, fraction = 4) BigDecimal metricValue,
        @NotBlank @Size(max = 30) String unit,
        @NotNull LocalDateTime recordedAt,
        @Size(max = 500) String notes
    ) {}

    public record PerformanceResponse(
        Long id,
        Long athleteId,
        String athleteName,
        Long sportId,
        String sportName,
        String metricName,
        BigDecimal metricValue,
        String unit,
        LocalDateTime recordedAt,
        String notes,
        LocalDateTime createdAt
    ) {}

    public record MetricPoint(
        LocalDateTime recordedAt,
        BigDecimal value
    ) {}

    public record MetricSeries(
        String metricName,
        String unit,
        int count,
        BigDecimal latest,
        BigDecimal min,
        BigDecimal max,
        BigDecimal average,
        BigDecimal delta,
        List<MetricPoint> points,
        boolean lowerIsBetter
    ) {}

    public record WeeklyTrainingBucket(
        String weekLabel,
        int sessions,
        int completedSessions,
        int completedMinutes
    ) {}

    public record PerformanceAnalyticsResponse(
        int totalSessions,
        int scheduledSessions,
        int completedSessions,
        int cancelledSessions,
        int completedMinutes,
        double completionRate,
        Map<String, Integer> minutesByIntensity,
        List<WeeklyTrainingBucket> weeklyTrend,
        List<MetricSeries> metrics
    ) {}
}
