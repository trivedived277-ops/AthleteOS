package com.athleteos.controller;

import com.athleteos.dto.ApiResponse;
import com.athleteos.dto.AuthDtos.AthleteBrief;
import com.athleteos.dto.DashboardDtos.AthleteDashboardResponse;
import com.athleteos.dto.DashboardDtos.AthleteProfileUpdateRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceAnalyticsResponse;
import com.athleteos.dto.PerformanceDtos.PerformanceRequest;
import com.athleteos.dto.PerformanceDtos.PerformanceResponse;
import com.athleteos.dto.TournamentDtos.RegistrationResponse;
import com.athleteos.dto.TrainingDtos.TrainingRequest;
import com.athleteos.dto.TrainingDtos.TrainingResponse;
import com.athleteos.service.AthleteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/athlete")
public class AthleteController {

    private final AthleteService athleteService;

    public AthleteController(AthleteService athleteService) {
        this.athleteService = athleteService;
    }

    @GetMapping("/dashboard")
    public AthleteDashboardResponse dashboard(Principal p) {
        return athleteService.dashboard(p.getName());
    }

    @PutMapping("/profile")
    public AthleteBrief updateProfile(Principal p, @Valid @RequestBody AthleteProfileUpdateRequest req) {
        return athleteService.updateProfile(p.getName(), req);
    }

    @GetMapping("/training")
    public List<TrainingResponse> listTraining(Principal p) {
        return athleteService.listTraining(p.getName());
    }

    @PostMapping("/training")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainingResponse addTraining(Principal p, @Valid @RequestBody TrainingRequest req) {
        return athleteService.addTraining(p.getName(), req);
    }

    @PutMapping("/training/{id}")
    public TrainingResponse updateTraining(
            Principal p, @PathVariable Long id, @Valid @RequestBody TrainingRequest req) {
        return athleteService.updateTraining(p.getName(), id, req);
    }

    @PostMapping("/training/{id}/complete")
    public TrainingResponse completeTraining(Principal p, @PathVariable Long id) {
        return athleteService.complete(p.getName(), id);
    }

    @PostMapping("/training/{id}/cancel")
    public TrainingResponse cancelTraining(Principal p, @PathVariable Long id) {
        return athleteService.cancelTraining(p.getName(), id);
    }

    @DeleteMapping("/training/{id}")
    public ApiResponse deleteTraining(Principal p, @PathVariable Long id) {
        athleteService.deleteTraining(p.getName(), id);
        return new ApiResponse(true, "Training session deleted.");
    }

    @GetMapping("/performance")
    public List<PerformanceResponse> listPerformance(
            Principal p, @RequestParam(required = false) String metricName) {
        return athleteService.listPerformance(p.getName(), metricName);
    }

    @PostMapping("/performance")
    @ResponseStatus(HttpStatus.CREATED)
    public PerformanceResponse addPerformance(Principal p, @Valid @RequestBody PerformanceRequest req) {
        return athleteService.addMetric(p.getName(), req);
    }

    @DeleteMapping("/performance/{id}")
    public ApiResponse deletePerformance(Principal p, @PathVariable Long id) {
        athleteService.deleteMetric(p.getName(), id);
        return new ApiResponse(true, "Performance record deleted.");
    }

    @GetMapping("/analytics")
    public PerformanceAnalyticsResponse analytics(Principal p) {
        return athleteService.getAnalytics(p.getName());
    }

    @PostMapping("/tournaments/{id}/join")
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse joinTournament(Principal p, @PathVariable Long id) {
        return athleteService.join(p.getName(), id);
    }

    @PostMapping("/registrations/{id}/cancel")
    public RegistrationResponse cancelRegistration(Principal p, @PathVariable Long id) {
        return athleteService.cancelRegistration(p.getName(), id);
    }
}
