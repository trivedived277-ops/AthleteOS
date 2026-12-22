package com.athleteos.controller;

import com.athleteos.dto.ApiResponse;
import com.athleteos.dto.DashboardDtos.AdminCreateUserRequest;
import com.athleteos.dto.DashboardDtos.AdminDashboardResponse;
import com.athleteos.dto.DashboardDtos.AdminUserResponse;
import com.athleteos.dto.DashboardDtos.AuditLogResponse;
import com.athleteos.dto.DashboardDtos.CoachAssignmentRequest;
import com.athleteos.dto.DashboardDtos.CoachAssignmentResponse;
import com.athleteos.dto.DashboardDtos.SportRequest;
import com.athleteos.dto.DashboardDtos.UserStatusRequest;
import com.athleteos.dto.SportResponse;
import com.athleteos.dto.TournamentDtos.TournamentResponse;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.service.AdminService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public AdminDashboardResponse dashboard() {
        return adminService.dashboard();
    }

    @GetMapping("/users")
    public List<AdminUserResponse> listUsers() {
        return adminService.listUsers();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminUserResponse createUser(Principal p, @Valid @RequestBody AdminCreateUserRequest req) {
        return adminService.createUser(p.getName(), req);
    }

    @PatchMapping("/users/{id}/status")
    public AdminUserResponse updateUserStatus(
            Principal p, @PathVariable Long id, @Valid @RequestBody UserStatusRequest req) {
        return adminService.updateUserStatus(p.getName(), id, req.enabled());
    }

    @GetMapping("/assignments")
    public List<CoachAssignmentResponse> listAssignments() {
        return adminService.listAssignments();
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public CoachAssignmentResponse assignCoach(
            Principal p, @Valid @RequestBody CoachAssignmentRequest req) {
        return adminService.assignCoachAthlete(p.getName(), req);
    }

    @DeleteMapping("/assignments/{coachId}/{athleteId}")
    public ApiResponse unassignCoach(
            Principal p, @PathVariable Long coachId, @PathVariable Long athleteId) {
        adminService.unassignCoachAthlete(p.getName(), coachId, athleteId);
        return new ApiResponse(true, "Assignment removed.");
    }

    @PostMapping("/sports")
    @ResponseStatus(HttpStatus.CREATED)
    public SportResponse createSport(Principal p, @Valid @RequestBody SportRequest req) {
        return adminService.createSport(p.getName(), req);
    }

    @PutMapping("/sports/{id}")
    public SportResponse updateSport(
            Principal p, @PathVariable Long id, @Valid @RequestBody SportRequest req) {
        return adminService.updateSport(p.getName(), id, req);
    }

    @DeleteMapping("/sports/{id}")
    public ApiResponse deleteSport(Principal p, @PathVariable Long id) {
        adminService.deleteSport(p.getName(), id);
        return new ApiResponse(true, "Sport removed.");
    }

    @GetMapping("/tournaments")
    public List<TournamentResponse> listTournaments() {
        return adminService.listTournaments();
    }

    @DeleteMapping("/tournaments/{id}")
    public ApiResponse deleteTournament(Principal p, @PathVariable Long id) {
        adminService.deleteTournament(p.getName(), id);
        return new ApiResponse(true, "Tournament deleted.");
    }

    @GetMapping("/audit-logs")
    public List<AuditLogResponse> auditLogs(
            @RequestParam(required = false) AuditOutcome outcome,
            @RequestParam(required = false) String action) {
        return adminService.listAuditLogs(outcome, action);
    }
}
