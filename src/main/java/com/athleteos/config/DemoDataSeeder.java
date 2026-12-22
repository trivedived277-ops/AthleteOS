package com.athleteos.config;

import com.athleteos.entity.Athlete;
import com.athleteos.entity.Coach;
import com.athleteos.entity.CoachAthlete;
import com.athleteos.entity.PerformanceRecord;
import com.athleteos.entity.Registration;
import com.athleteos.entity.Result;
import com.athleteos.entity.Role;
import com.athleteos.entity.Sport;
import com.athleteos.entity.Tournament;
import com.athleteos.entity.TrainingSession;
import com.athleteos.entity.User;
import com.athleteos.enums.AuditOutcome;
import com.athleteos.enums.ExperienceLevel;
import com.athleteos.enums.Intensity;
import com.athleteos.enums.RegistrationStatus;
import com.athleteos.enums.RoleName;
import com.athleteos.enums.TournamentStatus;
import com.athleteos.enums.TrainingStatus;
import com.athleteos.repository.AthleteRepository;
import com.athleteos.repository.CoachAthleteRepository;
import com.athleteos.repository.CoachRepository;
import com.athleteos.repository.PerformanceRecordRepository;
import com.athleteos.repository.RegistrationRepository;
import com.athleteos.repository.ResultRepository;
import com.athleteos.repository.RoleRepository;
import com.athleteos.repository.SportRepository;
import com.athleteos.repository.TournamentRepository;
import com.athleteos.repository.TrainingSessionRepository;
import com.athleteos.repository.UserRepository;
import com.athleteos.service.AuditLogService;
import com.athleteos.service.PasswordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Opt-in, one-time, idempotent demo data importer for launch/internship presentation.
 * Disabled by default; runs ONLY when athleteos.demo-seed.enabled=true (DEMO_SEED_ENABLED=true).
 * Never exposes an HTTP endpoint, never modifies existing credentials or deletes records,
 * and skips any record that already exists.
 */
