package com.athleteos.repository;

import com.athleteos.entity.Sport;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.List;

public interface SportRepository extends JpaRepository<Sport, Long> {

    Optional<Sport> findByNameIgnoreCase(String name);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sport s where s.name = :name")
    Optional<Sport> lockByName(@Param("name") String name);

    List<Sport> findAllByOrderByNameAsc();
}
