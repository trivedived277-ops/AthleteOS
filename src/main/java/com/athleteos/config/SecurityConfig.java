package com.athleteos.config;

import com.athleteos.enums.AuditOutcome;
import com.athleteos.service.AuditLogService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

import java.io.IOException;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final AuthRateLimitFilter rateLimitFilter;
    private final AuditLogService auditLogService;

    public SecurityConfig(AuthRateLimitFilter rateLimitFilter, AuditLogService auditLogService) {
        this.rateLimitFilter = rateLimitFilter;
        this.auditLogService = auditLogService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

        http
            .csrf(csrf -> csrf.csrfTokenRepository(
                CookieCsrfTokenRepository.withHttpOnlyFalse()))

            .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter.class)

            .headers(headers -> headers
                .contentTypeOptions(Customizer.withDefaults())
                .frameOptions(frame -> frame.deny())
                .referrerPolicy(ref -> ref.policy(
                    ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                    "default-src 'self'; "
                        + "script-src 'self'; "
                        + "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; "
                        + "font-src 'self' https://fonts.gstatic.com data:; "
                        + "img-src 'self' data:; "
                        + "connect-src 'self'; "
                        + "frame-ancestors 'none'; "
                        + "base-uri 'self'; "
                        + "form-action 'self'"))
                .addHeaderWriter(new StaticHeadersWriter(
                    "Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
            )

            .authorizeHttpRequests(auth -> auth
                .requestMatchers(
                    "/", "/index.html", "/login.html",
                    "/register.html", "/css/**",
                    "/js/**", "/images/**",
                    "/favicon.ico", "/favicon.svg",
                    "/actuator/health", "/actuator/health/**",
                    "/api/auth/csrf"
                ).permitAll()

                .requestMatchers(HttpMethod.GET, "/api/sports").permitAll()

                .requestMatchers(HttpMethod.POST,
                    "/api/auth/register",
                    "/api/auth/login").permitAll()

                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/coach/**").hasAnyRole("COACH", "ADMIN")
                .requestMatchers("/api/athlete/**").hasRole("ATHLETE")

                .anyRequest().authenticated()
            )

            .formLogin(form -> form
                .loginPage("/login.html")
                .loginProcessingUrl("/api/auth/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler((req, res, auth) -> {
                    auditLogService.recordByEmailSafely(
                        auth.getName(), "LOGIN", "USER", null, AuditOutcome.SUCCESS);
                    writeJson(res, HttpServletResponse.SC_OK,
                        "{\"message\":\"Signed in successfully.\"}");
                })
                .failureHandler((req, res, ex) -> {
                    auditLogService.recordSafely(
                        null, "LOGIN", "USER", null, AuditOutcome.FAILURE);
                    writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                        "{\"message\":\"Invalid email or password.\"}");
                })
                .permitAll()
            )

            .logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID", "XSRF-TOKEN")
                .logoutSuccessHandler((req, res, auth) -> {
                    if (auth != null) {
                        auditLogService.recordByEmailSafely(
                            auth.getName(), "LOGOUT", "USER", null, AuditOutcome.SUCCESS);
                    }
                    writeJson(res, HttpServletResponse.SC_OK,
                        "{\"message\":\"Signed out successfully.\"}");
                })
            )

            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) ->
                    writeJson(res, HttpServletResponse.SC_UNAUTHORIZED,
                        "{\"message\":\"Authentication required.\"}"))
                .accessDeniedHandler((req, res, e) ->
                    writeJson(res, HttpServletResponse.SC_FORBIDDEN,
                        "{\"message\":\"You do not have permission to perform this action.\"}"))
            )

            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .sessionFixation(fixation -> fixation.changeSessionId())
                .maximumSessions(2)
            );

        return http.build();
    }

    private static void writeJson(HttpServletResponse response, int status, String json)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(json);
    }
}
