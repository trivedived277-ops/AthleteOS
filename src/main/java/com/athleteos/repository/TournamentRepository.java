package com.athleteos.repository;

import com.athleteos.entity.Tournament;
import com.athleteos.enums.TournamentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TournamentRepository extends JpaRepository<Tournament, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tournament t where t.id = :id")
    Optional<Tournament> lockById(@Param("id") Long id);

    List<Tournament> findAllByOrderByStartDateDesc();
    List<Tournament> findBySportIdOrderByStartDateDesc(Long sportId);
    List<Tournament> findByStatusOrderByStartDateAsc(TournamentStatus status);
    List<Tournament> findBySportIdAndStatusOrderByStartDateAsc(Long sportId, TournamentStatus status);
    long countByStatus(TournamentStatus status);
}
