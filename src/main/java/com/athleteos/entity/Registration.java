package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "registrations")
public class Registration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "tournament_id")
    private Long tournamentId;
    public Long getTournamentId() { return tournamentId; }
    public void setTournamentId(Long value) { this.tournamentId = value; }

    @Column(name = "athlete_id")
    private Long athleteId;
    public Long getAthleteId() { return athleteId; }
    public void setAthleteId(Long value) { this.athleteId = value; }


    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "status", length = 20)
    private RegistrationStatus status = RegistrationStatus.PENDING;
    public RegistrationStatus getStatus() { return status; }
    public void setStatus(RegistrationStatus value) { this.status = value; }

    @Column(name = "registered_at", insertable = false, updatable = false)
    private LocalDateTime registeredAt;
    public LocalDateTime getRegisteredAt() { return registeredAt; }

}
