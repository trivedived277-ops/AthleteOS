package com.athleteos.entity;

import jakarta.persistence.*;
import java.time.*;
import java.math.BigDecimal;
import com.athleteos.enums.*;

@Entity
@Table(name = "results")
public class Result {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    public Long getId() { return id; }
    @Column(name = "registration_id")
    private Long registrationId;
    public Long getRegistrationId() { return registrationId; }
    public void setRegistrationId(Long value) { this.registrationId = value; }

    @Column(name = "score", precision = 12, scale = 4)
    private BigDecimal score;
    public BigDecimal getScore() { return score; }
    public void setScore(BigDecimal value) { this.score = value; }

    @Column(name = "ranking_position")
    private Integer rankingPosition;
    public Integer getRankingPosition() { return rankingPosition; }
    public void setRankingPosition(Integer value) { this.rankingPosition = value; }

    @Column(name = "remarks", length = 500)
    private String remarks;
    public String getRemarks() { return remarks; }
    public void setRemarks(String value) { this.remarks = value; }

    @Column(name = "recorded_at", insertable = false, updatable = false)
    private LocalDateTime recordedAt;
    public LocalDateTime getRecordedAt() { return recordedAt; }

}
