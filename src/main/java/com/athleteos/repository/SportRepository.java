package com.athleteos.repository;

import com.athleteos.entity.Sport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.List;

public interface SportRepository extends JpaRepository<Sport, Long> {

    Optional<Sport> findByNameIgnoreCase(String name);

    List<Sport> findAllByOrderByNameAsc();
}
