# AthleteOS — Full-Stack Sports Performance Platform

**Java Internship Capstone Project** — Prepared for submission to **Codomax Digital Solutions**.

AthleteOS is a secure, full-stack sports performance, training, analytics, tournament, and leaderboard platform built with **Java 25**, **Spring Boot 4.2.1**, **Spring Security 7.2.1**, **Spring Data JPA**, **Flyway 12**, and **MySQL 8**.

- **Live URL**: `https://<your-app>.up.railway.app` *(update after Railway deploy)*
- **Health Check**: `https://<your-app>.up.railway.app/actuator/health`
- **Walkthrough Script**: [WALKTHROUGH.md](WALKTHROUGH.md)

---

## Core Features

| Role | Capabilities |
|---|---|
| **Athlete** | Self-registration, KPI overview, animated 8-week training load & intensity charts, metric progression analytics, training CRUD/complete/cancel, performance journal, tournament registration/withdrawal, official results, profile & password security |
| **Coach** | Roster dashboard, athlete detail modal with analytics, assign/complete/cancel training sessions, record performance metrics, create/edit tournaments, approve/reject registrations with capacity checks, publish official results |
| **Admin** | Command-center KPIs, role/sport distributions, provision Coach/Admin/Athlete accounts, enable/disable accounts (self-disable blocked), coach-athlete assignments, sports CRUD, tournament oversight, filterable security audit logs |
| **Shared** | Global Leaderboards (tournament standings, top metric performers, training consistency), tournament detail modals, responsive Obsidian & Champagne Gold UI (`#0B0D10`, `#1B1E24`, `#262A32`, `#F4F2ED`, `#C5A059`) |

---

## Security & Engineering Highlights

- **Adaptive Password Hashing**: `{bcrypt}` via `PasswordEncoderFactories.createDelegatingPasswordEncoder()` (12–64 chars, ≤72 UTF-8 bytes)
- **Session & CSRF Protection**: `HttpOnly`, `SameSite=Lax`, production `Secure` cookie (`COOKIE_SECURE=true`), `changeSessionId()` fixation protection, and `CookieCsrfTokenRepository` (`X-XSRF-TOKEN`)
- **Rate Limiting**: Sliding-window filter (`AuthRateLimitFilter`) limits `POST /api/auth/login` and `POST /api/auth/register` to 30 req/min/IP (`429`)
- **Strict RBAC**: `/api/athlete/**` (`ATHLETE`), `/api/coach/**` (`COACH`/`ADMIN`), `/api/admin/**` (`ADMIN`), authenticated shared routes, minimal public surface
- **Headers & CSP**: `script-src 'self'`, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy`, `Permissions-Policy`
- **Concurrency Safety**: Pessimistic row lock (`PESSIMISTIC_WRITE`) on tournament registration capacity checks
- **Zero Hardcoded Secrets**: All credentials, ports, proxy headers, and Flyway flags come from environment variables
- **Zero Schema Drift**: Hibernate uses `ddl-auto=validate` against the unchanged [V1__initial_schema.sql](src/main/resources/db/migration/V1__initial_schema.sql)
- **Safe Frontend**: Zero `innerHTML` sinks, zero inline scripts/handlers, pure SVG charts with `prefers-reduced-motion` support and keyboard-accessible navigation

---

## Verification Results

- **Unit & Security Slice Tests** (`./mvnw test`): **19 run, 0 failures, 0 errors, 1 skipped**
  - `SecurityAndApiSliceTest` (7/7): security headers, CSRF bootstrap, `401` unauthenticated, `403` missing CSRF, validation `400`, registration `201`, Athlete/Coach/Admin RBAC boundaries
  - `AuthRateLimitFilterTest` (2/2): normal traffic allowed, burst throttled with `429`
  - `AnalyticsServiceTest` (2/2): weekly buckets, completion rate, intensity mix, metric deltas
  - `PasswordServiceTest` (3/3): bcrypt hash/verify, length & byte-limit guards
  - `TournamentServiceTest` (4/4): date/deadline invariants, standings sorting
  - `AthleteOsApplicationTests` (1 skipped unless `DB_URL` is configured)
- **Packaged JAR**: `target/athleteos-0.0.1-SNAPSHOT.jar` built cleanly with Java 25 target
- **Database Migration**: `V1__initial_schema.sql` preserved unchanged

---

## Deploy to Railway (Recommended — ~5 Minutes)

### 1. Push This Repository to GitHub
Create a new **empty** repository on GitHub (e.g., `athleteos`), then run:

```powershell
cd "C:\Java-Learning\Module 6\athleteos"
git remote add origin https://github.com/<your-username>/athleteos.git
git branch -M main
git push -u origin main
```

*(`.gitignore` excludes all `.log`, `.zip`, local verification reports, and `.env` files so no secrets or temp artifacts are uploaded.)*

### 2. Create Railway Project + MySQL Database
1. Sign in to [Railway](https://railway.com) with GitHub.
2. Click **New Project** → **Deploy from GitHub repo** → select `athleteos`.
3. In the same project, click **+ New** → **Database** → **Add MySQL**.

### 3. Configure Environment Variables (AthleteOS Service → Variables)
Add these exact variables (using Railway variable references for your MySQL service):

| Variable | Value |
|---|---|
| `MYSQLHOST` | `${{MySQL.MYSQLHOST}}` |
| `MYSQLPORT` | `${{MySQL.MYSQLPORT}}` |
| `MYSQLDATABASE` | `${{MySQL.MYSQLDATABASE}}` |
| `MYSQLUSER` | `${{MySQL.MYSQLUSER}}` |
| `MYSQLPASSWORD` | `${{MySQL.MYSQLPASSWORD}}` |
| `FLYWAY_ENABLED` | `true` |
| `COOKIE_SECURE` | `true` |
| `FORWARD_HEADERS_STRATEGY` | `framework` |

*(Railway injects `PORT` automatically and builds via [Dockerfile](Dockerfile) + [railway.json](railway.json) with `/actuator/health` probes. `FLYWAY_ENABLED=true` initializes the fresh cloud MySQL database using the existing unchanged `V1__initial_schema.sql` and validates it on every restart.)*

### 4. Generate Public Domain & Verify
1. In the **AthleteOS** service → **Settings** → **Networking** → click **Generate Domain**.
2. Open `https://<your-domain>/actuator/health` → confirm `{"status":"UP"}`.
3. Open `https://<your-domain>/` → register an athlete account, sign in, and verify dashboard, training, analytics, tournaments, and leaderboards.
4. *(Optional)* To provision your first Admin account on cloud MySQL, connect via Railway MySQL Query tab and insert a user with a `{bcrypt}` hash generated via `BCryptPasswordEncoder` (never commit plaintext admin passwords).

