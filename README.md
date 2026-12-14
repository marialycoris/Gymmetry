# Gymmetry: A Membership, Session Booking, Attendance Management, and Member Engagement System for Fitness Centers

## Project Overview

**Problem.** A study by Abu Bakar and Md Said (2019) identified problems with manual gym booking: customers must visit the gym in person, class and trainer availability is hard to check, duplicate bookings happen, and booking records get misplaced. In their survey, 90% of 30 respondents said they needed an improved booking process.

**Intended users.** Gym administrators/owners, trainers, and members.

**Purpose.** Gymmetry is a centralized, role-based gym-management system with separate flows for **Admin**, **Trainer**, and **Member**. Members manage their membership, book sessions, respond to proposed trainer changes, monitor attendance, and receive in-app waitlist offers. Trainers view their schedules, respond to session requests, record attendance, and flag member no-shows. Administrators manage accounts, memberships, sessions, attendance, payments, and reports from one dashboard.

Two added modules go beyond standard gym management:

- **Gymmetry Pulse** analyzes attendance patterns and membership activity so administrators can spot changes in participation and prioritize member follow-ups.
- **Gymmetry FairSlot** improves booking through waitlists, in-app slot offers, and alternative session suggestions when a preferred slot is full or unavailable.

### Target Users / Stakeholders

| Stakeholder | Role |
|---|---|
| **Gym Admin / Owner** | Manages members, trainers, payments, reports, session reassignment, cancellations, attendance overrides, waitlists, and engagement insights |
| **Trainer** | Handles session requests, views assigned sessions, marks attendance, and flags member no-shows |
| **Member** | Manages their membership, books or joins a waitlist for sessions, reschedules or cancels eligible sessions, approves or rejects proposed trainer changes, and monitors attendance |

## Project Objectives

1. **Digitize membership management**: replace paper records and spreadsheets with a structured database.
2. **Automate the membership lifecycle**: registration, payment recording, activation, expiry, renewal, and lazy account disablement six months after expiry.
3. **Provide structured session booking**: trainer and time-slot selection with trainer responses, reassignment approvals, cancellations, and booking-conflict rules.
4. **Improve availability and flexibility**: waitlists, in-app slot offers, and alternative session suggestions (FairSlot).
5. **Ensure accurate attendance tracking**: attendance comes from trainer-marked completed sessions, not self-reporting.
6. **Give administrators oversight**: attendance overrides, decline review, reassignment subject to member approval, cancellations, and reports.
7. **Provide engagement insights**: rule-based member activity indicators (Pulse).
8. **Enforce business rules consistently**: inactive or expired members cannot book.
9. **Allow future expansion**: a REST API and a web frontend.

## Student Information

| | |
|---|---|
| **Full Name** | Jarlene Maria M. Garcia |
| **Course/Program** | Master in Information Technology |
| **Year/Sem** | First Year - First Sem |

## Features

> **Implemented** = working end to end.

| # | Feature | Summary |
|---|---|---|
| 1 | **Authentication and User Management** | Role-based login for Admin, Trainer, Member. Password policy (8+ chars with upper, lower, number, special character), BCrypt hashing, temporary passwords with forced change on first login, admin password reset. |
| 2 | **Membership Management** | Registration, plan assignment (Basic / Premium / VIP), activation, renewal, expiry tracking, lazy account disablement 6 months after expiry. |
| 3 | **Payment Recording** | Cash, Card, or E-wallet payments with per-member history and revenue totals. |
| 4 | **Session Booking** | Members (or admins on their behalf) pick a trainer and slot; the system validates membership status, trainer availability, slot capacity, and conflicts. |
| 5 | **Trainer Response Workflow** | Trainers accept or decline requests; a reason is required for declines. |
| 6 | **Decline Review and Reassignment** | Admin proposes another trainer; the member must accept before the new trainer is asked. Rejecting cancels the session. |
| 7 | **Attendance Tracking** | Trainers mark sessions completed or flag member no-shows. Admins can mark a trainer absent, cancel a session, or override an outcome; attendance records stay in sync. |
| 8 | **Deadline Sweep** | Sessions not marked by 23:59:59 on the session date become `NOT_HELD` (`NOT_MARKED`) and the trainer is marked absent. Runs at midnight and once at startup. |
| 9 | **Reports (Overview)** | Revenue, active/inactive members, sessions by status, members per plan, per-trainer held/not-held counts. |
| 10 | **Role-Based Dashboards** | Separate Admin, Trainer, and Member dashboards. |
| 11 | **Gymmetry Pulse** | Compares the last 30 days to the previous 30, and highlights idle members, upcoming expirations, and recent missed sessions with suggested follow-ups. Rule-based; a flag does not mean a member will cancel. |
| 12 | **Gymmetry FairSlot** | Waitlist for full sessions, 24-hour in-app slot offers, offer expiry every 15 minutes, member reschedule/cancel with 48+ hours' notice, alternative slot suggestions, and admin demand insights. |

