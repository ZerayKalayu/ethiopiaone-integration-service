# EthiopiaOne Service Flow

Spring Boot 3.3 microservice that orchestrates citizen service applications through Camunda 8 workflows, with email notifications, role-based access control, and JWT authentication.

## Workflow Process Diagram

The passport application process follows a 4-step review chain with automated email notifications at every decision point.

<details>
<summary><strong>Click to expand workflow diagram</strong></summary>
<br>

```mermaid
flowchart LR
    Start(("Application<br/>submitted")) --> Email1["✉ Send Application<br/>Received Email"]
    Email1 --> Receive["Receive Application<br/>👤 RECEPTIONIST"]
    Receive --> Review["Review Documents<br/>👤 REVIEWER"]

    Review --> GW1{"Document<br/>valid?"}
    GW1 -->|Yes| Payment["Verify Payment<br/>👤 PAYMENT_OFFICER"]
    GW1 -->|No| Email2["✉ Docs Rejected<br/>Email"]
    Email2 --> EndReject1(("Application<br/>rejected"))

    Payment --> GW2{"Payment<br/>valid?"}
    GW2 -->|Yes| Approve["Approve Application<br/>👤 SUPERVISOR"]
    GW2 -->|No| Email3["✉ Payment Rejected<br/>Email"]
    Email3 --> EndReject2(("Payment<br/>rejected"))

    Approve --> GW3{"Approved?"}
    GW3 -->|Yes| Email4["✉ Application<br/>Approved Email"]
    GW3 -->|No| Email5["✉ Application<br/>Rejected Email"]
    Email4 --> EndApproved(("Application<br/>approved"))
    Email5 --> EndReject3(("Rejected"))

    style Start fill:#4CAF50,color:#fff,stroke:none
    style EndApproved fill:#4CAF50,color:#fff,stroke:none
    style EndReject1 fill:#f44336,color:#fff,stroke:none
    style EndReject2 fill:#f44336,color:#fff,stroke:none
    style EndReject3 fill:#f44336,color:#fff,stroke:none
    style Email1 fill:#FF9800,color:#fff,stroke:none
    style Email2 fill:#FF9800,color:#fff,stroke:none
    style Email3 fill:#FF9800,color:#fff,stroke:none
    style Email4 fill:#FF9800,color:#fff,stroke:none
    style Email5 fill:#FF9800,color:#fff,stroke:none
    style Receive fill:#1565C0,color:#fff,stroke:none
    style Review fill:#1565C0,color:#fff,stroke:none
    style Payment fill:#1565C0,color:#fff,stroke:none
    style Approve fill:#1565C0,color:#fff,stroke:none
    style GW1 fill:#FFC107,color:#000,stroke:none
    style GW2 fill:#FFC107,color:#000,stroke:none
    style GW3 fill:#FFC107,color:#000,stroke:none
```

</details>

### Process Steps

| Step | User Task | Role | Gateway Variable | Outcome |
|------|-----------|------|------------------|---------|
| 1 | Receive Application | `RECEPTIONIST` | — | Hand off to Reviewer |
| 2 | Review Documents | `REVIEWER` | `docValid` | Valid → Payment, Invalid → Rejected |
| 3 | Verify Payment | `PAYMENT_OFFICER` | `paymentValid` | Valid → Supervisor, Invalid → Rejected |
| 4 | Approve Application | `SUPERVISOR` | `approved` | Approved → Done, Rejected → Done |

### Email Notifications

The service automatically sends HTML emails at each stage:

| Email Type | Trigger | Recipient |
|------------|---------|-----------|
| Application Received | Process starts | Applicant |
| Docs Rejected | `docValid = false` | Applicant |
| Payment Rejected | `paymentValid = false` | Applicant |
| Application Approved | `approved = true` | Applicant |
| Application Rejected | `approved = false` | Applicant |
| **Task Assignment** | New unclaimed task synced | All users with required role |

## Tech Stack

- **Java 21** + **Spring Boot 3.3.4**
- **Camunda 8.6** (Zeebe REST API) — workflow engine
- **PostgreSQL 16** — persistence + workflow roles
- **Flyway** — database migrations (V1–V20)
- **Redis** — caching (workflow roles, service catalog)
- **RabbitMQ** — async messaging
- **MinIO** — document storage
- **Spring Mail** + **Mustache** — HTML email templates
- **JWT (jjwt 0.12)** — local password authentication
- **Docker Compose** — full stack orchestration

## Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                        Angular Frontend                         │
│                    ethiopiaone-serviceflow-ui                   │
└──────────────────────────┬──────────────────────────────────────┘
                           │ HTTP / REST
┌──────────────────────────▼──────────────────────────────────────┐
│                Service Flow Backend (this repo)                  │
│                                                                 │
│  ┌─────────────┐  ┌──────────────┐  ┌────────────────────┐     │
│  │ Auth (JWT)  │  │ Citizen Apps │  │ Workflow Engine    │     │
│  │ Controller  │  │ Controller   │  │ Camunda Client     │     │
│  └──────┬──────┘  └──────┬───────┘  └────────┬───────────┘     │
│         │                │                    │                 │
│  ┌──────▼──────┐  ┌──────▼───────┐  ┌────────▼───────────┐     │
│  │   JWT Token │  │  Application │  │  BPMN Process      │     │
│  │   Service   │  │  Service     │  │  (4 user tasks,    │     │
│  └─────────────┘  └──────────────┘  │   5 email tasks)   │     │
│                                     └────────────────────┘     │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │              Email Notification System                   │   │
│  │  EmailNotificationService → JavaMailSender → MailHog/Gmail │
│  │  TaskNotificationService → role-based task alerts        │   │
│  └──────────────────────────────────────────────────────────┘   │
└──────┬────────────────────┬────────────────────┬────────────────┘
       │                    │                    │
