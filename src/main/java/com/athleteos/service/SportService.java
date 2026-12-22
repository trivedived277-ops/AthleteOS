package com.athleteos.service;

import com.athleteos.dto.SportResponse;
import com.athleteos.repository.SportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class SportService {

    private final SportRepository sportRepository;

    public SportService(SportRepository sportRepository) {
        this.sportRepository = sportRepository;
    }

    @Transactional(readOnly = true)
    public List<SportResponse> getAllSports() {
        return sportRepository.findAllByOrderByNameAsc()
                .stream()
                .map(sport -> new SportResponse(
                    sport.getId(),
                    sport.getName(),
                    sport.getDescription()
                ))
                .toList();
    }
}
