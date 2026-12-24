package com.athleteos.config;

import com.athleteos.entity.*;
import com.athleteos.enums.*;
import com.athleteos.repository.*;
import com.athleteos.service.PasswordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Opt-in fictional data only. Never attaches demo data to an existing real user.
 * Stable names/keys, one transaction and ordered sport row locks make repeated starts idempotent.
 */
@Component
@ConditionalOnProperty(name = "athleteos.demo-seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String TAG = "[DEMO]";
    private static final String VERSION = "[DEMO athleteos-multisport-v1]";
    private static final List<String> ATHLETE_NAMES = List.of("Mira Vale", "Arun Finch", "Leena Brook");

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
    private final SecureRandom random = new SecureRandom();

    public DemoDataSeeder(UserRepository users, RoleRepository roles, SportRepository sports,
            AthleteRepository athletes, CoachRepository coaches, CoachAthleteRepository coachAthletes,
            TrainingSessionRepository training, PerformanceRecordRepository records,
            TournamentRepository tournaments, RegistrationRepository registrations,
            ResultRepository results, PasswordService passwords) {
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
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void run(ApplicationArguments args) {
        Role athleteRole = roles.findByName(RoleName.ROLE_ATHLETE).orElseThrow();
        Role coachRole = roles.findByName(RoleName.ROLE_COACH).orElseThrow();
        LocalDate today = LocalDate.now();
        // Lock the same existing sport rows in the same order on every run.
        for (DemoSportCatalog.Spec spec : DemoSportCatalog.SPORTS) {
            Sport sport = sports.lockByName(spec.sport()).orElseThrow(
                () -> new IllegalStateException("Missing existing sport: " + spec.sport()));
            seedSport(spec, sport, athleteRole, coachRole, today);
        }
        log.info("Multi-sport DEMO seed checked {} sports; existing records preserved.", DemoSportCatalog.SPORTS.size());
    }

    private void seedSport(DemoSportCatalog.Spec spec, Sport sport, Role athleteRole, Role coachRole,
                           LocalDate today) {
        User coachUser = ensureUser(spec, "coach", TAG + " Coach Ellis Reed (" + spec.sport() + ")", coachRole);
        Coach coach = coaches.findByUserId(coachUser.getId()).orElseGet(() -> {
            Coach c = new Coach();
            c.setUserId(coachUser.getId());
            c.setSportId(sport.getId());
            c.setExperienceYears(8);
            c.setSpecialization(TAG + " " + spec.specialization());
            c.setBio(VERSION + " Fictional coach; not an actual person.");
            return coaches.save(c);
        });
        requireOwnedProfile(coach.getSportId(), sport.getId(), coach.getBio());
        Tournament completed = ensureTournament(spec, sport, coachUser, today, true);
        Tournament upcoming = ensureTournament(spec, sport, coachUser, today, false);

        for (int i = 0; i < ATHLETE_NAMES.size(); i++) {
            final int index = i;
            User user = ensureUser(spec, "athlete-" + (i + 1),
                TAG + " " + ATHLETE_NAMES.get(i) + " (" + spec.sport() + ")", athleteRole);
            Athlete athlete = athletes.findByUserId(user.getId()).orElseGet(() -> {
                Athlete a = new Athlete();
                a.setUserId(user.getId());
                a.setSportId(sport.getId());
                a.setExperienceLevel(index == 0 ? ExperienceLevel.ADVANCED : ExperienceLevel.INTERMEDIATE);
                a.setBio(VERSION + " Fictional athlete training in " + spec.sport() + ".");
                return athletes.save(a);
            });
            requireOwnedProfile(athlete.getSportId(), sport.getId(), athlete.getBio());
            if (!coachAthletes.existsByCoachIdAndAthleteId(coach.getId(), athlete.getId())) {
                CoachAthlete link = new CoachAthlete();
                link.setCoachId(coach.getId());
                link.setAthleteId(athlete.getId());
                coachAthletes.save(link);
            }
            ensureTraining(spec, athlete, coach, today, i);
            ensureMetrics(spec, athlete, today, i);
            ensureRegistration(completed, athlete, spec.metrics().getFirst(), i, true);
            ensureRegistration(upcoming, athlete, spec.metrics().getFirst(), i, false);
        }
    }

    private User ensureUser(DemoSportCatalog.Spec spec, String key, String name, Role role) {
        String email = "multisport-v1." + spec.slug() + "." + key + "@demo.athleteos.invalid";
        User existing = users.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null) {
            // Refuse to reuse an occupied identity; never disable/update an existing account.
            if (existing.getEnabled() || !name.equals(existing.getFullName())
                    || existing.getRoles().size() != 1
                    || existing.getRoles().stream().noneMatch(r -> r.getName() == role.getName())) {
                throw new IllegalStateException("DEMO identity collision; seed rolled back.");
            }
            return existing;
        }
        User u = new User();
        u.setFullName(name);
        u.setEmail(email);
        byte[] entropy = new byte[30];
        random.nextBytes(entropy);
        u.setPasswordHash(passwords.hashPassword(Base64.getUrlEncoder().withoutPadding().encodeToString(entropy)));
        u.setEnabled(false);
        u.setRoles(new HashSet<>(Set.of(role)));
        return users.saveAndFlush(u);
    }

    private void requireOwnedProfile(Long actualSport, Long expectedSport, String bio) {
        if (!expectedSport.equals(actualSport) || bio == null || !bio.startsWith(VERSION)) {
            throw new IllegalStateException("DEMO profile collision; seed rolled back.");
        }
    }

    private void ensureTraining(DemoSportCatalog.Spec spec, Athlete athlete, Coach coach, LocalDate today, int index) {
        List<TrainingSession> existing = training.findByAthleteIdOrderBySessionDateDesc(athlete.getId());
        for (int i = 0; i < spec.drills().size(); i++) {
            String title = TAG + " " + spec.drills().get(i) + " #" + (i + 1);
            String marker = VERSION + " " + spec.slug() + ":training:" + (i + 1);
            if (existing.stream().anyMatch(t -> title.equals(t.getTitle())
                    || (t.getDescription() != null && t.getDescription().startsWith(marker + " ")))) continue;
            TrainingSession session = new TrainingSession();
            session.setAthleteId(athlete.getId());
            session.setCoachId(coach.getId());
            session.setTitle(title);
            session.setDescription(marker + " " + spec.sport() + " training: " + spec.drills().get(i));
            session.setSessionDate(today.plusDays(i < 6 ? -49 + i * 8L : 3 + (i - 6) * 4L).atTime(17, 30));
            session.setDurationMinutes(45 + (2 - index) * 10 + (i % 3) * 5);
            session.setIntensity(i % 3 == 0 ? Intensity.LOW : i % 3 == 1 ? Intensity.MEDIUM : Intensity.HIGH);
            session.setStatus(i < 6 ? TrainingStatus.COMPLETED : TrainingStatus.SCHEDULED);
            training.save(session);
        }
    }

    private void ensureMetrics(DemoSportCatalog.Spec spec, Athlete athlete, LocalDate today, int index) {
        List<PerformanceRecord> existing = records.findByAthleteIdOrderByRecordedAtDesc(athlete.getId());
        for (DemoSportCatalog.Metric metric : spec.metrics()) {
            for (int i = 0; i < 6; i++) {
                String marker = VERSION + " " + spec.slug() + ":" + metric.name() + ":" + (i + 1);
                if (existing.stream().anyMatch(r -> marker.equals(r.getNotes()))) continue;
                PerformanceRecord record = new PerformanceRecord();
                record.setAthleteId(athlete.getId());
                record.setSportId(athlete.getSportId());
                record.setMetricName(metric.name());
                record.setMetricValue(metric.reading(index, i));
                record.setUnit(metric.unit());
                record.setRecordedAt(today.minusDays(49 - i * 9L).atTime(19, 0));
                record.setNotes(marker);
                records.save(record);
            }
        }
    }

    private Tournament ensureTournament(DemoSportCatalog.Spec spec, Sport sport, User coach, LocalDate today, boolean completed) {
        String name = TAG + " " + spec.sport() + " " + spec.event() + (completed ? " (Results)" : " (Upcoming)");
        Tournament existing = tournaments.findBySportIdOrderByStartDateDesc(sport.getId()).stream()
            .filter(t -> name.equals(t.getName())).findFirst().orElse(null);
        if (existing != null) {
            if (!coach.getId().equals(existing.getCreatedBy()) || existing.getDescription() == null
                    || !existing.getDescription().startsWith(VERSION)) {
                throw new IllegalStateException("DEMO tournament collision; seed rolled back.");
            }
            return existing;
        }
        Tournament t = new Tournament();
        t.setSportId(sport.getId());
        t.setCreatedBy(coach.getId());
        t.setName(name);
        t.setDescription(VERSION + " Fictional event; result metric: " + spec.metrics().getFirst().name()
            + " (" + spec.metrics().getFirst().unit() + ").");
        t.setVenue(TAG + " Example Training Centre");
        t.setStartDate(today.plusDays(completed ? -12 : 21));
        t.setEndDate(t.getStartDate().plusDays(1));
        t.setRegistrationDeadline(t.getStartDate().minusDays(2).atTime(23, 59));
        t.setMaxParticipants(24);
        t.setStatus(completed ? TournamentStatus.COMPLETED : TournamentStatus.UPCOMING);
        return tournaments.save(t);
    }

    private void ensureRegistration(Tournament tournament, Athlete athlete, DemoSportCatalog.Metric metric,
                                    int index, boolean completed) {
        Registration reg = registrations.findByTournamentIdOrderByRegisteredAtAsc(tournament.getId()).stream()
            .filter(r -> athlete.getId().equals(r.getAthleteId())).findFirst().orElseGet(() -> {
                Registration r = new Registration();
                r.setTournamentId(tournament.getId());
                r.setAthleteId(athlete.getId());
                r.setStatus(completed || index == 0 ? RegistrationStatus.APPROVED : RegistrationStatus.PENDING);
                return registrations.save(r);
            });
        if (completed && tournament.getStatus() == TournamentStatus.COMPLETED
                && reg.getStatus() == RegistrationStatus.APPROVED
                && results.findByRegistrationId(reg.getId()).isEmpty()) {
            Result result = new Result();
            result.setRegistrationId(reg.getId());
            result.setScore(metric.reading(index, 4));
            result.setRankingPosition(index + 1);
            result.setRemarks(VERSION + " " + metric.name() + " (" + metric.unit() + "); fictional result.");
            results.save(result);
        }
    }
}
