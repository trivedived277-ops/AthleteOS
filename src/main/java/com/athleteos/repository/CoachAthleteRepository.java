package com.athleteos.repository;

import com.athleteos.entity.CoachAthlete;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CoachAthleteRepository extends JpaRepository<CoachAthlete, CoachAthlete.Key> {
    List<CoachAthlete> findByCoachId(Long coachId);
    List<CoachAthlete> findByAthleteId(Long athleteId);
    boolean existsByCoachIdAndAthleteId(Long coachId, Long athleteId);
    void deleteByCoachIdAndAthleteId(Long coachId, Long athleteId);
    long countByCoachId(Long coachId);
}
