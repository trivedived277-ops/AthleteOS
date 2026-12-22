package com.athleteos.controller;

import com.athleteos.dto.LeaderboardDtos.LeaderboardResponse;
import com.athleteos.service.LeaderboardService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/leaderboards")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public LeaderboardResponse get(
            @RequestParam(required = false) Long sportId,
            @RequestParam(required = false) Long tournamentId,
            @RequestParam(required = false) String metric) {
        return leaderboardService.build(sportId, tournamentId, metric);
    }
}
