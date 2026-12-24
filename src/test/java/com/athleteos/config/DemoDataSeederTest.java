package com.athleteos.config;

import com.athleteos.entity.*;
import com.athleteos.enums.*;
import com.athleteos.repository.*;
import com.athleteos.security.CustomUserDetailsService;
import com.athleteos.service.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Uses an explicitly isolated in-memory DB; never reads Railway or local MySQL configuration. */
@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:multisport_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.datasource.username=sa", "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop", "spring.flyway.enabled=false",
    "athleteos.demo-seed.enabled=false"
})
@AutoConfigureMockMvc
@Transactional
class DemoDataSeederTest {
    @Autowired ApplicationContext context;
    @Autowired UserRepository users;
    @Autowired RoleRepository roles;
    @Autowired SportRepository sports;
    @Autowired AthleteRepository athletes;
    @Autowired CoachRepository coaches;
    @Autowired CoachAthleteRepository links;
    @Autowired TrainingSessionRepository training;
    @Autowired PerformanceRecordRepository records;
    @Autowired TournamentRepository tournaments;
    @Autowired RegistrationRepository registrations;
    @Autowired ResultRepository results;
    @Autowired PasswordService passwords;
    @Autowired AthleteService athleteService;
    @Autowired CoachService coachService;
    @Autowired AdminService adminService;
    @Autowired LeaderboardService leaderboards;
    @Autowired CustomUserDetailsService userDetails;
    @Autowired EntityManager em;
    @Autowired MockMvc mvc;

    @Test
    void catalogCoversAllSportsAndRankingRules() {
        assertEquals(12, DemoSportCatalog.SPORTS.size());
        assertEquals(12, DemoSportCatalog.SPORTS.stream().map(DemoSportCatalog.Spec::sport).distinct().count());
        for (var spec : DemoSportCatalog.SPORTS) {
            assertEquals(8, spec.drills().size());
            assertEquals(3, spec.metrics().size());
            for (var m : spec.metrics()) {
                assertEquals(m.lower(), MetricRanking.lowerIsBetter(m.name()), m.name());
                assertTrue(MetricRanking.compare(m.name(), m.reading(0, 5), m.reading(1, 5)) < 0);
                assertTrue(MetricRanking.compare(m.name(), m.reading(0, 5), m.reading(0, 0)) < 0);
            }
        }
    }

