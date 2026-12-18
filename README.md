# WeSport
[![Full-stack CI](https://github.com/saveriobutright/WeSport/actions/workflows/full-stack-ci.yml/badge.svg)](https://github.com/saveriobutright/WeSport/actions/workflows/full-stack-ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

WeSport is a full-stack web platform for creating, discovering and joining amateur sports events.

The project demonstrates REST API design, JWT-based authentication, role-based authorization, relational data modelling and concurrent event participation management.

> Payments are simulated for demonstration purposes. No real payment provider or financial transaction is involved.

[Try the demo](#try-wesport) · [Architecture](#architecture) · [Testing](#testing)

![WeSport event catalog showing sample football, basketball, and padel events](docs/images/event-catalog.png)

## Try WeSport

Start the services with the [local setup](#getting-started). Once the [backend health endpoint](http://localhost:8081/api/public/health) returns `OK`, load the sample catalog from the repository root.

**PowerShell**

```powershell
Get-Content -Raw docker/demo.sql | docker compose -f docker/docker-compose.yml exec -T postgres psql -U wesport -d wesport -f -
```

**Bash**

```bash
docker compose -f docker/docker-compose.yml exec -T postgres psql -U wesport -d wesport -f - < docker/demo.sql
```

The commands use the default local database credentials. The demo catalog is optional and can be loaded again without duplicating upcoming demo events.

Open the [event catalog](http://localhost:4200). You'll see three upcoming events. Register a local account, open **Calcio a 5 @ Campo Demo**, and take its only spot. The event goes from `OPEN` to `FULL`. Leave the event to see it reopen. For the organizer workflow, assign `ORGANIZER` to a separate local account in [Keycloak](#authentication-and-roles), then sign in with that account and create an event.

See [Testing](#testing) for the automated PostgreSQL test with two players competing for the final spot.

## Features

- Browse public sports events
- Create, update and delete events
- Join or leave an event with a selected player role
- Manage event capacity and participation
- View organized and joined events
- Simulate facility payments
- Manage sports and locations
- Authenticate users with Keycloak
- Restrict organizer functionality through role-based authorization

## Technology stack

### Backend

- Java 17
- Spring Boot 3.5
- Spring Security
- Spring Data JPA
- OAuth 2.0 Resource Server
- Flyway
- Maven

### Frontend

- Angular 22
- TypeScript 6.0
- RxJS
- Keycloak JS

### Infrastructure

- PostgreSQL 15
- Keycloak 24
- Docker Compose

## Architecture

WeSport uses a layered backend architecture:

```text
Controller → Service → Repository → PostgreSQL
     ↓
    DTO
```

The Angular client communicates with the backend through REST APIs and obtains JWT access tokens from Keycloak.

![WeSport architecture](architecture.png)

## Project structure

```text
.
├── backend/wesport-backend/   Spring Boot REST API
├── frontend/                  Angular application
├── docker/                    PostgreSQL and Keycloak configuration
├── architecture.png           Architecture diagram
├── start-all.bat              Windows launcher
└── start-all.ps1              PowerShell startup script
```

## Getting started

### Requirements

Install the following software:

- Docker Desktop
- Java 17
- Node.js 22.22.3 or later in the 22.x series, with npm
- Git

### Quick start on Windows

From the project root, run:

```powershell
.\start-all.bat
```

The script starts PostgreSQL and Keycloak through Docker Compose, then launches the backend and frontend in separate PowerShell windows.

### Manual startup

#### 1. Start PostgreSQL and Keycloak

From the project root:

```bash
docker compose -f docker/docker-compose.yml up -d
```

#### 2. Start the backend

On Windows:

```powershell
cd backend/wesport-backend
.\mvnw.cmd spring-boot:run
```

On Linux or macOS:

```bash
cd backend/wesport-backend
./mvnw spring-boot:run
```

#### 3. Start the frontend

In another terminal:

```bash
cd frontend
npm ci
npm start
```

## Local services

| Service | Address |
|---|---|
| Angular frontend | http://localhost:4200 |
| Spring Boot API | http://localhost:8081 |
| Keycloak | http://localhost:8080 |
| PostgreSQL | localhost:5432 |

## Authentication and roles

The Docker configuration imports the `wesport` realm and the `wesport-angular` client automatically.

For local development, the Keycloak administrator credentials are:

```text
Username: admin
Password: admin
```

Open the Keycloak administration console at:

```text
http://localhost:8080/admin
```

The application uses two realm roles:

- `USER`: standard authenticated user
- `ORGANIZER`: user allowed to create and manage events

Create or register a user and assign the appropriate realm role through the Keycloak administration console.

> The included credentials are intended only for local development and must be changed in any deployed environment.

## Environment variables

The backend supports the following variables:

| Variable | Default value |
|---|---|
| `SERVER_PORT` | `8081` |
| `DB_URL` | `jdbc:postgresql://localhost:5432/wesport` |
| `DB_USERNAME` | `wesport` |
| `DB_PASSWORD` | `wesport` |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8080/realms/wesport` |

Docker credentials can also be overridden through environment variables before starting Docker Compose.

## Testing

[Reproduce the HTTP benchmark](benchmarks/README.md) with an isolated PostgreSQL database.

Run the event participation unit tests on Windows:

```powershell
cd backend/wesport-backend
.\mvnw.cmd '-Dtest=EventServiceTest' test
```

These tests cover duplicate registrations, capacity, and reopening an event
when a spot becomes available. They do not require Docker.

For the full backend suite, start PostgreSQL and Keycloak as described above.
Then run `./mvnw test` on macOS/Linux or `.\mvnw.cmd test` on Windows.

`EventJoinConcurrencyTest` runs two independent transactions against PostgreSQL. It verifies that the competing join waits for the event lock, only one registration is committed, and the event is marked `FULL`. The full suite runs this test in GitHub Actions.

From the `frontend` directory, install dependencies and run the headless
browser tests and production build:

```bash
npm ci
npm test -- --watch=false --browsers=ChromeHeadless
npm run build
```

## API overview

Public catalog endpoints are available under:

```text
/api/public
```

Authenticated event operations are available under:

```text
/api/events
```

User-specific event collections are available under:

```text
/api/events/mine
```

## License

This project is distributed under the [MIT License](LICENSE).

## Author

**Saverio Polito**

- [GitHub](https://github.com/saveriobutright)
- [LinkedIn](https://www.linkedin.com/in/saverio-polito-a407a53ba)