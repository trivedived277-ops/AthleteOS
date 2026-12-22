package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "training_sessions")
public class TrainingSession {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "athlete_id")
    private Long athleteId;
    public Long getAthleteId() { return athleteId; }
    public void setAthleteId(Long value) { this.athleteId = value; }

    @Column(name = "coach_id")
    private Long coachId;
    public Long getCoachId() { return coachId; }
    public void setCoachId(Long value) { this.coachId = value; }

    @Column(name = "title", length = 150)
    private String title;
    public String getTitle() { return title; }
    public void setTitle(String value) { this.title = value; }

    @Column(name = "description", length = 1000)
    private String description;
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }

    @Column(name = "session_date")
    private LocalDateTime sessionDate;
    public LocalDateTime getSessionDate() { return sessionDate; }
    public void setSessionDate(LocalDateTime value) { this.sessionDate = value; }

    @Column(name = "duration_minutes")
    private int durationMinutes;
    public int getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(int value) { this.durationMinutes = value; }


    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "intensity", length = 20)
    private Intensity intensity;
    public Intensity getIntensity() { return intensity; }
    public void setIntensity(Intensity value) { this.intensity = value; }


    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "status", length = 20)
    private TrainingStatus status = TrainingStatus.SCHEDULED;
    public TrainingStatus getStatus() { return status; }
    public void setStatus(TrainingStatus value) { this.status = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
