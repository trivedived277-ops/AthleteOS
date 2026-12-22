package com.athleteos.repository;

import com.athleteos.entity.Registration;
import com.athleteos.enums.RegistrationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

@Repository
public interface RegistrationRepository extends JpaRepository<Registration, Long> {
    List<Registration> findByAthleteId(Long athleteId);
    List<Registration> findByAthleteIdOrderByRegisteredAtDesc(Long athleteId);
    List<Registration> findByTournamentIdOrderByRegisteredAtAsc(Long tournamentId);
    List<Registration> findByTournamentIdIn(Collection<Long> tournamentIds);
    boolean existsByTournamentIdAndAthleteId(Long tournamentId, Long athleteId);
    long countByTournamentIdAndStatusIn(Long tournamentId, Collection<RegistrationStatus> statuses);
    long countByStatus(RegistrationStatus status);
}