@Component
@ConditionalOnProperty(name = "athleteos.demo-seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String DEMO_TAG = "[DEMO]";
    private static final String VED_DEFAULT_BIO =
        "Intermediate Karate practitioner focused on technical Kata precision, explosive Kumite timing, "
            + "and structured strength-conditioning cycles. [DEMO profile summary]";

    private final UserRepository users;
    private final RoleRepository roles;
    private final SportRepository sports;
    private final AthleteRepository athletes;
    private final CoachRepository coaches;
    private final CoachAthleteRepository coachAthletes;
    private final TrainingSessionRepository training;
    private final PerformanceRecordRepository records;
    private final TournamentRepository tournaments;
    private final RegistrationRepository registrations;
    private final ResultRepository results;
    private final PasswordService passwords;
    private final AuditLogService auditLogs;
    private final String targetEmail;
    private final SecureRandom random = new SecureRandom();

    public DemoDataSeeder(
            UserRepository users,
            RoleRepository roles,
            SportRepository sports,
            AthleteRepository athletes,
            CoachRepository coaches,
            CoachAthleteRepository coachAthletes,
            TrainingSessionRepository training,
            PerformanceRecordRepository records,
            TournamentRepository tournaments,
            RegistrationRepository registrations,
            ResultRepository results,
            PasswordService passwords,
            AuditLogService auditLogs,
            @Value("${athleteos.demo-seed.target-email:}") String targetEmail) {
        this.users = users;
        this.roles = roles;
        this.sports = sports;
        this.athletes = athletes;
        this.coaches = coaches;
        this.coachAthletes = coachAthletes;
        this.training = training;
        this.records = records;
        this.tournaments = tournaments;
        this.registrations = registrations;
        this.results = results;
        this.passwords = passwords;
        this.auditLogs = auditLogs;
        this.targetEmail = targetEmail == null ? "" : targetEmail.strip();
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        log.info("DEMO_SEED_ENABLED=true — starting idempotent demo data import.");

        Sport karate = sports.findByNameIgnoreCase("Karate")
            .orElseThrow(() -> new IllegalStateException("Karate sport not found in database."));

        Role athleteRole = roles.findByName(RoleName.ROLE_ATHLETE)
            .orElseThrow(() -> new IllegalStateException("ROLE_ATHLETE missing."));
        Role coachRole = roles.findByName(RoleName.ROLE_COACH)
            .orElseThrow(() -> new IllegalStateException("ROLE_COACH missing."));

        Optional<User> vedOpt = findTargetAthleteUser();
        if (vedOpt.isEmpty()) {
            log.warn("Demo importer skipped: target athlete account (Ved Trivedi) not found. No changes made.");
            return;
        }
        User vedUser = vedOpt.get();
        Athlete vedAthlete = athletes.findByUserId(vedUser.getId()).orElseGet(() -> {
            Athlete a = new Athlete();
            a.setUserId(vedUser.getId());
            a.setSportId(karate.getId());
            a.setExperienceLevel(ExperienceLevel.INTERMEDIATE);
            a.setBio(VED_DEFAULT_BIO);
            return athletes.save(a);
        });

        // Update bio/level safely only without overwriting a custom user bio
        if (vedAthlete.getBio() == null || vedAthlete.getBio().isBlank()) {
            vedAthlete.setBio(VED_DEFAULT_BIO);
        }
        if (vedAthlete.getExperienceLevel() == ExperienceLevel.BEGINNER) {
            vedAthlete.setExperienceLevel(ExperienceLevel.INTERMEDIATE);
        }
        athletes.save(vedAthlete);

        // Fictional demo coach (disabled account, random secret hash — cannot log in)
        User demoCoachUser = ensureDemoUser(
            "Sensei Vikram Rao [DEMO]", "vikram.rao@demo.athleteos.invalid", coachRole);
        Coach demoCoach = coaches.findByUserId(demoCoachUser.getId()).orElseGet(() -> {
            Coach c = new Coach();
            c.setUserId(demoCoachUser.getId());
            c.setSportId(karate.getId());
            c.setExperienceYears(14);
            c.setSpecialization("Shotokan Kata & Kumite Strategy");
            c.setBio("[DEMO] Fictional head Karate coach for demonstration data.");
            return coaches.save(c);
        });
        ensureCoachAssignment(demoCoach.getId(), vedAthlete.getId());

        // Fictional demo peer athletes for realistic leaderboards (disabled accounts)
        List<DemoPeerSpec> peerSpecs = List.of(
            new DemoPeerSpec("Rohan Mehta [DEMO]", "rohan.mehta@demo.athleteos.invalid", ExperienceLevel.ADVANCED),
            new DemoPeerSpec("Kenji Sato [DEMO]", "kenji.sato@demo.athleteos.invalid", ExperienceLevel.INTERMEDIATE),
            new DemoPeerSpec("Aarav Nair [DEMO]", "aarav.nair@demo.athleteos.invalid", ExperienceLevel.INTERMEDIATE),
            new DemoPeerSpec("Priya Verma [DEMO]", "priya.verma@demo.athleteos.invalid", ExperienceLevel.ADVANCED)
        );

        Map<String, Athlete> peerMap = new HashMap<>();
        for (DemoPeerSpec spec : peerSpecs) {
            User u = ensureDemoUser(spec.fullName(), spec.email(), athleteRole);
            Athlete a = athletes.findByUserId(u.getId()).orElseGet(() -> {
                Athlete created = new Athlete();
                created.setUserId(u.getId());
                created.setSportId(karate.getId());
                created.setExperienceLevel(spec.level());
                created.setBio("[DEMO] Fictional peer athlete for leaderboard demonstration.");
                return athletes.save(created);
            });
            ensureCoachAssignment(demoCoach.getId(), a.getId());
            peerMap.put(spec.email(), a);
        }

        // 1. Seed 24 training sessions for Ved (18 COMPLETED across past 8 weeks, 6 SCHEDULED upcoming)
        int sessionsAdded = seedVedTrainingSessions(vedAthlete.getId(), demoCoach.getId());

        // 2. Seed 30 performance records for Ved (5 metrics x 6 readings showing gradual improvement)
        int metricsAdded = seedVedPerformanceRecords(vedAthlete.getId(), karate.getId());

        // 3. Seed lightweight peer training & performance for rich leaderboards
        int peerItemsAdded = seedPeerLeaderboardData(peerMap, karate.getId(), demoCoach.getId());

        // 4. Seed 5 realistic Karate tournaments + 3 registrations for Ved + demo podium results
        int[] tournamentStats = seedTournamentsAndResults(
            karate.getId(), demoCoachUser.getId(), vedAthlete.getId(), peerMap);

        auditLogs.record(
            vedUser.getId(),
            "DEMO_DATA_IMPORT",
            "ATHLETE",
            vedAthlete.getId(),
            AuditOutcome.SUCCESS
        );

        log.info(
            "Demo import complete — vedSessionsAdded={}, vedMetricsAdded={}, peerItemsAdded={}, "
                + "tournamentsAdded={}, registrationsAdded={}, resultsAdded={}",
            sessionsAdded, metricsAdded, peerItemsAdded,
            tournamentStats[0], tournamentStats[1], tournamentStats[2]
        );
    }

    private Optional<User> findTargetAthleteUser() {
        if (!targetEmail.isBlank()) {
            return users.findByEmailIgnoreCase(targetEmail);
        }
        return users.findAll().stream()
            .filter(u -> u.getFullName() != null
                && u.getFullName().strip().equalsIgnoreCase("Ved Trivedi"))
            .findFirst();
    }

    private User ensureDemoUser(String fullName, String email, Role role) {
        return users.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User();
            u.setFullName(fullName);
            u.setEmail(email);
            // Random unguessable password + disabled=true prevents login on demo peer records
            byte[] entropy = new byte[30];
            random.nextBytes(entropy);
            String unguessable = Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
            u.setPasswordHash(passwords.hashPassword(unguessable));
            u.setEnabled(false);
            u.setRoles(new HashSet<>(Set.of(role)));
            return users.saveAndFlush(u);
        });
    }

    private void ensureCoachAssignment(Long coachId, Long athleteId) {
        if (!coachAthletes.existsByCoachIdAndAthleteId(coachId, athleteId)) {
            CoachAthlete link = new CoachAthlete();
            link.setCoachId(coachId);
            link.setAthleteId(athleteId);
            coachAthletes.save(link);
        }
    }

    private int seedVedTrainingSessions(Long athleteId, Long coachId) {
        LocalDate today = LocalDate.now();
        List<SessionSpec> specs = List.of(
            // Past 8 weeks — 18 COMPLETED sessions (varied Kata, Kumite, endurance, agility, flexibility, strength)
            new SessionSpec(today.minusDays(54), 18, 0, "Heian & Bassai Dai Kata Foundations", "Stance stability and hip rotation drills. " + DEMO_TAG, 60, Intensity.MEDIUM, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(50), 17, 30, "Aerobic Base & Endurance Intervals", "5km tempo run plus jump-rope conditioning. " + DEMO_TAG, 50, Intensity.LOW, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(46), 18, 0, "Kumite Footwork & Distance Control", "Partner sparring entries and rapid retreat angles. " + DEMO_TAG, 75, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(43), 7, 30, "Mobility & Dynamic Flexibility Flow", "Hip openers, high-kick chambering, hamstring recovery. " + DEMO_TAG, 45, Intensity.LOW, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(39), 18, 30, "Explosive Strength & Core Conditioning", "Plyometric push-ups, goblet squats, rotational core work. " + DEMO_TAG, 65, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(35), 18, 0, "Kanku Dai Technical Kata Polish", "Tempo contrast, kime focus, breathing control. " + DEMO_TAG, 70, Intensity.MEDIUM, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(32), 17, 0, "Agility Ladder & Reaction Sprints", "Multi-directional footwork and audio-cue strikes. " + DEMO_TAG, 55, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(28), 18, 0, "Kumite Counter-Attack Combinations", "De-ai counters, gyaku-zuki timing under pressure. " + DEMO_TAG, 80, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(25), 7, 30, "Active Recovery & Hip Flexibility", "Static stretching, breathwork, joint decompression. " + DEMO_TAG, 40, Intensity.LOW, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(22), 18, 30, "Strength Block — Power & Balance", "Single-leg RDLs, medicine ball slams, plank holds. " + DEMO_TAG, 65, Intensity.MEDIUM, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(19), 18, 0, "High-Output Endurance Circuit", "EMOM burpees, shadow kumite rounds, core finishers. " + DEMO_TAG, 60, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(16), 18, 0, "Empi & Jion Kata Sequencing", "Transition speed and crisp direction shifts. " + DEMO_TAG, 75, Intensity.MEDIUM, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(13), 17, 30, "Kumite Ring Strategy & Scoring", "3-round tactical bouts simulating tournament clock. " + DEMO_TAG, 90, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(10), 18, 0, "Agility Cone Drills & Kick Accuracy", "Lateral shuffle bursts into target mawashi-geri. " + DEMO_TAG, 55, Intensity.MEDIUM, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(8), 7, 30, "Flexibility & Kick Range Calibration", "Pigeon holds, PNF adductor work, balance holds. " + DEMO_TAG, 45, Intensity.LOW, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(5), 18, 0, "Peak Strength & Speed Power", "Weighted lunges, clap push-ups, fast twitch combos. " + DEMO_TAG, 70, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(3), 18, 0, "Competition Kata Dress Rehearsal", "Full-intensity judged runs with video review notes. " + DEMO_TAG, 85, Intensity.HIGH, TrainingStatus.COMPLETED),
            new SessionSpec(today.minusDays(1), 17, 30, "Pre-Event Endurance & Tactical Sparring", "Paced rounds keeping heart rate in competition zone. " + DEMO_TAG, 65, Intensity.MEDIUM, TrainingStatus.COMPLETED),

            // Upcoming 6 SCHEDULED sessions
            new SessionSpec(today.plusDays(1), 18, 0, "Sharp Kata Timing & Kime Session", "Refining final-sequence power ahead of tournament. " + DEMO_TAG, 60, Intensity.MEDIUM, TrainingStatus.SCHEDULED),
            new SessionSpec(today.plusDays(3), 17, 30, "Kumite Speed Reaction Sparring", "Short explosive exchanges with partner rotations. " + DEMO_TAG, 70, Intensity.HIGH, TrainingStatus.SCHEDULED),
            new SessionSpec(today.plusDays(5), 7, 30, "Endurance Taper Run & Mobility", "Moderate aerobic flush with shoulder/hip mobility. " + DEMO_TAG, 45, Intensity.LOW, TrainingStatus.SCHEDULED),
            new SessionSpec(today.plusDays(7), 18, 30, "Agility & First-Step Burst Lab", "Reaction lights, pivot exits, rapid stance resets. " + DEMO_TAG, 50, Intensity.HIGH, TrainingStatus.SCHEDULED),
            new SessionSpec(today.plusDays(9), 18, 0, "Strength Maintenance & Core Stability", "Moderate load compound lifts and isometric core. " + DEMO_TAG, 55, Intensity.MEDIUM, TrainingStatus.SCHEDULED),
            new SessionSpec(today.plusDays(11), 8, 0, "Full-Body Flexibility & Recovery", "Guided decompression and breathing preparation. " + DEMO_TAG, 45, Intensity.LOW, TrainingStatus.SCHEDULED)
        );

        List<TrainingSession> existing = training.findByAthleteIdOrderBySessionDateDesc(athleteId);
        int added = 0;
        for (SessionSpec s : specs) {
            LocalDateTime dt = LocalDateTime.of(s.date(), LocalTime.of(s.hour(), s.minute()));
            boolean exists = existing.stream().anyMatch(e ->
                e.getTitle().equalsIgnoreCase(s.title())
                    && e.getDescription() != null && e.getDescription().contains(DEMO_TAG));
            if (exists) continue;

            TrainingSession ts = new TrainingSession();
            ts.setAthleteId(athleteId);
            ts.setCoachId(coachId);
            ts.setTitle(s.title());
            ts.setDescription(s.description());
            ts.setSessionDate(dt);
            ts.setDurationMinutes(s.minutes());
            ts.setIntensity(s.intensity());
            ts.setStatus(s.status());
            training.save(ts);
            added++;
        }
        return added;
    }

    private int seedVedPerformanceRecords(Long athleteId, Long sportId) {
        LocalDate today = LocalDate.now();
        int[] daysAgo = {52, 42, 32, 22, 12, 2};

        List<MetricSeriesSpec> series = List.of(
            new MetricSeriesSpec("Kata Technical Score", "pts",
                new String[]{"7.40", "7.75", "8.05", "8.30", "8.65", "8.90"},
                "Form & kime evaluation"),
            new MetricSeriesSpec("Kumite Reaction Time", "ms",
                new String[]{"268", "256", "244", "233", "221", "212"},
                "Audio/visual strike cue (lower is faster)"),
            new MetricSeriesSpec("5km Endurance Pace", "min/km",
                new String[]{"5.18", "5.04", "4.91", "4.78", "4.65", "4.52"},
                "Steady aerobic tempo test"),
            new MetricSeriesSpec("Agility T-Test", "sec",
                new String[]{"10.80", "10.55", "10.30", "10.10", "9.88", "9.70"},
                "Lateral footwork cone course"),
            new MetricSeriesSpec("Core Plank Hold", "sec",
                new String[]{"115", "130", "145", "160", "174", "185"},
                "Isometric core endurance benchmark")
        );

        List<PerformanceRecord> existing = records.findByAthleteIdOrderByRecordedAtDesc(athleteId);
        int added = 0;
        for (MetricSeriesSpec spec : series) {
            for (int i = 0; i < daysAgo.length; i++) {
                LocalDateTime at = LocalDateTime.of(today.minusDays(daysAgo[i]), LocalTime.of(19, 0));
                BigDecimal val = new BigDecimal(spec.values()[i]);
                boolean exists = existing.stream().anyMatch(e ->
                    e.getMetricName().equalsIgnoreCase(spec.name())
                        && e.getNotes() != null && e.getNotes().contains(DEMO_TAG)
                        && e.getMetricValue() != null && e.getMetricValue().compareTo(val) == 0);
                if (exists) continue;

                PerformanceRecord pr = new PerformanceRecord();
                pr.setAthleteId(athleteId);
                pr.setSportId(sportId);
                pr.setMetricName(spec.name());
                pr.setMetricValue(val);
                pr.setUnit(spec.unit());
                pr.setRecordedAt(at);
                pr.setNotes(spec.notePrefix() + " " + DEMO_TAG);
                records.save(pr);
                added++;
            }
        }
        return added;
    }

    private int seedPeerLeaderboardData(Map<String, Athlete> peers, Long karateId, Long coachId) {
        LocalDate today = LocalDate.now();
        int added = 0;

        Map<String, String[]> kataScores = Map.of(
            "rohan.mehta@demo.athleteos.invalid", new String[]{"9.10", "8"},
            "kenji.sato@demo.athleteos.invalid", new String[]{"8.75", "6"},
            "aarav.nair@demo.athleteos.invalid", new String[]{"8.45", "5"},
            "priya.verma@demo.athleteos.invalid", new String[]{"9.05", "7"}
        );

        for (Map.Entry<String, Athlete> entry : peers.entrySet()) {
            Athlete peer = entry.getValue();
            String[] meta = kataScores.get(entry.getKey());
            BigDecimal score = new BigDecimal(meta[0]);
            int sessionsCount = Integer.parseInt(meta[1]);

            LocalDateTime metricTime = LocalDateTime.of(today.minusDays(3), LocalTime.of(18, 0));
            boolean hasMetric = records.findByAthleteIdOrderByRecordedAtDesc(peer.getId()).stream()
                .anyMatch(r -> r.getMetricName().equalsIgnoreCase("Kata Technical Score")
                    && r.getNotes() != null && r.getNotes().contains(DEMO_TAG));
            if (!hasMetric) {
                PerformanceRecord r = new PerformanceRecord();
                r.setAthleteId(peer.getId());
                r.setSportId(karateId);
                r.setMetricName("Kata Technical Score");
                r.setMetricValue(score);
                r.setUnit("pts");
                r.setRecordedAt(metricTime);
                r.setNotes("Benchmark score " + DEMO_TAG);
                records.save(r);
                added++;
            }

            List<TrainingSession> existingSessions = training.findByAthleteIdOrderBySessionDateDesc(peer.getId());
            for (int i = 1; i <= sessionsCount; i++) {
                String title = "Squad Karate Session #" + i;
                LocalDateTime dt = LocalDateTime.of(today.minusDays(i * 4L), LocalTime.of(18, 0));
                boolean exists = existingSessions.stream().anyMatch(s -> s.getTitle().equals(title));
                if (!exists) {
                    TrainingSession ts = new TrainingSession();
                    ts.setAthleteId(peer.getId());
                    ts.setCoachId(coachId);
                    ts.setTitle(title);
                    ts.setDescription("Peer consistency session " + DEMO_TAG);
                    ts.setSessionDate(dt);
                    ts.setDurationMinutes(65 + (i % 3) * 15);
                    ts.setIntensity(i % 2 == 0 ? Intensity.HIGH : Intensity.MEDIUM);
                    ts.setStatus(TrainingStatus.COMPLETED);
                    training.save(ts);
                    added++;
                }
            }
        }
        return added;
    }

    private int[] seedTournamentsAndResults(
            Long karateId, Long creatorId, Long vedAthleteId, Map<String, Athlete> peers) {
        LocalDate today = LocalDate.now();
        int tournamentsAdded = 0;
        int regsAdded = 0;
        int resultsAdded = 0;

        List<TournamentSpec> specs = List.of(
            new TournamentSpec("Winter Inter-Dojo Karate Open", "Regional full-contact Kumite & Kata open championship. " + DEMO_TAG,
                "Ahmedabad Indoor Arena", today.minusDays(34), today.minusDays(32), 24, TournamentStatus.COMPLETED),
            new TournamentSpec("Western Zone Kata Invitational", "Precision Kata bracket featuring senior & intermediate pools. " + DEMO_TAG,
                "Mumbai Sports Complex", today.minusDays(14), today.minusDays(13), 32, TournamentStatus.COMPLETED),
            new TournamentSpec("National Collegiate Kumite Cup", "University-level point-sparring championship. " + DEMO_TAG,
                "Pune Athletics Hall", today.plusDays(18), today.plusDays(20), 40, TournamentStatus.UPCOMING),
            new TournamentSpec("Spring Black Belt Qualifier", "Grading & tactical sparring qualifier for advanced tiers. " + DEMO_TAG,
                "Surat Martial Arts Center", today.plusDays(38), today.plusDays(39), 28, TournamentStatus.UPCOMING),
            new TournamentSpec("All-India Martial Arts Classic", "Annual multi-dojo Kata and Kumite showcase. " + DEMO_TAG,
                "Bengaluru Arena", today.plusDays(62), today.plusDays(64), 64, TournamentStatus.UPCOMING)
        );

        Map<String, Tournament> tMap = new HashMap<>();
        List<Tournament> existingAll = tournaments.findBySportIdOrderByStartDateDesc(karateId);
        for (TournamentSpec s : specs) {
            Tournament t = existingAll.stream()
                .filter(e -> e.getName().equalsIgnoreCase(s.name()))
                .findFirst()
                .orElse(null);
            if (t == null) {
                t = new Tournament();
                t.setSportId(karateId);
                t.setCreatedBy(creatorId);
                t.setName(s.name());
                t.setDescription(s.description());
                t.setVenue(s.venue());
                t.setStartDate(s.start());
                t.setEndDate(s.end());
                t.setRegistrationDeadline(LocalDateTime.of(s.start().minusDays(2), LocalTime.of(23, 59)));
                t.setMaxParticipants(s.maxParticipants());
                t.setStatus(s.status());
                t = tournaments.save(t);
                tournamentsAdded++;
            }
            tMap.put(s.name(), t);
        }

        Athlete rohan = peers.get("rohan.mehta@demo.athleteos.invalid");
        Athlete kenji = peers.get("kenji.sato@demo.athleteos.invalid");
        Athlete aarav = peers.get("aarav.nair@demo.athleteos.invalid");
        Athlete priya = peers.get("priya.verma@demo.athleteos.invalid");

        // Tournament 1 (COMPLETED): Winter Inter-Dojo Karate Open — Ved #2
        Tournament t1 = tMap.get("Winter Inter-Dojo Karate Open");
        int[] r1 = ensureRegAndResult(t1.getId(), rohan.getId(), RegistrationStatus.APPROVED, "94.20", 1, "Gold — Dominant final round " + DEMO_TAG);
        int[] r2 = ensureRegAndResult(t1.getId(), vedAthleteId, RegistrationStatus.APPROVED, "91.40", 2, "Silver — Clean Bassai Dai execution " + DEMO_TAG);
        int[] r3 = ensureRegAndResult(t1.getId(), priya.getId(), RegistrationStatus.APPROVED, "89.80", 3, "Bronze — Strong timing & poise " + DEMO_TAG);
        int[] r4 = ensureRegAndResult(t1.getId(), kenji.getId(), RegistrationStatus.APPROVED, "86.50", 4, "Finalist " + DEMO_TAG);

        // Tournament 2 (COMPLETED): Western Zone Kata Invitational — Ved #1
        Tournament t2 = tMap.get("Western Zone Kata Invitational");
        int[] r5 = ensureRegAndResult(t2.getId(), vedAthleteId, RegistrationStatus.APPROVED, "93.80", 1, "Gold — Highest technical Kata score " + DEMO_TAG);
        int[] r6 = ensureRegAndResult(t2.getId(), priya.getId(), RegistrationStatus.APPROVED, "92.10", 2, "Silver — Crisp transitions " + DEMO_TAG);
        int[] r7 = ensureRegAndResult(t2.getId(), aarav.getId(), RegistrationStatus.APPROVED, "88.90", 3, "Bronze — Solid stance stability " + DEMO_TAG);
        int[] r8 = ensureRegAndResult(t2.getId(), rohan.getId(), RegistrationStatus.APPROVED, "87.40", 4, "Finalist " + DEMO_TAG);

        // Tournament 3 (UPCOMING): Ved's 3rd registration (PENDING) + 2 peers
        Tournament t3 = tMap.get("National Collegiate Kumite Cup");
        int[] r9 = ensureRegAndResult(t3.getId(), vedAthleteId, RegistrationStatus.PENDING, null, null, null);
        int[] r10 = ensureRegAndResult(t3.getId(), kenji.getId(), RegistrationStatus.APPROVED, null, null, null);
        int[] r11 = ensureRegAndResult(t3.getId(), aarav.getId(), RegistrationStatus.PENDING, null, null, null);

        for (int[] pair : List.of(r1, r2, r3, r4, r5, r6, r7, r8, r9, r10, r11)) {
            regsAdded += pair[0];
            resultsAdded += pair[1];
        }

        return new int[]{tournamentsAdded, regsAdded, resultsAdded};
    }

    private int[] ensureRegAndResult(
            Long tournamentId, Long athleteId, RegistrationStatus status,
            String score, Integer rank, String remarks) {
        int regAdded = 0;
        int resAdded = 0;

        Registration reg = registrations.findByTournamentIdOrderByRegisteredAtAsc(tournamentId).stream()
            .filter(r -> r.getAthleteId().equals(athleteId))
            .findFirst()
            .orElse(null);

        if (reg == null) {
            reg = new Registration();
            reg.setTournamentId(tournamentId);
            reg.setAthleteId(athleteId);
            reg.setStatus(status);
            reg = registrations.save(reg);
            regAdded = 1;
        }

        if (score != null && results.findByRegistrationId(reg.getId()).isEmpty()) {
            Result res = new Result();
            res.setRegistrationId(reg.getId());
            res.setScore(new BigDecimal(score));
            res.setRankingPosition(rank);
            res.setRemarks(remarks);
            results.save(res);
            resAdded = 1;
        }

        return new int[]{regAdded, resAdded};
    }

    private record DemoPeerSpec(String fullName, String email, ExperienceLevel level) {}
    private record SessionSpec(LocalDate date, int hour, int minute, String title, String description,
                               int minutes, Intensity intensity, TrainingStatus status) {}
    private record MetricSeriesSpec(String name, String unit, String[] values, String notePrefix) {}
    private record TournamentSpec(String name, String description, String venue, LocalDate start,
                                  LocalDate end, int maxParticipants, TournamentStatus status) {}
}