## Technologies Used

| Layer | Technology |
|---|---|
| Backend language | Java 17 |
| Backend framework | Spring Boot 3.2.4 (REST API, scheduling) |
| Build tool | Maven |
| Database | PostgreSQL via JDBC (driver 42.7.3) |
| Password hashing | BCrypt (`spring-security-crypto`) |
| Frontend | React 19, TypeScript, Tailwind CSS 4, Vite 8 |
| Design tools | draw.io (UML) |
| Version control | Git, GitHub |

## Software Design

### System Architecture

Gymmetry is a client-server application with a layered backend:

```
React + TypeScript SPA (Vite)
        │  HTTP / JSON  (/api/...)
        ▼
Controllers      REST endpoints (Auth, Member, Trainer, Session, Payment, Report, Pulse, FairSlot)
        ▼
Service layer    Focused services: Member, Trainer, Payment, Session, Attendance, Waitlist,
                 SlotAvailability, Report, Auth + scheduled jobs
        ▼ (depends on interfaces)
Repositories     Repository interfaces, implemented by JDBC classes (Jdbc*Repository)
        ▼
PostgreSQL       Schema created automatically by SchemaInitializer
```

- **Domain** (`domain/`): entities such as `Member`, `Trainer`, `Session`, `Payment`, `AttendanceRecord`, `WaitlistEntry`.
- **Enums** (`enums/`): `SessionStatus`, `MembershipStatus`, `Role`, `PaymentMethod`, and others, which keep states and reasons explicit.
- **Exceptions** (`exception/`): custom exceptions (e.g., `MembershipExpiredException`, `InvalidSessionStateException`) that carry business-rule violations back to the controllers.
- **Scheduled jobs**: `DeadlineSweepJob` (midnight) and `FairSlotOfferJob` (every 15 minutes).

### Object-Oriented Principles Applied

