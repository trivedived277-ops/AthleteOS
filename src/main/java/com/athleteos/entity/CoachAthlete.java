package com.athleteos.entity;
import jakarta.persistence.*;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
@Entity
@Table(name="coach_athletes")
@IdClass(CoachAthlete.Key.class)
public class CoachAthlete {
    @Id @Column(name="coach_id") private Long coachId;
    @Id @Column(name="athlete_id") private Long athleteId;
    @Column(name="assigned_at", insertable=false, updatable=false) private LocalDateTime assignedAt;
    public Long getCoachId(){return coachId;}
    public void setCoachId(Long value){coachId=value;}
    public Long getAthleteId(){return athleteId;}
    public void setAthleteId(Long value){athleteId=value;}
    public LocalDateTime getAssignedAt(){return assignedAt;}
    public static class Key implements Serializable {
        public Long coachId;
        public Long athleteId;
        public Key() {}
        public boolean equals(Object o){return o instanceof Key k && Objects.equals(coachId,k.coachId) && Objects.equals(athleteId,k.athleteId);}
        public int hashCode(){return Objects.hash(coachId,athleteId);}
    }
}