    @Test
    void repeatedImportPreservesRealKarateAndPopulatesEverySportWithIsolatedDashboards() throws Exception {
        assertTrue(context.getBeansOfType(DemoDataSeeder.class).isEmpty(), "Default disabled");
        for (var name : RoleName.values()) {
            if (roles.findByName(name).isEmpty()) {
                Role r = new Role(); r.setName(name); roles.save(r);
            }
        }
        for (var spec : DemoSportCatalog.SPORTS) {
            if (sports.findByNameIgnoreCase(spec.sport()).isEmpty()) {
                Sport s = new Sport(); s.setName(spec.sport()); sports.save(s);
            }
        }
        Role athleteRole = roles.findByName(RoleName.ROLE_ATHLETE).orElseThrow();
        Sport karate = sports.findByNameIgnoreCase("Karate").orElseThrow();
        User real = new User();
        real.setFullName("Existing athlete");
        real.setEmail("existing-athlete@example.invalid");
        String hash = passwords.hashPassword(UUID.randomUUID().toString());
        real.setPasswordHash(hash);
        real.setEnabled(true);
        real.setRoles(Set.of(athleteRole));
        real = users.saveAndFlush(real);
        Athlete original = new Athlete();
        original.setUserId(real.getId()); original.setSportId(karate.getId());
        original.setBio("Existing bio"); original.setExperienceLevel(ExperienceLevel.BEGINNER);
        original = athletes.saveAndFlush(original);
        PerformanceRecord old = new PerformanceRecord();
        old.setAthleteId(original.getId()); old.setSportId(karate.getId());
        old.setMetricName("Kata Technical Score"); old.setMetricValue(new BigDecimal("7.50"));
        old.setUnit("pts"); old.setRecordedAt(LocalDateTime.now().minusDays(3)); old.setNotes("Existing [DEMO] Karate record");
        old = records.saveAndFlush(old);

        DemoDataSeeder importer = new DemoDataSeeder(users, roles, sports, athletes, coaches, links,
            training, records, tournaments, registrations, results, passwords);
        importer.run(new DefaultApplicationArguments());
        em.flush(); em.clear();
        List<Long> before = counts();
        assertEquals(List.of(49L, 37L, 12L, 36L, 288L, 649L, 24L, 72L, 36L), before);
        importer.run(new DefaultApplicationArguments());
        em.flush(); em.clear();
        assertEquals(before, counts());

        User preserved = users.findById(real.getId()).orElseThrow();
        assertTrue(preserved.getEnabled());
        assertEquals(hash, preserved.getPasswordHash());
        Athlete preservedProfile = athletes.findById(original.getId()).orElseThrow();
        assertEquals("Existing bio", preservedProfile.getBio());
        assertEquals(ExperienceLevel.BEGINNER, preservedProfile.getExperienceLevel());
        assertEquals(karate.getId(), preservedProfile.getSportId());
        assertEquals("Existing [DEMO] Karate record", records.findById(old.getId()).orElseThrow().getNotes());
        assertEquals(1, records.findByAthleteIdOrderByRecordedAtDesc(original.getId()).size());
        assertTrue(training.findByAthleteIdOrderBySessionDateDesc(original.getId()).isEmpty());

        for (var spec : DemoSportCatalog.SPORTS) {
            Sport sport = sports.findByNameIgnoreCase(spec.sport()).orElseThrow();
            String prefix = "multisport-v1." + spec.slug() + ".";
            String athleteEmail = prefix + "athlete-1@demo.athleteos.invalid";
            String coachEmail = prefix + "coach@demo.athleteos.invalid";
            User demo = users.findByEmailIgnoreCase(athleteEmail).orElseThrow();
            assertFalse(demo.getEnabled());
            assertFalse(userDetails.loadUserByUsername(athleteEmail).isEnabled());
            assertTrue(demo.getFullName().startsWith("[DEMO]"));
            var dashboard = athleteService.dashboard(athleteEmail);
            assertEquals(sport.getId(), dashboard.profile().sportId());
            assertEquals(8, dashboard.training().size());
            assertEquals(6, dashboard.analytics().completedSessions());
            assertTrue(dashboard.training().stream().allMatch(t -> t.title().startsWith("[DEMO]")));
            assertEquals(18, dashboard.performance().size());
            assertTrue(dashboard.performance().stream().allMatch(r -> sport.getId().equals(r.sportId()) && r.notes().startsWith("[DEMO")));
            assertEquals(3, dashboard.analytics().metrics().size());
            assertEquals(2, dashboard.registrations().size());
            assertEquals(1, dashboard.results().size());
            assertTrue(dashboard.tournaments().stream().allMatch(t -> sport.getId().equals(t.sportId())));
            assertEquals(2, dashboard.tournaments().size());
            var coach = coachService.dashboard(coachEmail);
            assertEquals(3, coach.assignedAthletesCount());
            assertTrue(coach.athletes().stream().allMatch(a -> sport.getId().equals(a.sportId())));
            assertTrue(coach.tournaments().stream().allMatch(t -> sport.getId().equals(t.sportId())));
            var primary = spec.metrics().getFirst();
            var board = leaderboards.build(sport.getId(), null, primary.name());
            assertEquals(3, board.topPerformers().stream().filter(p -> p.athleteName().startsWith("[DEMO]")).count());
            assertEquals(dashboard.profile().id(), board.topPerformers().getFirst().athleteId());
            assertEquals(primary.lower(), board.topPerformers().getFirst().lowerIsBetter());
            assertTrue(board.trainingConsistency().stream().allMatch(p -> sport.getId().equals(p.sportId())));
            assertEquals(3, board.tournamentStandings().size());
            assertTrue(board.tournamentStandings().stream().allMatch(p -> p.sportName().equals(spec.sport())));
        }
        assertEquals(12, adminService.dashboard().athletesBySport().size());
        Sport swimming = sports.findByNameIgnoreCase("Swimming").orElseThrow();
        Sport football = sports.findByNameIgnoreCase("Football").orElseThrow();
        // Mixed units must start independent rankings. Never compare seconds to minutes.
        User swimmer = users.findByEmailIgnoreCase("multisport-v1.swimming.athlete-2@demo.athleteos.invalid").orElseThrow();
        Athlete swimmerProfile = athletes.findByUserId(swimmer.getId()).orElseThrow();
        PerformanceRecord otherUnit = new PerformanceRecord();
        otherUnit.setAthleteId(swimmerProfile.getId());
        otherUnit.setSportId(swimming.getId());
        otherUnit.setMetricName("100m Freestyle Time");
        otherUnit.setMetricValue(new BigDecimal("1.10"));
        otherUnit.setUnit("min");
        otherUnit.setRecordedAt(LocalDateTime.now());
        otherUnit.setNotes("[DEMO] mixed unit regression fixture");
        records.saveAndFlush(otherUnit);
        var grouped = leaderboards.build(swimming.getId(), null, "100m Freestyle Time");
        assertEquals(2, grouped.topPerformers().stream().filter(e -> e.rank() == 1).count());
        assertEquals(3, grouped.topPerformers().stream().filter(e -> e.unit().equals("sec")).count());
        // Actual REST and security filters, using test-only authenticated principals.
        mvc.perform(get("/api/leaderboards").with(user("test-viewer").roles("ATHLETE"))
                .param("sportId", swimming.getId().toString()).param("metric", "100m Freestyle Time"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.topPerformers[0].sportName").value("Swimming"))
            .andExpect(jsonPath("$.topPerformers[0].lowerIsBetter").value(true));
        mvc.perform(get("/api/athlete/dashboard").with(user("multisport-v1.football.athlete-1@demo.athleteos.invalid").roles("ATHLETE")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profile.sportName").value("Football"))
            .andExpect(jsonPath("$.tournaments[0].sportId").value(football.getId().intValue()))
            .andExpect(jsonPath("$.performance.length()").value(18));
        mvc.perform(get("/api/coach/dashboard").with(user("multisport-v1.swimming.coach@demo.athleteos.invalid").roles("COACH")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.profile.sportName").value("Swimming"))
            .andExpect(jsonPath("$.athletes.length()").value(3));
        mvc.perform(get("/api/leaderboards")).andExpect(status().isUnauthorized());
    }

    private List<Long> counts() {
        return List.of(users.count(), athletes.count(), coaches.count(), links.count(), training.count(),
            records.count(), tournaments.count(), registrations.count(), results.count());
    }
}
