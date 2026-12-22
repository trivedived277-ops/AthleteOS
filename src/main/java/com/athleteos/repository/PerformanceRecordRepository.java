package com.athleteos.repository;

import com.athleteos.entity.PerformanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface PerformanceRecordRepository extends JpaRepository<PerformanceRecord, Long> {
    List<PerformanceRecord> findByAthleteIdOrderByRecordedAtDesc(Long athleteId);
    List<PerformanceRecord> findByAthleteIdAndMetricNameIgnoreCaseOrderByRecordedAtDesc(Long athleteId, String metricName);
    List<PerformanceRecord> findByAthleteIdInOrderByRecordedAtDesc(Collection<Long> athleteIds);
    List<PerformanceRecord> findBySportIdOrderByRecordedAtDesc(Long sportId);
    List<PerformanceRecord> findAllByOrderByRecordedAtDesc();
}
