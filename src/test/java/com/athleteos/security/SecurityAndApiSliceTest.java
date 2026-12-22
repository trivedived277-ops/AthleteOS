package com.athleteos.security;

import com.athleteos.config.AuthRateLimitFilter;
import com.athleteos.config.SecurityConfig;
import com.athleteos.controller.AdminController;
import com.athleteos.controller.AthleteController;
import com.athleteos.controller.AuthController;
import com.athleteos.controller.CoachController;
import com.athleteos.controller.SportController;
import com.athleteos.dto.SportResponse;
import com.athleteos.dto.UserResponse;
import com.athleteos.service.AdminService;
import com.athleteos.service.AthleteService;
import com.athleteos.service.AuditLogService;
import com.athleteos.service.AuthService;
import com.athleteos.service.CoachService;
import com.athleteos.service.SportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({
    AuthController.class,
    SportController.class,
    AthleteController.class,
    CoachController.class,
    AdminController.class
})
@Import({SecurityConfig.class, AuthRateLimitFilter.class})
class SecurityAndApiSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean private AuthService authService;
    @MockitoBean private SportService sportService;
    @MockitoBean private AthleteService athleteService;
    @MockitoBean private CoachService coachService;
    @MockitoBean private AdminService adminService;
    @MockitoBean private AuditLogService auditLogService;

    @Test
    void publicSportsAndCsrfIncludeSecurityHeaders() throws Exception {
        when(sportService.getAllSports()).thenReturn(List.of(new SportResponse(1L, "Athletics", "Track")));

        mockMvc.perform(get("/api/sports"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().exists("Content-Security-Policy"))
            .andExpect(header().string("Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
            .andExpect(jsonPath("$[0].name").value("Athletics"));

        mockMvc.perform(get("/api/auth/csrf"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"));
    }

    @Test
    void unauthenticatedRequestsToProtectedEndpointsReturn401() throws Exception {
        mockMvc.perform(get("/api/athlete/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/coach/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void registerRequiresCsrfToken() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Test User\",\"email\":\"t@example.com\",\"password\":\"StrongPass!2026\",\"sportId\":1}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void registerValidatesInputAndReturnsCreatedWithCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"A\",\"email\":\"bad\",\"password\":\"short\",\"sportId\":1}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors").exists());

        when(authService.register(any())).thenReturn(
            new UserResponse(10L, "Jordan Patel", "jordan@example.com", Set.of("ROLE_ATHLETE")));

        mockMvc.perform(post("/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"fullName\":\"Jordan Patel\",\"email\":\"jordan@example.com\",\"password\":\"StrongPass!2026\",\"sportId\":1}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("jordan@example.com"));
    }

    @Test
    @WithMockUser(username = "athlete@example.com", roles = "ATHLETE")
    void athleteCannotAccessCoachOrAdminEndpoints() throws Exception {
        mockMvc.perform(get("/api/athlete/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/api/coach/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "coach@example.com", roles = "COACH")
    void coachCanAccessCoachButNotAdminOrAthleteEndpoints() throws Exception {
        mockMvc.perform(get("/api/coach/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/api/athlete/dashboard")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void adminCanAccessAdminAndCoachEndpoints() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/api/coach/dashboard")).andExpect(status().isOk());
    }
}
