package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "tournaments")
public class Tournament {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "sport_id")
    private Long sportId;
    public Long getSportId() { return sportId; }
    public void setSportId(Long value) { this.sportId = value; }

    @Column(name = "created_by")
    private Long createdBy;
    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long value) { this.createdBy = value; }

    @Column(name = "name", length = 150)
    private String name;
    public String getName() { return name; }
    public void setName(String value) { this.name = value; }

    @Column(name = "description", length = 1000)
    private String description;
    public String getDescription() { return description; }
    public void setDescription(String value) { this.description = value; }

    @Column(name = "venue", length = 255)
    private String venue;
    public String getVenue() { return venue; }
    public void setVenue(String value) { this.venue = value; }

    @Column(name = "start_date")
    private LocalDate startDate;
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate value) { this.startDate = value; }

    @Column(name = "end_date")
    private LocalDate endDate;
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate value) { this.endDate = value; }

    @Column(name = "registration_deadline")
    private LocalDateTime registrationDeadline;
    public LocalDateTime getRegistrationDeadline() { return registrationDeadline; }
    public void setRegistrationDeadline(LocalDateTime value) { this.registrationDeadline = value; }

    @Column(name = "max_participants")
    private int maxParticipants;
    public int getMaxParticipants() { return maxParticipants; }
    public void setMaxParticipants(int value) { this.maxParticipants = value; }


    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "status", length = 20)
    private TournamentStatus status = TournamentStatus.UPCOMING;
    public TournamentStatus getStatus() { return status; }
    public void setStatus(TournamentStatus value) { this.status = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
