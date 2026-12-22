package com.athleteos.repository;

import com.athleteos.entity.TrainingSession;
import com.athleteos.enums.TrainingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface TrainingSessionRepository extends JpaRepository<TrainingSession, Long> {
    List<TrainingSession> findByAthleteIdOrderBySessionDateDesc(Long athleteId);
    List<TrainingSession> findByAthleteIdInOrderBySessionDateDesc(Collection<Long> athleteIds);
    List<TrainingSession> findByCoachIdOrderBySessionDateDesc(Long coachId);
    List<TrainingSession> findByStatus(TrainingStatus status);
    long countByStatus(TrainingStatus status);
}
