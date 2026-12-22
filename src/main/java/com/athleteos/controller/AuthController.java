package com.athleteos.controller;

import com.athleteos.dto.ApiResponse;
import com.athleteos.dto.AuthDtos.CsrfResponse;
import com.athleteos.dto.AuthDtos.CurrentUserResponse;
import com.athleteos.dto.AuthDtos.PasswordChangeRequest;
import com.athleteos.dto.RegisterRequest;
import com.athleteos.dto.UserResponse;
import com.athleteos.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @GetMapping("/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName(), token.getParameterName());
    }

    @GetMapping("/me")
    public CurrentUserResponse currentUser(Principal principal) {
        return authService.currentUser(principal.getName());
    }

    @PutMapping("/password")
    public ApiResponse changePassword(
            Principal principal,
            @Valid @RequestBody PasswordChangeRequest request) {
        authService.changePassword(principal.getName(), request);
        return new ApiResponse(true, "Password updated.");
    }
}