┌──────▼──────┐  ┌──────────▼────────┐  ┌───────▼──────┐
│ PostgreSQL  │  │ Camunda 8 (Zeebe) │  │    MinIO     │
│   (port     │  │   (port 8080)     │  │  (port 9000) │
│   5432)     │  │                   │  │              │
└─────────────┘  └───────────────────┘  └──────────────┘
```

## Quick Start

### Docker (recommended)

```bash
docker compose up -d
```

This starts all services:
| Service | URL |
|---------|-----|
| Service Flow Backend | http://localhost:8084 |
| Camunda 8 | http://localhost:8080 |
| MailHog (email dev) | http://localhost:8025 |
| MinIO | http://localhost:9000 |
| Swagger UI | http://localhost:8084/swagger-ui.html |

### Default Users

All users share the default password: `Passw0rd!`

| Username | Roles |
|----------|-------|
| `admin` | RECEPTIONIST, REVIEWER, PAYMENT_OFFICER, SUPERVISOR, SUPER_ADMIN |
| `receptionist` | RECEPTIONIST |
| `reviewer` | REVIEWER |
| `payment` | PAYMENT_OFFICER |
| `supervisor` | SUPERVISOR |
| `citizen` | CITIZEN |

### Local Development

```bash
# Start infrastructure only
docker compose up -d ethiopia-one-postgres mailhog redis minio

# Run the service
./mvnw spring-boot:run
```

## API Endpoints

### Authentication
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/auth/login` | Login, returns JWT |
| POST | `/api/v1/auth/change-password` | Change own password |
| POST | `/api/v1/auth/reset-password` | Reset user password (SUPER_ADMIN) |

### Citizen Applications
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/citizen-applications/submit` | Submit new application |
| GET | `/api/v1/citizen-applications/{number}` | Get application details |
| GET | `/api/v1/citizen-applications/{number}/workflow/progress` | Get workflow progress + tasks |

### Workflow Tasks
| Method | Endpoint | Description |
|--------|----------|-------------|
| POST | `/api/v1/workflow/tasks/{key}/claim` | Claim a task |
| POST | `/api/v1/workflow/tasks/{key}/complete` | Complete a task |

### Example: Submit Application

```bash
# 1. Login
TOKEN=$(curl -s -X POST http://localhost:8084/api/v1/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"123456"}' | jq -r .token)

# 2. Submit
curl -X POST http://localhost:8084/api/v1/citizen-applications/submit \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{
    "serviceId": "cd4feb95-670a-3ed3-b2bd-3c9f057c1fcf",
    "applicationId": "'$(uuidgen)'",
    "serviceName": "New Passport Application",
    "serviceCategory": "Immigration",
    "applicantInfo": {
      "fullName": "Eldana Samson",
      "phoneNumber": "+251944556677",
      "email": "eldana.samson@example.com"
    },
    "serviceFormData": {"travelPurpose": "Tourism", "destinationCountry": "Canada"},
    "uploadedDocuments": []
  }'
```

## Database

51 Flyway migrations manage the schema:

| Migration | Description |
|-----------|-------------|
| V1–V9 | Core integration tables (service integrations, API keys, etc.) |
| V10–V14 | Citizen application tables + workflow columns |
| V15–V16 | Camunda workflow tables (instance, task, definition) |
| V17 | Service-workflow binding table |
| V18 | Required role column on workflow tasks |
| V19 | User workflow roles (DB-backed, replaces YAML config) |
| V20 | Password hash column for JWT authentication |
| V51 | Repair corrupted password hashes for seeded users |

## Project Structure

```
src/main/java/com/ethiopiaone/integration/
├── application/
│   ├── port/in/          # Use cases (citizen, agency, integration)
│   ├── port/out/         # Repository interfaces, workflow engine
│   └── service/
│       └── workflow/     # Workflow orchestration, task service, role service
├── domain/
│   ├── enums/            # ApplicationStatus, WorkflowStep, etc.
│   ├── exception/        # Custom exceptions
│   └── model/            # Domain entities
├── infrastructure/
│   ├── email/            # EmailNotificationService, TaskNotificationService
│   ├── persistence/      # JPA adapters, entities, repositories
│   ├── security/         # JWT filter, SecurityConfig, token service
│   ├── storage/          # MinIO document storage
│   ├── web/controller/   # REST controllers
│   └── workflow/camunda/ # Camunda Zeebe adapter, job workers
└── resources/
    ├── templates/email/  # Mustache HTML email templates (6 templates)
    ├── db/migration/     # Flyway SQL migrations (V1–V20)
    └── passport-process-new.bpmn  # BPMN process definition
```

## License

EthiopiaOne Government Digital Services
