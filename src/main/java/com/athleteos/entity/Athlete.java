package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "athletes")
public class Athlete {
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


    @Enumerated(EnumType.STRING)
    @org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.VARCHAR)
    @Column(name = "experience_level", length = 30)
    private ExperienceLevel experienceLevel = ExperienceLevel.BEGINNER;
    public ExperienceLevel getExperienceLevel() { return experienceLevel; }
    public void setExperienceLevel(ExperienceLevel value) { this.experienceLevel = value; }

    @Column(name = "bio", length = 500)
    private String bio;
    public String getBio() { return bio; }
    public void setBio(String value) { this.bio = value; }

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
    public LocalDateTime getCreatedAt() { return createdAt; }

}
