package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "performance_records")
public class PerformanceRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "athlete_id")
    private Long athleteId;
    public Long getAthleteId() { return athleteId; }
    public void setAthleteId(Long value) { this.athleteId = value; }

    @Column(name = "sport_id")
    private Long sportId;
    public Long getSportId() { return sportId; }
    public void setSportId(Long value) { this.sportId = value; }

    @Column(name = "metric_name", length = 100)
    private String metricName;
    public String getMetricName() { return metricName; }
    public void setMetricName(String value) { this.metricName = value; }

    @Column(name = "metric_value", precision = 12, scale = 4)
    private BigDecimal metricValue;
    public BigDecimal getMetricValue() { return metricValue; }
    public void setMetricValue(BigDecimal value) { this.metricValue = value; }

    @Column(name = "unit", length = 30)
    private String unit;
    public String getUnit() { return unit; }
    public void setUnit(String value) { this.unit = value; }

    @Column(name = "recorded_at")
    private LocalDateTime recordedAt;
    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime value) { this.recordedAt = value; }

    @Column(name = "notes", length = 500)
    private String notes;
    public String getNotes() { return notes; }
    public void setNotes(String value) { this.notes = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
