package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "coaches")
public class Coach {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "user_id")
    private Long userId;
    public Long getUserId() { return userId; }
    public void setUserId(Long value) { this.userId = value; }

    @Column(name = "sport_id")
    private Long sportId;
    public Long getSportId() { return sportId; }
    public void setSportId(Long value) { this.sportId = value; }

    @Column(name = "experience_years")
    private int experienceYears;
    public int getExperienceYears() { return experienceYears; }
    public void setExperienceYears(int value) { this.experienceYears = value; }

    @Column(name = "specialization", length = 150)
    private String specialization;
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String value) { this.specialization = value; }

    @Column(name = "bio", length = 500)
    private String bio;
    public String getBio() { return bio; }
    public void setBio(String value) { this.bio = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
