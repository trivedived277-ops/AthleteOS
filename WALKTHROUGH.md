# AthleteOS — 3-Minute Internship Walkthrough Script
**Prepared for:** Codomax Digital Solutions Java Internship Submission

---

## 0:00 – 0:25 | Introduction & Problem Statement
> "Hi, I'm presenting **AthleteOS**, a full-stack sports performance and competition management platform built with **Java 25, Spring Boot 4.2.1, Spring Security 7, Spring Data JPA, Flyway, and MySQL 8**, paired with a responsive Obsidian & Champagne Gold web interface.
>
> Athletes, coaches, and sports administrators often juggle spreadsheets for training schedules, metrics, and tournaments. AthleteOS unifies all three roles in a single secure workspace."

---

## 0:25 – 0:55 | Architecture & Security Highlights
> "Under the hood, the backend follows a clean layered architecture: controllers, DTO records, services, repositories, and JPA entities mapped strictly to a versioned Flyway migration (`V1__initial_schema.sql`) with Hibernate set to `validate` mode.
>
> Security is enforced end-to-end:
> - Adaptive `{bcrypt}` password hashing (12–64 characters)
> - Session-based authentication with `HttpOnly`, `SameSite=Lax`, and `Secure` cookies in production
> - Cookie CSRF protection (`X-XSRF-TOKEN`) on every mutating request
> - Sliding-window rate limiting on login and registration
> - Strict RBAC separating `/api/athlete/**`, `/api/coach/**`, and `/api/admin/**`
> - Full `audit_logs` trail and zero hardcoded credentials — all database and server settings come from environment variables."

---

## 0:55 – 1:40 | Athlete Experience (Live Demo)
> "On the public landing page, new users register as athletes — roles cannot be self-escalated. Once signed in:
> - The **Overview** dashboard displays KPIs, an animated 8-week training load SVG chart, intensity breakdown, and metric progression deltas.
> - Under **Training Schedule**, athletes create, edit, complete, cancel, or delete workouts.
> - Under **Performance Analytics**, they log objective metrics like sprint times or weights with automatic min/max/average/delta series charts.
> - Under **Tournaments**, registration uses pessimistic database locking (`PESSIMISTIC_WRITE`) to enforce sport eligibility, deadlines, duplicate prevention, and capacity limits safely under concurrency."

---

## 1:40 – 2:15 | Coach & Admin Dashboards + Leaderboards
> "Coaches manage their assigned roster, inspect any athlete's analytics, assign workouts, record benchmark metrics, create tournaments, approve or reject registrations, and post official results.
>
> Administrators oversee system-wide KPIs, provision Coach/Admin/Athlete accounts, manage coach-athlete assignments, maintain the sports catalog, and filter the security audit trail.
>
> **Leaderboards** combine tournament standings, top metric performers, and training consistency rankings across all sports."

---

## 2:15 – 2:45 | Cloud Deployment & Testing
> "For production readiness, AthleteOS ships with a multi-stage non-root `Dockerfile`, `railway.json` with `/actuator/health` probes, dynamic `$PORT` binding, and automatic support for Railway's MySQL environment variables with Flyway running the unchanged `V1__initial_schema.sql`.
>
> Automated JUnit 5 & Spring Security MockMvc tests verify password hashing, analytics math, tournament date constraints, rate limiting, CSRF enforcement, security headers, and RBAC boundaries — **19 tests run, 0 failures, 0 errors** (1 live DB context test runs automatically when `DB_URL` is provided)."

---

## 2:45 – 3:00 | Closing
> "That's AthleteOS — secure, scalable, responsive, and ready for production. Thank you for reviewing my internship capstone."

---

## Quick Demo Checklist Before Presenting
1. Confirm `GET https://<your-railway-domain>/actuator/health` returns `{"status":"UP"}`.
2. Pre-register 1 athlete account for the live demo (never show real passwords on screen).
3. Open DevTools → Network tab briefly if reviewers ask to see `X-XSRF-TOKEN` and `403`/`401` enforcement.
4. Keep your GitHub repository URL and Railway live URL ready in your submission email/form.