---

## Local Development (Preserved Unchanged)

Your local MySQL 8.4 database (`athleteos_db`) and scripts remain intact:

```powershell
cd "C:\Java-Learning\Module 6\athleteos"
powershell -NoProfile -ExecutionPolicy Bypass -File .\Start-AthleteOS.ps1
```

See [.env.example](.env.example) for all supported local and cloud environment variables.

### Running Tests Locally
```powershell
# Unit & security slice tests (no DB required)
.\mvnw.cmd test

# Full context-load test against MySQL (set DB_URL, DB_USERNAME, DB_PASSWORD in env first)
.\mvnw.cmd test
```

---

## Repository Deployment Files

- [Dockerfile](Dockerfile) — Multi-stage Eclipse Temurin 25 JDK build → slim non-root JRE runtime container
- [railway.json](railway.json) — Railway builder, `/actuator/health` check, and restart policy
- [.dockerignore](.dockerignore) — Excludes logs, archives, scripts, and secrets from container image
- [.gitignore](.gitignore) — Excludes logs, archives, local debug outputs, and `.env*` from Git
- [.env.example](.env.example) — Safe environment variable reference template
- [WALKTHROUGH.md](WALKTHROUGH.md) — Short internship presentation script

## Multi-sport DEMO dataset (opt-in only)

The importer now covers the 12 sports already in V1, without adding or changing any migration.
It **never targets an existing athlete**: the former `DEMO_SEED_TARGET_EMAIL` is ignored.
Existing Karate records and accounts are untouched, including legacy demo records.

For each sport in a disposable staging database, the importer creates one fictional coach,
three fictional athletes, three coach assignments, 24 training sessions (18 completed,
6 scheduled), 54 metric readings (three series per athlete), one completed and one
upcoming event, six registrations and three completed results. Across 12 sports:
12 coaches, 36 athletes, 288 sessions, 648 readings, 24 events, 72 registrations,
36 results. Leaderboards are computed from the existing records, not separately stored.

All accounts use a reserved `@demo.athleteos.invalid` namespace, a randomly generated
hashed secret and disabled login. Display names, profile bios, session titles,
metric notes, tournament names and result remarks identify fictional data as DEMO;
assignments and registrations inherit the labels from their linked records.
No real names, credentials or production data are required.

The seed flag remains **false** by default. Only enable `DEMO_SEED_ENABLED=true`
on a deliberately isolated staging database; leave it false in production.
The importer runs transactionally, locks existing sport rows, uses stable keys and
does not refresh or overwrite existing fixture dates/values. A collision with an
unexpected account/profile/tournament rolls back the import rather than reusing it.
Dates are relative to the first seed, not shifted on subsequent starts.

Timed races, reaction time, agility, pace, bowling economy and unforced errors rank
lowest-first; strength, jump distance, points, accuracy and other known
higher-is-better metrics rank highest-first. Unknown free-form metrics retain the
higher-is-better default; ranks are grouped by sport and unit to avoid comparing
incompatible measurements. Tournament positions come from the stored official
ranking positions. Dashboard charts identify best minimum or maximum accordingly.

Run `mvn test` with Java 25. The multi-sport integration test uses a dedicated
in-memory H2 database (MySQL compatibility mode, no production credentials).
The existing MySQL context test runs only when DB_URL is supplied; use a disposable
MySQL database for that check, never production. No production deployment or seed
activation is part of the multi-sport change.

The PR verification workflow also launches a disposable MySQL 8.4 instance on
the CI runner with generated, masked passwords and the original Flyway V1
migration. It exercises the same fixture/REST assertions against MySQL and
the original context test, then removes the temporary container. No production
connection details are used.
