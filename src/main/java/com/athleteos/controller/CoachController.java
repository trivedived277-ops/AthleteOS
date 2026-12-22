package com.athleteos.controller;

import com.athleteos.dto.AuthDtos.CoachBrief;
import com.athleteos.dto.DashboardDtos.CoachAthleteDetailResponse;
import com.athleteos.dto.DashboardDtos.CoachAthleteSummaryDto;
import com.athleteos.dto.DashboardDtos.CoachDashboardResponse;
import com.athleteos.dto.DashboardDtos.CoachProfileUpdateRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceResponse;
import com.athleteos.dto.TournamentDtos.RegistrationResponse;
import com.athleteos.dto.TournamentDtos.RegistrationReviewRequest;
import com.athleteos.dto.TournamentDtos.ResultRequest;
import com.athleteos.dto.TournamentDtos.ResultResponse;
import com.athleteos.dto.TournamentDtos.TournamentRequest;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.dto.TournamentDtos.TournamentUpdateRequest;
import com.athleteos.dto.TrainingDtos.TrainingRequest;
import com.athleteos.dto.TrainingDtos.TrainingResponse;
import com.athleteos.enums.TrainingStatus;
import com.athleteos.service.CoachService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/coach")
public class CoachController {

    private final CoachService coachService;

    public CoachController(CoachService coachService) {
        this.coachService = coachService;
    }

    @GetMapping("/dashboard")
    public CoachDashboardResponse dashboard(Principal p) {
        return coachService.dashboard(p.getName());
    }

    @PutMapping("/profile")
    public CoachBrief updateProfile(Principal p, @Valid @RequestBody CoachProfileUpdateRequest req) {
        return coachService.updateProfile(p.getName(), req);
    }

    @GetMapping("/athletes")
    public List<CoachAthleteSummaryDto> listAthletes(Principal p) {
        return coachService.listAthletes(p.getName());
    }

    @GetMapping("/athletes/{athleteId}")
    public CoachAthleteDetailResponse athleteDetail(Principal p, @PathVariable Long athleteId) {
        return coachService.athleteDetail(p.getName(), athleteId);
    }

    @PostMapping("/athletes/{athleteId}/training")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingResponse assignTraining(
            Principal p, @PathVariable Long athleteId, @Valid @RequestBody TrainingRequest req) {
        return coachService.assignTraining(p.getName(), athleteId, req);
    }

    @PutMapping("/training/{sessionId}")
    public TrainingResponse updateTraining(
            Principal p, @PathVariable Long sessionId, @Valid @RequestBody TrainingRequest req) {
        return coachService.updateTraining(p.getName(), sessionId, req);
    }

    @PostMapping("/training/{sessionId}/complete")
    public TrainingResponse completeTraining(Principal p, @PathVariable Long sessionId) {
        return coachService.updateTrainingStatus(p.getName(), sessionId, TrainingStatus.COMPLETED);
    }

    @PostMapping("/training/{sessionId}/cancel")
    public TrainingResponse cancelTraining(Principal p, @PathVariable Long sessionId) {
        return coachService.updateTrainingStatus(p.getName(), sessionId, TrainingStatus.CANCELLED);
    }

    @PostMapping("/athletes/{athleteId}/performance")
    @ResponseStatus(HttpStatus.CREATED)
    public PerformanceResponse recordPerformance(
            Principal p, @PathVariable Long athleteId, @Valid @RequestBody PerformanceRequest req) {
        return coachService.recordPerformance(p.getName(), athleteId, req);
    }

    @GetMapping("/tournaments")
    public List<TournamentResponse> listTournaments(Principal p) {
        return coachService.listTournaments(p.getName());
    }

    @PostMapping("/tournaments")
    @ResponseStatus(HttpStatus.CREATED)
    public TournamentResponse createTournament(Principal p, @Valid @RequestBody TournamentRequest req) {
        return coachService.createTournament(p.getName(), req);
    }

    @PutMapping("/tournaments/{id}")
    public TournamentResponse updateTournament(
            Principal p, @PathVariable Long id, @Valid @RequestBody TournamentUpdateRequest req) {
        return coachService.updateTournament(p.getName(), id, req);
    }

    @GetMapping("/tournaments/{id}/registrations")
    public List<RegistrationResponse> listRegistrations(Principal p, @PathVariable Long id) {
        return coachService.listRegistrations(p.getName(), id);
    }

    @PatchMapping("/registrations/{registrationId}")
    public RegistrationResponse reviewRegistration(
            Principal p, @PathVariable Long registrationId, @Valid @RequestBody RegistrationReviewRequest req) {
        return coachService.reviewRegistration(p.getName(), registrationId, req);
    }

    @PostMapping("/registrations/{registrationId}/result")
    public ResultResponse recordResult(
            Principal p, @PathVariable Long registrationId, @Valid @RequestBody ResultRequest req) {
        return coachService.recordResult(p.getName(), registrationId, req);
    }
}
