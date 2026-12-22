package com.athleteos.repository;

import com.athleteos.entity.Coach;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CoachRepository extends JpaRepository<Coach, Long> {
    Optional<Coach> findByUserId(Long userId);
    List<Coach> findBySportId(Long sportId);
    long countBySportId(Long sportId);
}