| Principle | Where it is applied |
|---|---|
| **Abstraction** | `Person` and `MembershipPlan` are abstract classes that declare what every subtype must provide (`getRole()`, `calculateMonthlyFee()`, `getFeatures()`). |
| **Inheritance** | `Member`, `Trainer`, `Admin` extend `Person`; `BasicPlan`, `PremiumPlan`, `VipPlan` extend `MembershipPlan`. |
| **Polymorphism** | Each plan overrides `calculateMonthlyFee()` and `getFeatures()`, so `getTotalPrice()` works on any plan; each `Person` subtype returns its own `Role`. |
| **Encapsulation** | Fields are private and validated in constructors/setters (e.g., blank names and invalid emails are rejected in `Person`; `User` rejects a role that doesn't match its person). |
| **Separation of Concerns** | Controllers handle HTTP, services hold business rules, repositories handle persistence, enums and exceptions model states and errors. See the SOLID section below. |

### Design Patterns and Practices

- **Repository pattern**: one repository interface per aggregate, with a JDBC implementation behind it.
- **Service layer**: each business area has its own service class (see SOLID below).
- **Strategy pattern**: `SlotCapacityPolicy` decides how many members fit in a slot; `SpecializationCapacityPolicy` is the current strategy.
- **Dependency injection / composition root**: services receive their collaborators through constructors, and `ApplicationConfig` is the only place that chooses concrete implementations.
- **Enum-driven state lifecycle**: a session moves through `REQUESTED → SCHEDULED → COMPLETED`, with branches for `REASSIGN_PENDING`, `DECLINED`, `CANCELLED`, and `NOT_HELD`.

### SOLID Principles

| Principle | How it is applied |
|---|---|
| **Single Responsibility** | Business logic is split into focused services instead of one large class: `MemberService`, `TrainerService`, `PaymentService`, `SessionService`, `AttendanceService`, `WaitlistService`, `WaitlistOfferService`, `SlotAvailabilityService`, `ReportService`, and `AuthService`. Each has one reason to change. |
| **Open/Closed** | Slot capacity rules live behind the `SlotCapacityPolicy` interface. A new rule (for example, capacity by membership plan) is a new class, with no edits to the booking or availability services. |
| **Liskov Substitution** | Every `Person` subtype can be used where a `Person` is expected, and any `MembershipPlan` subtype works in `getTotalPrice()` without special cases. Any `*Repository` implementation, including the in-memory ones used in tests, can replace the JDBC one. |
| **Interface Segregation** | Controllers inject only the services they use (for example, `PulseController` does not see payment or waitlist operations), and repositories are small per-aggregate interfaces rather than one large data-access interface. |
| **Dependency Inversion** | Services depend on repository **interfaces**, not on JDBC classes. `ApplicationConfig` wires `Jdbc*Repository` implementations in, and the tests wire in-memory ones. |

**Service dependency flow (no cycles):**

```
TrainerService, MemberService ──► SlotAvailabilityService ──► WaitlistOfferService
                                          │                           │
                                          ▼                           ▼
                                   SessionService ◄── AttendanceService
                                          │
                                          ▼
                                   WaitlistService
```

`WaitlistOfferService` exists so that `SessionService` (which frees slots) and `WaitlistService` (which claims them) can both offer a freed slot without depending on each other.

### UML Diagrams

Stored in [`UML_diagrams/`](UML_diagrams/).

**Use Case Diagram**
![Use Case Diagram](UML_diagrams/USECASEdiag.drawio.png)

**Class Diagram**
![Class Diagram](UML_diagrams/CLASSdiag.drawio.png)

**Activity Diagram**
![Activity Diagram](UML_diagrams/ACTIVITYdiag.drawio.png)

**Sequence Diagram**
![Sequence Diagram](UML_diagrams/SEQUENCEdiag.drawio.png)

Full-size copies: [Use Case](https://drive.google.com/file/d/1Ua1Fakil9CyAbZ4adpwhKsZzkMLps-mp/view?usp=sharing) · [Class](https://drive.google.com/file/d/1J8xcCUEnQKZu5y8oUwZ0t5gpLWHGiIEw/view?usp=sharing) · [Sequence](https://drive.google.com/file/d/11RlgEv5EUckR2vP_vh6NMQUzx5VnFOej/view?usp=sharing) · [Activity](https://drive.google.com/file/d/1vB3S0MqVjspZ8Que0FYB4DKKe4XmFDUu/view?usp=sharing)

## Project Structure

```
Gymmetry/
├── README.md
├── UML_diagrams/
├── docs/
│   └── screenshots/
└── source_code/
    ├── REQUIREMENTS.md
    ├── backend/
    │   ├── pom.xml
    │   ├── src/test/java/dev/gymmetry/   # Service tests using in-memory repositories
    │   └── src/main/
    │       ├── java/dev/gymmetry/
    │       │   ├── GymmetryApplication.java
    │       │   ├── config/        # Bean wiring (ApplicationConfig), startup seeding, CORS
    │       │   ├── controllers/   # REST endpoints
    │       │   ├── db/            # DB connection + schema initializer
    │       │   ├── domain/        # Person, Member, Trainer, Admin, Session, Payment, plans...
    │       │   ├── enums/
    │       │   ├── exception/
    │       │   ├── repository/    # Repository interfaces + Jdbc* implementations
    │       │   ├── service/       # Business services, SlotCapacityPolicy, scheduled jobs
    │       │   └── ui/            # Legacy console UI (not launched by Spring Boot)
    │       └── resources/sql/schema.sql
    └── frontend/
        ├── package.json
        └── src/
            ├── api/         # REST client + inactive demo mock data
            ├── components/
            ├── context/
            ├── hooks/
            ├── lib/
            ├── pages/       # Login, Admin, Trainer, Member dashboards
            ├── App.tsx
            └── main.tsx
```

## Installation and Setup Instructions

### Prerequisites

- Java 17 or later
- Maven 3.6.3+
- PostgreSQL with a database named `gymmetry` (or set `DB_NAME`)
- Node.js 20.19+ or 22.12+ and npm (required by Vite 8)

### 1. Clone the repository

```bash
git clone https://github.com/marialycoris/Gymmetry.git
cd Gymmetry
```

### 2. Configure the database

1. Start PostgreSQL.
2. Create a database named `gymmetry`, or set `DB_NAME` to an existing database.
3. The backend tries `127.0.0.1:5433` first, then `127.0.0.1:5432`.
4. Default credentials are `postgres` / `123` with a 3-second connect timeout. Override them for your environment.

| Environment variable | System property | Default |
|---|---|---|
| `DB_URL` | `db.url` | none |
| `DB_HOST` | `db.host` | `127.0.0.1` |
| `DB_PORTS` | `db.ports` | `5433,5432` |
| `DB_PORT` | `db.port` | none |
| `DB_NAME` | `db.name` | `gymmetry` |
| `DB_USER` | `db.user` | `postgres` |
| `DB_PASSWORD` | `db.password` | `123` |
| `DB_CONNECT_TIMEOUT` | `db.connectTimeout` | `3` |

### 3. Run the backend

```bash
cd source_code/backend
mvn clean compile
mvn spring-boot:run
```

The schema is created automatically on first run and the default admin is seeded. The API is served at `http://localhost:8080/api`.

**Without Maven installed:** open `source_code/backend` in VS Code (with the "Extension Pack for Java") or IntelliJ IDEA, open `GymmetryApplication.java`, and click **Run Java** / the run arrow next to `main`.

### 4. Run the frontend (in a second terminal)

```bash
cd source_code/frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Other scripts: `npm run build`, `npm run lint`, `npm run preview`.

`src/api/client.ts` has `USE_MOCK = false`, so the frontend calls the live backend. The demo logins in `src/api/mock.ts` do **not** work against the live backend.

### 5. Log in

| Role | Username | Password |
|---|---|---|
| Admin | `admin` | `admin123` |
| Trainer / Member | Created by the admin | Temporary password set by the admin; must be changed on first login |

## Running the Tests

The service layer is covered by JUnit 5 tests that use in-memory repositories, so no database is needed:

```bash
cd source_code/backend
mvn test
```

In VS Code you can also run them from the **Testing** panel, or in IntelliJ by right-clicking `src/test/java` and choosing **Run 'All Tests'**.

They cover booking rules, slot capacity, the waitlist offer/claim flow, trainer responses, reassignment, attendance sync, payments, and reports.

## Screenshots

| Screen | Preview (Some screens are zoomed out to show data [shows screen-responsiveness as well]) |
|---|---|
| Login | ![Login](docs/screenshots/login.png) |
| Admin Dashboard | ![Admin Dashboard](docs/screenshots/admin-dashboard.png) |
| Members Tab | ![Members](docs/screenshots/admin-members.png) |
| Sessions Tab (booking, reassignment, overrides) | ![Sessions](docs/screenshots/admin-sessions.png) |
| Payments Tab | ![Payments](docs/screenshots/admin-payments.png) |
| Gymmetry Pulse | ![Pulse](docs/screenshots/admin-pulse.png) |
| Gymmetry FairSlot | ![FairSlot](docs/screenshots/admin-fairslot.png) |
| Member Dashboard | ![Member Dashboard](docs/screenshots/member-dashboard.png) |
| Trainer Dashboard | ![Trainer Dashboard](docs/screenshots/trainer-dashboard.png) |

## REST API Summary

All routes are under `/api`. The frontend uses `PUT /sessions/{id}/response`; `POST /sessions/{id}/accept` and `/decline` are older compatibility endpoints.

| Area | Routes |
|---|---|
| Auth | `POST /auth/login`, `POST /auth/change-password` |
| Members | `GET /members`, `GET /members/{id}`, `POST /members`, `PUT /members/{id}`, `PUT /members/{id}/plan`, `POST /members/{id}/renew`, `PUT /members/{id}/status`, `PUT /members/{id}/password`, `POST /members/{id}/pay` |
| Trainers | `GET /trainers`, `GET /trainers/{id}`, `POST /trainers`, `PUT /trainers/{id}`, `PUT /trainers/{id}/status`, `PUT /trainers/{id}/password`, `GET /trainers/{id}/slots?date=` |
| Sessions | `GET /sessions`, `GET /sessions/member/{memberId}`, `GET /sessions/trainer/{trainerId}`, `POST /sessions`, `PUT /sessions/{id}/member-reschedule`, `PUT /sessions/{id}/member-cancel`, `PUT /sessions/{id}/response`, `PUT /sessions/{id}/reassignment-response`, `PUT /sessions/{id}/complete`, `PUT /sessions/{id}/no-show`, `PUT /sessions/{id}/trainer-absent`, `PUT /sessions/{id}/cancel`, `PUT /sessions/{id}/attendance`, `PUT /sessions/{id}/reassign` |
| Payments | `GET /payments?memberId=`, `POST /payments` |
| Reports | `GET /reports/summary` |
| Pulse | `GET /pulse/members` |
| FairSlot | `GET /fairslot/waitlist`, `POST /fairslot/waitlist`, `DELETE /fairslot/waitlist/{id}`, `POST /fairslot/waitlist/{id}/claim`, `GET /fairslot/alternatives`, `GET /fairslot/insights` |

## Known Limitations

- REST endpoints do not enforce authentication or role-based authorization. The UI separates roles, but API callers can supply member, trainer, and session IDs directly.
- CORS is open to all origins; restrict it for production.
- FairSlot notifications are in-app only; no email, SMS, or push.
- Trainer schedules are not editable. Slots are fixed (`06:00`, `08:00`, `10:00`, `16:00`, `18:00`, `20:00`) with specialty-based capacities.
- A legacy console UI exists under `ui/`, but the delivered entry point starts only the Spring Boot web server.
- The seeded `admin123` password does not satisfy the normal password policy because it is created through the seed path.
- Members may only reschedule or cancel sessions at least 48 hours ahead.
- The database version is not pinned in the project configuration.

## Future Improvements

- Server-side authentication and authorization (e.g., JWT with Spring Security).
- Email/SMS/push notifications for FairSlot offers and session changes.
- Editable trainer schedules and per-trainer availability.
- Integration tests for the controllers and the JDBC repositories (service-layer tests already exist).
- Online payment integration and automated membership renewal reminders.
- Containerized setup (Docker Compose) for one-command start-up.