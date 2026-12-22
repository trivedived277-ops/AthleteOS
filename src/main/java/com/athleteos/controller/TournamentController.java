package com.athleteos.controller;

import com.athleteos.dto.TournamentDtos.TournamentDetailResponse;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.enums.TournamentStatus;
import com.athleteos.service.TournamentService;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/tournaments")
public class TournamentController {

    private final TournamentService tournamentService;

    public TournamentController(TournamentService tournamentService) {
        this.tournamentService = tournamentService;
    }

    @GetMapping
    public List<TournamentResponse> list(
            Principal p,
            @RequestParam(required = false) Long sportId,
            @RequestParam(required = false) TournamentStatus status) {
        return tournamentService.listTournaments(sportId, status, p == null ? null : p.getName());
    }

    @GetMapping("/{id}")
    public TournamentDetailResponse detail(Principal p, @PathVariable Long id) {
        return tournamentService.getDetail(id, p == null ? null : p.getName());
    }
}
