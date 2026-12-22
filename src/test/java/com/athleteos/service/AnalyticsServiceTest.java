package com.athleteos.service;

import com.athleteos.dto.PerformanceDtos.MetricSeries;
import com.athleteos.dto.PerformanceDtos.PerformanceAnalyticsResponse;
import com.athleteos.entity.PerformanceRecord;
import com.athleteos.entity.TrainingSession;
import com.athleteos.enums.Intensity;
import com.athleteos.enums.TrainingStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnalyticsServiceTest {

    private final AnalyticsService analyticsService = new AnalyticsService();

    @Test
    void computesTrainingLoadCompletionRateAndMetricDeltas() {
        LocalDateTime now = LocalDateTime.now();

        TrainingSession s1 = session(now.minusDays(2), 60, Intensity.HIGH, TrainingStatus.COMPLETED);
        TrainingSession s2 = session(now.minusDays(1), 45, Intensity.MEDIUM, TrainingStatus.COMPLETED);
        TrainingSession s3 = session(now.plusDays(1), 30, Intensity.LOW, TrainingStatus.SCHEDULED);
        TrainingSession s4 = session(now.minusDays(3), 90, Intensity.HIGH, TrainingStatus.CANCELLED);

        PerformanceRecord r1 = metric("100m Sprint", "11.8000", "sec", now.minusDays(10));
        PerformanceRecord r2 = metric("100m Sprint", "11.4000", "sec", now.minusDays(2));

        PerformanceAnalyticsResponse result = analyticsService.compute(
            List.of(s1, s2, s3, s4),
            List.of(r2, r1)
        );

        assertEquals(4, result.totalSessions());
        assertEquals(1, result.scheduledSessions());
        assertEquals(2, result.completedSessions());
        assertEquals(1, result.cancelledSessions());
        assertEquals(105, result.completedMinutes());
        assertEquals(66.7, result.completionRate());
        assertEquals(60, result.minutesByIntensity().get("HIGH"));
        assertEquals(45, result.minutesByIntensity().get("MEDIUM"));
        assertEquals(0, result.minutesByIntensity().get("LOW"));
        assertEquals(8, result.weeklyTrend().size());

        assertEquals(1, result.metrics().size());
        MetricSeries sprint = result.metrics().get(0);
        assertEquals("100m Sprint", sprint.metricName());
        assertEquals(2, sprint.count());
        assertEquals(0, new BigDecimal("11.4").compareTo(sprint.latest()));
        assertEquals(0, new BigDecimal("11.4").compareTo(sprint.min()));
        assertEquals(0, new BigDecimal("11.8").compareTo(sprint.max()));
        assertEquals(0, new BigDecimal("11.6").compareTo(sprint.average()));
        assertEquals(0, new BigDecimal("-0.4").compareTo(sprint.delta()));
    }

    @Test
    void handlesEmptyDataGracefully() {
        PerformanceAnalyticsResponse result = analyticsService.compute(List.of(), List.of());
        assertEquals(0, result.totalSessions());
        assertEquals(0.0, result.completionRate());
        assertEquals(8, result.weeklyTrend().size());
        assertTrue(result.metrics().isEmpty());
    }

    private TrainingSession session(LocalDateTime date, int mins, Intensity intensity, TrainingStatus status) {
        TrainingSession s = new TrainingSession();
        s.setSessionDate(date);
        s.setDurationMinutes(mins);
        s.setIntensity(intensity);
        s.setStatus(status);
        return s;
    }

    private PerformanceRecord metric(String name, String value, String unit, LocalDateTime at) {
        PerformanceRecord r = new PerformanceRecord();
        r.setMetricName(name);
        r.setMetricValue(new BigDecimal(value));
        r.setUnit(unit);
        r.setRecordedAt(at);
        return r;
    }
}
