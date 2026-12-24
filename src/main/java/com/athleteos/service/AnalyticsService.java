package com.athleteos.service;

import com.athleteos.dto.PerformanceDtos.MetricPoint;
import com.athleteos.dto.PerformanceDtos.MetricSeries;
import com.athleteos.dto.PerformanceDtos.PerformanceAnalyticsResponse;
import com.athleteos.dto.PerformanceDtos.WeeklyTrainingBucket;
import com.athleteos.entity.PerformanceRecord;
import com.athleteos.entity.TrainingSession;
import com.athleteos.enums.Intensity;
import com.athleteos.enums.TrainingStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AnalyticsService {

    private static final DateTimeFormatter WEEK_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    public PerformanceAnalyticsResponse compute(
            List<TrainingSession> sessions,
            List<PerformanceRecord> records) {

        int total = sessions.size();
        int scheduled = 0;
        int completed = 0;
        int cancelled = 0;
        int completedMinutes = 0;

        Map<String, Integer> minutesByIntensity = new LinkedHashMap<>();
        for (Intensity intensity : Intensity.values()) {
            minutesByIntensity.put(intensity.name(), 0);
        }

        LocalDate currentMonday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        Map<LocalDate, int[]> weeklyRaw = new LinkedHashMap<>();
        for (int i = 7; i >= 0; i--) {
            weeklyRaw.put(currentMonday.minusWeeks(i), new int[]{0, 0, 0});
        }

        for (TrainingSession s : sessions) {
            if (s.getStatus() == TrainingStatus.SCHEDULED) {
                scheduled++;
            } else if (s.getStatus() == TrainingStatus.COMPLETED) {
                completed++;
                completedMinutes += s.getDurationMinutes();
                if (s.getIntensity() != null) {
                    minutesByIntensity.merge(s.getIntensity().name(), s.getDurationMinutes(), Integer::sum);
                }
            } else if (s.getStatus() == TrainingStatus.CANCELLED) {
                cancelled++;
            }

            if (s.getSessionDate() != null) {
                LocalDate monday = s.getSessionDate().toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                int[] bucket = weeklyRaw.get(monday);
                if (bucket != null) {
                    bucket[0]++;
                    if (s.getStatus() == TrainingStatus.COMPLETED) {
                        bucket[1]++;
                        bucket[2] += s.getDurationMinutes();
                    }
                }
            }
        }

        int eligible = scheduled + completed;
        double completionRate = eligible == 0 ? 0.0 : Math.round((completed * 1000.0) / eligible) / 10.0;

        List<WeeklyTrainingBucket> weeklyTrend = weeklyRaw.entrySet().stream()
            .map(e -> new WeeklyTrainingBucket(
                WEEK_FORMAT.format(e.getKey()),
                e.getValue()[0],
                e.getValue()[1],
                e.getValue()[2]))
            .toList();

        Map<String, List<PerformanceRecord>> grouped = new LinkedHashMap<>();
        List<PerformanceRecord> chronological = new ArrayList<>(records);
        chronological.sort(Comparator.comparing(PerformanceRecord::getRecordedAt));

        for (PerformanceRecord r : chronological) {
            String key = r.getMetricName().strip().toLowerCase(Locale.ROOT)
                + "|" + r.getUnit().strip().toLowerCase(Locale.ROOT);
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(r);
        }

        List<MetricSeries> metricSeries = new ArrayList<>();
        for (List<PerformanceRecord> list : grouped.values()) {
            PerformanceRecord first = list.get(0);
            PerformanceRecord last = list.get(list.size() - 1);

            BigDecimal min = first.getMetricValue();
            BigDecimal max = first.getMetricValue();
            BigDecimal sum = BigDecimal.ZERO;
            List<MetricPoint> points = new ArrayList<>(list.size());

            for (PerformanceRecord r : list) {
                BigDecimal val = r.getMetricValue();
                if (val.compareTo(min) < 0) min = val;
                if (val.compareTo(max) > 0) max = val;
                sum = sum.add(val);
                points.add(new MetricPoint(r.getRecordedAt(), val));
            }

            BigDecimal avg = sum.divide(BigDecimal.valueOf(list.size()), 4, RoundingMode.HALF_UP)
                .stripTrailingZeros();
            BigDecimal delta = list.size() > 1
                ? last.getMetricValue().subtract(list.get(list.size() - 2).getMetricValue()).stripTrailingZeros()
                : BigDecimal.ZERO;

            metricSeries.add(new MetricSeries(
                last.getMetricName(),
                last.getUnit(),
                list.size(),
                last.getMetricValue().stripTrailingZeros(),
                min.stripTrailingZeros(),
                max.stripTrailingZeros(),
                avg,
                delta,
                points,
                MetricRanking.lowerIsBetter(last.getMetricName())
            ));
        }

        return new PerformanceAnalyticsResponse(
            total,
            scheduled,
            completed,
            cancelled,
            completedMinutes,
            completionRate,
            minutesByIntensity,
            weeklyTrend,
            metricSeries
        );
    }
}
