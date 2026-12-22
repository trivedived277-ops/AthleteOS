package com.athleteos.repository;

import com.athleteos.entity.Athlete;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AthleteRepository extends JpaRepository<Athlete, Long> {
    Optional<Athlete> findByUserId(Long userId);
    List<Athlete> findBySportId(Long sportId);
    List<Athlete> findByIdIn(Collection<Long> ids);
    long countBySportId(Long sportId);
}
