<div align="center">

# 🚗 AutoService Management System

**A distributed microservice platform for managing a car service center: from car arrival to release.**

*Distributed Systems course project*

</div>

## 🧰 Tech stack

<table>
  <tr>
    <td align="center" width="170"><b>⚙️ Backend</b></td>
    <td>
      <img src="https://go-skill-icons.vercel.app/api/icons?i=java,spring,hibernate,maven,postgres,redis,kafka,rabbitmq,swagger,jwt&theme=dark" alt="Java, Spring Boot, Hibernate, Maven, PostgreSQL, Redis, Kafka, RabbitMQ, Swagger, JWT" /><br />
    </td>
  </tr>
  <tr>
    <td align="center"><b>🎨 Frontend</b></td>
    <td>
      <img src="https://go-skill-icons.vercel.app/api/icons?i=typescript,angular,rxjs,materialui,html,sass,chartjs,nodejs,npm&theme=dark" alt="Angular, TypeScript, RxJS, Angular Material, HTML, Sass, Chart.js, Node.js, npm" /><br />
    </td>
  </tr>
  <tr>
    <td align="center"><b>🧪 Testing</b></td>
    <td>
      <img src="https://go-skill-icons.vercel.app/api/icons?i=junit,postman&theme=dark" alt="JUnit, Postman" /><br />
    </td>
  </tr>
  <tr>
    <td align="center"><b>🚀 DevOps</b></td>
    <td>
      <img src="https://go-skill-icons.vercel.app/api/icons?i=docker,kubernetes,helm,argocd,githubactions,nginx,linux&theme=dark" alt="Docker, Kubernetes, Helm, Argo CD, GitHub Actions, NGINX, Linux" /><br />
    </td>
  </tr>
  <tr>
    <td align="center"><b>🧩 Tools</b></td>
    <td>
      <img src="https://go-skill-icons.vercel.app/api/icons?i=git,github,idea,vscode,postman,markdown&theme=dark" alt="Git, GitHub, IntelliJ IDEA, VS Code, Postman, Markdown" />
    </td>
  </tr>
</table>

---

## 📑 Table of Contents

- [Quick Start](#-quick-start)
- [About the Project](#-about-the-project)
- [Car Visit Lifecycle](#-car-visit-lifecycle)
- [Business Features](#-business-features)
- [Architecture](#-architecture)
- [Messaging: Kafka vs RabbitMQ](#-messaging-kafka-vs-rabbitmq)
- [Distributed Patterns](#-distributed-patterns)
- [Tech Stack Details](#-tech-stack-details)
- [Delivery Pipeline](#-delivery-pipeline)
- [Repository Structure](#-repository-structure)
- [REST API](#-rest-api)
- [Demo Scenario](#-demo-scenario)
- [Getting Started](#-getting-started)

---

## ⚡ Quick Start

Everything in Docker, one command after the `.env` file:

```bash
cp .env.example .env
docker compose --profile app up -d --build
```

| What | Where |
|---|---|
| Web app | http://localhost:4280 |
| API gateway + Swagger | http://localhost:8080/swagger-ui.html |
| Client emails (Mailpit) | http://localhost:8025 |
| Kafka UI | http://localhost:8090 |
| RabbitMQ Management | http://localhost:15672 |

Sign in as `admin`, `mechanic`, `warehouse` or `cashier` with the passwords from `.env`. Other ways to run it: services from the IDE, Kubernetes, Helm and Argo CD, see [Getting Started](#-getting-started).

---

## 📖 About the Project

AutoService tracks the **full lifecycle of a car** in a repair shop:

> **arrival → inspection → faults found → estimate + client approval → parts reservation → repair → invoice + payment → release**

At any moment the administrator sees **how many cars are in service**, **which bays are occupied**, and **the status of every car**, updated **live in real time** over WebSocket.

After the release the system keeps the car's service history, reminds the client by email when the next maintenance is due and credits loyalty bonuses for every paid invoice.

| | |
|---|---|
| Microservices | 5 business services + API gateway |
| Databases | 5 PostgreSQL databases, one per service |
| Messaging | 4 Kafka topics (events), 7 RabbitMQ queues with dead-letter queues (commands) |
| Roles | `ADMIN` · `MECHANIC` · `WAREHOUSE` · `CASHIER` |
| Tests | 52 backend tests (JUnit 5, Mockito, Testcontainers), 58 frontend tests (Vitest) |
| Delivery | GitHub Actions → GHCR → Helm chart → Argo CD → Kubernetes |

---

## 🔄 Car Visit Lifecycle

```mermaid
stateDiagram-v2
    direction LR
    [*] --> WAITING_BAY : car arrived
    WAITING_BAY --> WAITING_INSPECTION : bay assigned
    WAITING_INSPECTION --> INSPECTED : faults recorded
    INSPECTED --> WAITING_APPROVAL : estimate sent
    WAITING_APPROVAL --> REJECTED_BY_CLIENT : client rejects all
    WAITING_APPROVAL --> WAITING_PARTS : parts missing
    WAITING_APPROVAL --> IN_REPAIR : parts reserved
    WAITING_PARTS --> IN_REPAIR : parts arrived
    IN_REPAIR --> READY : repair completed
    READY --> RELEASED : invoice paid
    REJECTED_BY_CLIENT --> RELEASED
    RELEASED --> [*]
```

| Status | Meaning |
|---|---|
| `WAITING_BAY` | All bays of the required type are busy, so the car is in the waiting queue |
| `WAITING_INSPECTION` | The car is in a bay and waits for a mechanic |
| `INSPECTED` | Faults recorded with priorities, parts and labor hours |
| `WAITING_APPROVAL` | Estimate sent; the client approves or rejects each fault |
| `WAITING_PARTS` | Some approved parts are out of stock and a supplier request was created |
| `IN_REPAIR` | Mechanic is working on the car |
| `READY` | Repair finished, invoice issued |
| `RELEASED` | Paid and handed back to the client, bay freed |
| `REJECTED_BY_CLIENT` | Client rejected the repair, reserved parts released |

A car with done works is released only after its invoice is fully paid (`409` otherwise). A car whose client rejected every fault, or whose inspection found nothing, is released without payment.

A `SERVICE` visit goes through the same statuses. Its ordered works are already approved, so when the mechanic finds no extra faults the car moves from `INSPECTED` straight to `WAITING_PARTS` while its parts are reserved.

---

## ✨ Business Features

### 🅿️ Reception & Bays
| # | Feature |
|---|---|
| 1 | **Car arrival registration**: client, car (plate, VIN, brand, model, mileage) and the visit type:<br/>`REPAIR`: the client has a complaint<br/>`SERVICE`: routine works from the catalog (oil and filter, transmission fluid, coolant, brake fluid, timing belt or chain, filters, spark plugs, brake pads, alignment, tires, diagnostics) with the brand and product chosen for every part; a service visit can also carry a complaint: the ordered works are approved in advance, the faults found for the complaint wait for the client approval, the visit shows both `Service` and `Complaint`<br/>A local phone number gets `+994` automatically |
| 2 | **Dynamic service bays**: add/remove bays, mark a bay `OUT_OF_ORDER`<br/>Types: `LIFT` · `DIAGNOSTICS` · `PAINT` · `WASH`<br/>Statuses: `FREE` · `OCCUPIED` · `IN_REPAIR` · `READY` · `OUT_OF_ORDER` |
| 3 | **Auto bay assignment**: free bay of the required type, otherwise a waiting queue; the next car takes a freed bay automatically |
| 4 | **Live bay map + counters** pushed to the browser via WebSocket |
| 5 | **Visit history** by plate number (past repairs, mileage) and an **oil service book**: every engine oil change with date, mileage, oil product, oil filter ✓/✗ and the distance since the previous change<br/>The oil filter is optional in the oil change work and can be left out at reception |
| 6 | **Car identity by VIN**: a car keeps its history when it gets a new plate; a plate can move to another car, the old car stays without a plate with its history. Every visit stores the plate it came with, the car page shows the plate history, reception warns about both cases. A plate of a car that is still in service cannot be moved (409)<br/>A new owner of a car only changes the owner, old visits stay with the previous client |
| 7 | **Cars**: every car that came to the service with owner, mileage, engine, visit count, last visit and its status; search, "In service now" filter, pages of 20 |
| 8 | **Clients** (admin): all clients with their cars, visit count and last visit, search and pages of 20<br/>Client page: contact editing, cars, service history (ordered works, faults done ✓ or rejected ✗, parts, invoice), invoices with payment and PDF, bonuses, notifications |
| 9 | **Maintenance plan per car**, counted from the mileage and date when each work was last done for that car:<br/>engine oil + filter every 5000 / 7500 / 10000 km (chosen per car) · air and cabin filter every 2nd oil change, 12 months or 15000–20000 km · fuel filter 60000 km or 3 years · antifreeze 30000 km or 2 years · brake fluid 40000 km or 3 years · gearbox oil 60000 km<br/>A car without history gets optional "last done at … km" fields at reception; due works are suggested for the order |
| 10 | **Maintenance reminders**: a daily job (09:00 Baku) and every release check the plan; several due works go to the client in one email |
| 11 | **Service history PDF** of a car: visits, works, parts, oil changes and the next due maintenance |

### 🔧 Diagnostics & Repair
| # | Feature |
|---|---|
| 12 | **Inspection**: faults with priority (`CRITICAL` · `RECOMMENDED` · `CAN_WAIT`), required parts, labor type and hours<br/>A fault has the same categories as the parts catalog (group and subcategory, e.g. Brakes → Brake Pads); the part picker shows the parts of that subcategory first, then the group or all parts, with search |
| 13 | **Mechanic assignment** by specialization (`ENGINE` · `ELECTRICAL` · `SUSPENSION` · `BODY`) and current workload; the specialization follows from the fault category (Brakes → Suspension, Lighting → Electrical, Cooling → Engine) |
| 14 | **Preliminary cost estimate** after inspection |
| 15 | **Client approval per fault**: approve "brake pads", reject "discs". Works ordered at reception start the inspection already approved; when the mechanic finds nothing else, the estimate is approved without asking the client again |
| 16 | **Estimated completion time** |

### 📦 Spare Parts Warehouse
| # | Feature |
|---|---|
| 17 | **Stock management**: quantity, price, part number, **category → subcategory** (14 groups: Engine Parts → Timing Belts, Chains & Kits, Brakes → Brake Pads, Filters, Oils & Fluids…), **brand** and **supplier company** the stock comes from; add and edit parts in the UI; reservation, release of unused parts on rejection |
| 18 | **Minimum stock level**: when stock < min, a supplier request is created automatically |
| 19 | **Multiple suppliers** with different delivery time and price (ZZ Motors, Sassi, EuroParts Import, Caspian Motors Supply and official distributors: Motul, Liqui Moly, Castrol, Mobil, Shell, TotalEnergies Azerbaijan); **part analogs** |
| 20 | **Part requests**: the mechanic asks the warehouse for a part on the inspection page (from the catalog or a new one by name). The warehouse issues it from stock, orders it from a supplier (the request becomes received when the order is delivered, new again when the order is cancelled) or rejects it with a reason. As soon as the part is in the catalog the mechanic adds it to the fault from the request (**Add to fault**); when the part is reserved for that repair the request closes by itself. A `NEW` request can be removed by its author before the warehouse orders it. When the inspection is completed, open requests for parts that are in no fault are closed automatically and the warehouse is asked to cancel their supplier orders. Statuses `NEW` · `ORDERED` · `RECEIVED` · `ISSUED` · `USED` · `REJECTED`; history with search; open requests counter in the menu |

### 💳 Billing & Reports
| # | Feature |
|---|---|
| 21 | **Invoice** = labor + parts; **bonus discount**; **prepayment** for expensive parts; payment status |
| 22 | **Bonuses**: 1 AZN paid = 1 bonus on the client balance when an invoice is paid in full (warranty work earns nothing). The cashier spends them for a discount on an unpaid invoice: 1000 = 5%, 2500 = 10%, 5000 = 15%; the rest stays on the balance, bonuses never expire. The discount can be removed before the first payment and the bonuses go back. Balance and history on the client page, earned bonuses in the invoice PDF and the payment email |
| 23 | **Warranty**: the same fault returning within 30 days is repaired for free |
| 24 | **Reports**: daily/monthly revenue, most frequent faults, most used parts, average repair time, bay utilization |

### ✉️ Client Notifications
| # | Feature |
|---|---|
| 25 | **Emails to the client on every step**: car received, in a bay, estimate ready, works approved, parts ordered or arrived, repair started, car ready, invoice issued, payment received with the earned bonuses, car released, visit cancelled, maintenance due |
| 26 | **Channel by contact data**: email when the client has one, otherwise SMS (logged stub), otherwise skipped; emails are caught by **Mailpit** and never leave the computer |
| 27 | **Retries**: up to 3 attempts, failed messages can be sent again from the admin page |

### 🔔 Staff Notifications
| Role | Notifications in the bell |
|---|---|
| Warehouse | Supplier order placed automatically, supplier order delivered (quantity, stock, available), parts missing for a repair, new part request, requested part arrived, part request removed by the mechanic or closed by the completed inspection |
| Mechanic | New car for inspection, works approved by the client, parts missing, parts arrived and reserved, repair declined, own part request ordered, issued or rejected |
| Cashier | Car is ready, invoice waits for payment |
| Admin | Everything above except new inspections, plus estimates waiting for the client and paid invoices |

The bell in the header shows the unread count, refreshes every 10 seconds, pops up a short message for new ones and opens the related page on click. Opening the list marks it read.

---

## 🏗 Architecture

```mermaid
flowchart TB
    UI["🖥 web<br/>Angular · :4200 dev · :4280 nginx"]
    GW["🛡 api-gateway<br/>Spring Cloud Gateway + JWT + rate limit · :8080"]

    subgraph Services
        REC["🅿️ reception-service · :8081"]
        DIA["🔧 diagnostics-service · :8082"]
        PAR["📦 parts-service · :8083"]
        BIL["💳 billing-service · :8084"]
        NOT["✉️ notification-service · :8085"]
    end

    subgraph Brokers
        K[("Apache Kafka<br/>car-events · repair-events · parts-events · billing-events")]
        M[("Mailpit<br/>SMTP :1025 · UI :8025")]
        R[("RabbitMQ<br/>autoservice.direct")]
    end

    RD[("Redis<br/>rate limits · cache · :6380")]

    subgraph Databases
        D1[(reception_db)]
        D2[(diagnostics_db)]
        D3[(parts_db)]
        D4[(billing_db)]
        D5[(notification_db)]
    end

    UI -- REST --> GW
    UI -. "WebSocket / STOMP" .-> GW
    GW --> REC & DIA & PAR & BIL & NOT
    GW -.-> RD
    REC -.-> RD
    PAR -.-> RD

    REC <--> K
    DIA <--> K
    PAR --> K
    BIL --> K
    K --> NOT
    NOT --> M

    DIA --> R
    R --> PAR
    R --> BIL

    REC --- D1
    DIA --- D2
    PAR --- D3
    BIL --- D4
    NOT --- D5
```

| Service | Port | Broker | Responsibility | Database |
|---|:---:|:---:|---|---|
| **reception-service** | 8081 | Kafka | Clients, cars, visits, bays, waiting queue, maintenance plan and reminders, service history PDF, WebSocket live dashboard | `reception_db` |
| **diagnostics-service** | 8082 | Kafka + RabbitMQ | Inspections, faults, mechanics, client approval, repair statuses, warranty check; sends the parts and billing commands | `diagnostics_db` |
| **parts-service** | 8083 | RabbitMQ + Kafka | Stock, reservations, suppliers, auto-reorder, analogs, part requests | `parts_db` |
| **billing-service** | 8084 | RabbitMQ + Kafka | Estimates, invoices, bonuses, payments, PDF, reports | `billing_db` |
| **notification-service** | 8085 | Kafka | Emails and SMS to clients built from all events, retries, notification history; in-app staff notifications by role | `notification_db` |
| **api-gateway** | 8080 | – | Single entry point, routing, JWT validation, role rules, rate limit, CORS | – |
| **web** | 4200 / 4280 | – | Admin panel (Angular dev server / nginx in Docker and Kubernetes) | – |

---

## 📨 Messaging: Kafka vs RabbitMQ

| | Apache Kafka | RabbitMQ |
|---|---|---|
| **Used for** | **Events**: facts that already happened | **Commands**: tasks that must be done |
| **Consumers** | Many services read the same event | Exactly one worker processes each message |
| **Storage** | Persistent event log, can be **replayed** | Message is removed after **acknowledgment** |
| **Failures** | Consumer re-reads from its offset | Retries with backoff and a **dead-letter queue** |
| **In this project** | Car and repair lifecycle | Reserve parts, calculate invoice, supplier orders |

### Kafka topics

| Topic | Events | Producer | Consumers |
|---|---|---|---|
| `car-events` | `CarArrived` · `CarAssignedToBay` · `VisitCancelled` · `CarReleased` · `MaintenanceDue` | reception | diagnostics, notification |
| `repair-events` | `DiagnosisCompleted` · `EstimateSent` · `EstimateApproved` · `RepairStarted` · `RepairCompleted` | diagnostics | reception, notification |
| `parts-events` | `PartsReserved` · `PartsUnavailable` · `PartsReleased` · `PartsConsumed` · `PartsArrived` · `SupplierOrderPlaced` · `SupplierOrderDelivered` · `PartRequestChanged` | parts | diagnostics, notification |
| `billing-events` | `InvoiceStatusChanged` (issued, partially paid, paid) | billing | reception, notification |

### RabbitMQ queues (exchange `autoservice.direct`)

| Queue | From → To | Purpose |
|---|---|---|
| `parts.reserve.queue` | diagnostics → parts | Hold parts of every fault when the inspection is completed |
| `parts.release.queue` | diagnostics → parts | Return rejected parts to stock (saga compensation) |
| `parts.consume.queue` | diagnostics → parts | Write off used parts when the repair is completed |
| `parts.requests.close.queue` | diagnostics → parts | Inspection completed: open part requests whose part is in no fault are rejected, the warehouse is told to cancel open supplier orders |
| `billing.estimate.queue` | diagnostics → billing | Preliminary estimate once part prices are known after the diagnosis |
| `billing.invoice.queue` | diagnostics → billing | Final invoice for approved works and used parts after the repair |
| `supplier.order.queue` | parts → internal worker | Auto-reorder when available stock drops below the minimum or a repair waits for a part: cheapest supplier for restocking, fastest one when a car is waiting |

> Every queue has a dead-letter queue `*.dlq` and **3 retry attempts with exponential backoff**.

---

## 🧩 Distributed Patterns

| Pattern | Where | How |
|---|---|---|
| 🗄 **Database per service** | All services | 5 separate PostgreSQL databases with their own Flyway migrations, no shared tables; services share only the event and command classes from `common` |
| 🔁 **Saga (choreography)** | diagnostics ↔ parts ↔ billing | Diagnosis → parts on hold → approval: rejected parts released (compensation), approved stay reserved or `WAITING_PARTS` → repair → parts written off |
| ♻️ **Idempotent consumer** | All consumers | `processed_messages` table keyed by `eventId`; parts commands deduplicated in `processed_commands` by `commandId` |
| ☠️ **Dead-letter queue + retry** | RabbitMQ | 3 attempts with backoff (1s → 2s), then `*.dlq` with `x-exception-message`, `x-original-queue`, `x-failed-at`; billing exposes the DLQ and a replay endpoint |
| 🔗 **Correlation ID** | HTTP + Kafka + RabbitMQ | `X-Correlation-Id` header propagated everywhere and written to logs (MDC) |
| 🚦 **Rate limiting** | api-gateway + Redis | Token bucket per user (or IP before login) with `RequestRateLimiter` / `RedisRateLimiter`: 20 requests per second, bursts up to 40, then `429 Too Many Requests` with `X-RateLimit-*` headers. Failed logins counted per IP in Redis: after 5 in a minute the address gets `429` with `Retry-After` |
| ⚡ **Distributed cache** | reception, parts + Redis | Spring Cache with Redis: the service works catalog and the supplier list are read from Redis (JSON, TTL 30 min); creating or editing a supplier evicts the cache. Redis errors only skip the cache, the request still works |
| 🔒 **Pessimistic lock** | billing | The bonus balance row is locked (`SELECT … FOR UPDATE`) while bonuses are spent or credited; a unique key allows only one credit per invoice |
| 📡 **Real-time push** | reception + WebSocket | STOMP over `/ws` through the gateway; every visit or bay change pushes the bay map and counters to all open browsers |

### Saga: approval and parts reservation

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant D as diagnostics
    participant R as RabbitMQ
    participant P as parts
    participant K as Kafka

    D->>R: parts.reserve.queue (pads + discs on hold)
    R->>P: reserve pads and discs
    alt in stock
        P->>K: PartsReserved
    else out of stock
        P->>K: PartsUnavailable
        K->>D: parts MISSING, visit WAITING_PARTS
        P->>R: supplier.order.queue
    end
    Client->>D: approve pads, reject discs
    D->>K: EstimateApproved
    D->>R: parts.release.queue (discs)
    R->>P: release discs (compensation)
    P->>K: PartsReleased
    D->>D: repair IN_REPAIR → REPAIRED
    D->>R: parts.consume.queue
    R->>P: write off pads from stock
    P->>K: PartsConsumed
```

---

## 🛠 Tech Stack Details

### ⚙️ Backend

| Technology | Purpose | Used in |
|---|---|---|
| **Java 21** | Language (records, pattern matching) | All services |
| **Spring Boot 3.5** | Application framework | All services |
| **Spring Web** | REST controllers | All services |
| **Spring Data JPA + Hibernate** | Persistence | All services |
| **PostgreSQL 16** | One database per service | All services |
| **Flyway** | Schema migrations + seed data | All services |
| **Spring Kafka** | Event streaming | reception, diagnostics, parts, billing, notification |
| **Spring AMQP** | RabbitMQ commands | diagnostics, parts, billing |
| **Spring WebSocket + STOMP + SockJS** | Live dashboard: `/topic/bays`, `/topic/stats`, `/topic/queue` | reception |
| **Spring Cloud Gateway** | Routing, CORS, rate limiting (`RequestRateLimiter`) | api-gateway |
| **Redis** + Spring Data Redis | Rate limit buckets, failed login counters, Spring Cache (`@Cacheable` / `@CacheEvict`) | api-gateway, reception, parts |
| **Spring Security + JWT** | Auth; roles `ADMIN` · `MECHANIC` · `WAREHOUSE` · `CASHIER` | api-gateway |
| **Spring Boot Actuator** | Health, liveness, readiness probes | All services |
| **springdoc-openapi** | Swagger UI | All services |
| **MapStruct + Lombok** | DTO mapping, less boilerplate | All services |
| **Bean Validation + @ControllerAdvice** | Input validation, global error handling | All services |
| **OpenHTMLtoPDF** (PDFBox) | Estimate, invoice and service history PDFs rendered from HTML | billing, reception |
| **JUnit 5 · Mockito · Testcontainers** | Unit and integration tests | All services |
| **Maven multi-module** | Build; shared `common` module for events | Whole backend |

### 🎨 Frontend

| Technology | Purpose |
|---|---|
| **Angular** (standalone components) | Admin panel |
| **TypeScript** | Language |
| **RxJS** | `BehaviorSubject` for bay state, `combineLatest` for the dashboard, `debounceTime` + `distinctUntilChanged` + `switchMap` for plate search, `retry` / `catchError`, `takeUntilDestroyed` |
| **@stomp/rx-stomp** | WebSocket client as Observables |
| **Angular Material** | UI components |
| **ngx-charts / Chart.js** | Reports and charts |
| **HttpInterceptor + Route Guards** | JWT, correlation ID, role-based access |

### 🚀 Infrastructure & DevOps

| Technology | Purpose |
|---|---|
| **Docker** | Multi-stage images: one `docker/service.Dockerfile` for every Java service (Maven → layered jar on `eclipse-temurin:21-jre-alpine`, non-root user, health check on `/actuator/health/readiness`), `web/Dockerfile` (Angular build → nginx that serves the app and proxies `/api` and `/ws` to the gateway) |
| **Docker Compose** | Infrastructure by default: Postgres (5 DBs), Kafka (KRaft), Kafka UI, RabbitMQ + Management, Redis, Mailpit. Profile `app` adds the 6 services and the web app, started in order by health checks |
| **Kubernetes (Minikube)** | Namespace `autoservice`; Deployments + Services for the 6 services and the web app (startup, readiness and liveness probes on actuator, init containers that wait for their dependencies, memory limits, zero-downtime rolling updates); StatefulSets + PVC for Postgres and Kafka; RabbitMQ, Redis, Mailpit; ConfigMap + Secret; HPA 1→2 for the gateway and reception; Ingress NGINX; Kustomize |
| **Helm** | Chart `helm/autoservice` renders the same objects as `k8s/`, configured through `values.yaml` (images, resources, probes, HPA, Ingress, every infrastructure part can be switched off); `values-ghcr.yaml` runs the CI images from GHCR; Kafka topics are created by a post-install / post-upgrade hook; pods restart when the ConfigMap changes; HPA waits 3 minutes before scaling up, so JVM start-up does not add pods |
| **GitHub Actions** | `ci.yml`: backend tests (`mvn verify` with Testcontainers), frontend tests and build, Docker Compose config check, Kubernetes manifests and Helm chart check, 7 images built on every push and pushed to GHCR from `main` and `develop` |
| **GHCR** | Container registry |
| **Argo CD** | GitOps: the `autoservice` Application keeps the namespace equal to the Helm chart in Git (auto-sync, self-heal, prune, server-side apply, retries); installed from `argocd/install` (v3.5.8 without Dex, ApplicationSet and notifications, about 280 MB) |

---

## 🚚 Delivery Pipeline

```mermaid
flowchart LR
    DEV["feature/* branch"] -- PR --> SPRINT["sprint/week-*"]
    SPRINT -- PR --> DEVELOP["develop"]
    DEVELOP -- release PR --> MAIN["main"]

    subgraph CI["GitHub Actions · ci.yml"]
        T1["Backend tests<br/>mvn verify + Testcontainers"]
        T2["Frontend tests<br/>Vitest + production build"]
        T3["Compose config"]
        T4["k8s + Helm<br/>kustomize · helm lint · template"]
        IMG["7 images<br/>Buildx + cache"]
        T1 --> IMG
    end

    DEV -. push .-> CI
    DEVELOP -. push .-> CI
    IMG -- "develop / main only" --> GHCR[("GHCR<br/>autoservice-*")]

    MAIN -- "helm/autoservice" --> ARGO["Argo CD<br/>polls every 60 s"]
    SPRINT -. "test week" .-> ARGO
    DEVELOP -. "release check" .-> ARGO
    ARGO -- "sync · self-heal · prune" --> K8S["Minikube<br/>namespace autoservice"]
    GHCR -. "values-ghcr.yaml" .-> K8S
```

| Stage | Tool | Result |
|---|---|---|
| Build and test | GitHub Actions | Every push and pull request: backend and frontend tests, Compose file, Kubernetes manifests and Helm chart checked |
| Package | Docker Buildx → GHCR | Pushes to `develop` and `main` publish 7 images tagged with the commit SHA, the branch and `latest` |
| Describe | Helm chart in Git | `helm/autoservice` is the single description of the deployment: images, resources, probes, HPA, Ingress |
| Deploy | Argo CD | The cluster follows the chart on `main`: a released change is applied within a minute, manual edits in the cluster are reverted |

### Branches and environments

| Branch | Role | What runs it |
|---|---|---|
| `feature/*` | One task | CI on every push |
| `sprint/week-*` | **Test**: the week's work is checked together | CI; Argo CD can point the cluster at the sprint branch for the week |
| `develop` | **Release check**: the sprint merged, checked once more before the release | CI publishes the images; Argo CD points at `develop` for the check |
| `main` | **Production**: only released, checked code | CI publishes the images; Argo CD follows `main` by default |

One Minikube node (5 GB) holds one copy of the system, so the environments share the `autoservice` namespace: Argo CD follows `main`, and for a test or a release check it is pointed at another branch for that time and back to `main` afterwards (commands in [GitOps with Argo CD](#gitops-with-argo-cd)).

---

## 📁 Repository Structure

```
autoservice-system/
├── pom.xml                  # parent POM: versions and plugins
├── common/                  # shared events, topic/queue names, enums
├── services/
│   ├── api-gateway/
│   ├── reception-service/
│   ├── diagnostics-service/
│   ├── parts-service/
│   ├── billing-service/
│   └── notification-service/
├── web/                     # Angular
├── docker/                  # service.Dockerfile, postgres init script
├── docker-compose.yml
├── k8s/                     # Kubernetes manifests (kubectl apply -k k8s)
├── helm/autoservice/        # Helm chart (values.yaml, values-ghcr.yaml)
├── argocd/                  # Argo CD install (Kustomize) and the autoservice Application
├── postman/                 # Postman collection with all API requests
├── .github/workflows/       # CI
└── README.md
```

---

## 🌐 REST API

All endpoints go through the gateway `http://localhost:8080` with the prefix `/api` and the header `Authorization: Bearer <token>`.

<details>
<summary><b>🛡 Auth & roles (api-gateway)</b></summary>

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/auth/login` | Username + password → JWT access token (HS256, 8 h) with `roles` claim |
| `GET` | `/auth/me` | Current user from the token |
| `GET` | `/actuator/gateway/routes` | Routes table (`ADMIN`) |

Demo users: `admin` · `mechanic` · `warehouse` · `cashier`. Passwords and `JWT_SECRET` come from `.env`.

| Area | `ADMIN` | `MECHANIC` | `WAREHOUSE` | `CASHIER` |
|---|:---:|:---:|:---:|:---:|
| Reception: read | ✅ | ✅ | ✅ | ✅ |
| Reception: visits, bays, cancel | ✅ | ❌ | ❌ | ❌ |
| Reception: release car | ✅ | ❌ | ❌ | ✅ |
| Diagnostics: read | ✅ | ✅ | ✅ | ✅ |
| Diagnostics: inspections, faults, repair status | ✅ | ✅ | ❌ | ❌ |
| Diagnostics: client approval, mechanics | ✅ | ❌ | ❌ | ❌ |
| Parts: read | ✅ | ✅ | ✅ | ❌ |
| Parts: create and remove part requests | ✅ | ✅ | ✅ | ❌ |
| Parts: stock, suppliers, orders | ✅ | ❌ | ✅ | ❌ |
| Billing: estimates, invoices, payments, bonuses, PDF | ✅ | ❌ | ❌ | ✅ |
| Client notifications | ✅ | ❌ | ❌ | ❌ |
| Staff notifications (own role) | ✅ | ✅ | ✅ | ✅ |
| Billing: dead letters | ✅ | ❌ | ❌ | ❌ |

- No or invalid token → `401` with `WWW-Authenticate: Bearer`; wrong role → `403`; both as ProblemDetail with the correlation ID.
- The gateway removes `Authorization` and any client-sent `X-User-*` headers, then forwards `X-User-Name`, `X-User-Roles` and `X-Correlation-Id` to the service.
- Service down → `503` ProblemDetail.
- WebSocket `/ws` is routed to reception; the browser cannot send headers in the handshake, so only for `/ws` the token is accepted as `?access_token=` and removed before forwarding.
- Requests are limited per user with Redis (20 per second, bursts up to 40); 5 failed logins in a minute from one IP give `429`.
- CORS allows `http://localhost:4200` by default; Docker Compose and Kubernetes set their own origins with `CORS_ALLOWED_ORIGINS`.
</details>

<details>
<summary><b>🅿️ Reception</b></summary>

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/reception/visits` | Register car arrival: `REPAIR` with a complaint or `SERVICE` with ordered works and chosen products |
| `GET` | `/reception/service-works` | Catalog of service works with the part categories to choose products for |
| `GET` | `/reception/visits?status=` | Visits filtered by status |
| `POST` | `/reception/visits/{id}/cancel` | Cancel visit before inspection |
| `POST` | `/reception/visits/{id}/release` | Release car to client, free the bay; done works need a paid invoice |
| `GET` | `/reception/queue` | Waiting queue with positions and waiting time |
| `GET` | `/reception/cars/in-service` | Count + list of cars in service |
| `GET` | `/reception/cars?plate=` | Search cars by part of the plate, up to 10 |
| `GET` | `/reception/cars/overview` | All cars with owner, visit count, last visit and its status, newest visit first (admin, cashier) |
| `GET` | `/reception/cars/{plate}/history` | Visit history and plate history by plate or VIN |
| `GET` | `/reception/cars/{plate}/history/pdf` | Service history PDF of the car |
| `GET` · `PUT` | `/reception/cars/{plate}/maintenance` | Maintenance plan: oil interval, last done mileage and date per work, due and overdue works |
| `POST` | `/reception/maintenance/reminders/run` | Run the reminder job now instead of waiting for 09:00 (admin) |
| `GET` | `/reception/cars/vin/{vin}` | Car by VIN, used at reception to detect a plate change |
| `GET` | `/reception/clients/overview` | Clients with cars, visit count and last visit, newest visit first (admin) |
| `GET` | `/reception/clients/{id}/history` | Client, cars and all visits (admin) |
| `PUT` | `/reception/clients/{id}` | Edit client name, phone and email; 409 if the phone belongs to another client |
| `CRUD` | `/reception/bays` | Manage service bays |
| `PATCH` | `/reception/bays/{id}/status` | Change bay status |
| `GET` | `/reception/live-board` | Bay map + cars-in-service counter snapshot |
| `WS` | `/ws?access_token=` (STOMP, via gateway) | Live updates: `/topic/bays`, `/topic/cars-in-service`; snapshot on subscribe: `/app/bays`, `/app/cars-in-service` |
</details>

<details>
<summary><b>🔧 Diagnostics</b></summary>

| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/diagnostics/inspections` | Start inspection, least loaded inspector |
| `GET` | `/diagnostics/inspections?status=` | Inspections filtered by status |
| `GET` | `/diagnostics/inspections/{id}` | Inspection with faults, CRITICAL first |
| `POST` | `/diagnostics/inspections/{id}/faults` | Record fault with `partGroup` / `partCategory`, mechanic by the specialization of the group |
| `POST` | `/diagnostics/inspections/{id}/faults/{faultId}/parts` | Add a part to a recorded fault while in progress, the quantity grows for the same part |
| `DELETE` | `/diagnostics/inspections/{id}/faults/{faultId}` | Remove fault while in progress |
| `POST` | `/diagnostics/inspections/{id}/complete` | Complete inspection |
| `GET` | `/diagnostics/visits/works?visitIds=` | Inspections and faults of several visits at once |
| `GET` | `/diagnostics/visits/{id}/inspection` | Inspection of a visit |
| `GET` | `/diagnostics/visits/{id}/faults` | Faults of a visit |
| `POST` | `/diagnostics/visits/{id}/approval` | Client approval per fault |
| `PATCH` | `/diagnostics/visits/{id}/status` | Start / complete repair |
| `GET` | `/diagnostics/mechanics?specialization=` | Mechanics and workload |
| `POST` | `/diagnostics/mechanics` | Hire mechanic |
| `PATCH` | `/diagnostics/mechanics/{id}/active` | Activate / deactivate mechanic |
</details>

<details>
<summary><b>📦 Parts</b></summary>

| Method | Endpoint | Description |
|---|---|---|
| `CRUD` | `/parts?group=&category=&brand=` | Spare parts with category, subcategory, brand, supplier, price, stock, reserved and available quantity |
| `GET` | `/parts/categories` | Categories with their subcategories |
| `GET` | `/parts/number/{partNumber}` | Spare part by part number |
| `PATCH` | `/parts/{id}/stock` | Delivery (+) or write-off (−) |
| `GET` | `/parts/reservations?status=` | Reservations |
| `GET` | `/parts/reservations/visit/{visitId}` | Reservation of a visit |
| `GET` | `/parts/low-stock` | Parts below minimum level |
| `GET` · `POST` · `DELETE` | `/parts/{id}/analogs[/{analogId}]` | Part analogs, linked in both directions |
| `GET` · `PUT` · `DELETE` | `/parts/{id}/suppliers[/{supplierId}]` | Supplier offers for a part: price and delivery days |
| `GET` · `POST` · `PUT` | `/parts/suppliers` | Suppliers |
| `GET` · `POST` | `/parts/supplier-orders?status=` | Supplier orders, automatic and manual |
| `POST` | `/parts/supplier-orders/new-part` | Order a part that is not in the catalog yet: it is added with zero stock and ordered |
| `POST` | `/parts/supplier-orders/{id}/deliver` | Delivery: stock grows, waiting repairs get their parts (`PartsArrived`) |
| `POST` | `/parts/supplier-orders/{id}/cancel` | Cancel open order |
| `GET` · `POST` | `/parts/requests?status=&visitId=` | Part requests from mechanics; mechanics can create them |
| `GET` | `/parts/requests/counts` | Number of requests per status |
| `POST` | `/parts/requests/{id}/order` | Link an open supplier order, status `ORDERED` |
| `POST` | `/parts/requests/{id}/receive` · `/issue` · `/reject` | Received, issued to the mechanic (needs stock), rejected with a reason |
| `DELETE` | `/parts/requests/{id}` | Remove a `NEW` request: its author, admin or warehouse |
</details>

<details>
<summary><b>💳 Billing</b></summary>

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/billing/estimates` | All estimates |
| `GET` | `/billing/estimates/{visitId}` | Preliminary estimate |
| `GET` | `/billing/invoices?status=&clientId=` | Invoices: `UNPAID` · `PARTIALLY_PAID` · `PAID`, optionally of one client |
| `GET` | `/billing/invoices/{visitId}` | Final invoice with payments |
| `POST` | `/billing/invoices/{id}/pay` | Full or partial payment: `CASH` · `CARD` · `TRANSFER` |
| `POST` | `/billing/estimates/{visitId}/prepay` | Prepayment for expensive parts, carried over to the invoice |
| `POST` · `DELETE` | `/billing/invoices/{id}/bonus` | Spend client bonuses for a 5 / 10 / 15% discount; remove it before the first payment and give the bonuses back |
| `GET` | `/billing/bonuses/{clientId}` | Bonus balance, current tier and history |
| `GET` | `/billing/estimates/{visitId}/pdf` · `/billing/invoices/{visitId}/pdf` | PDF: client, car, engine, works, parts, discount, warranty, payments |
| `GET` | `/billing/dead-letters` | Failed billing commands per dead-letter queue |
| `POST` | `/billing/dead-letters/{queue}/replay?limit=` | Move failed commands back to the work queue |
| `GET` | `/billing/reports?from=&to=` | Report for a period (default last 30 days, max 366): revenue per day and month, payment methods, most frequent faults, most used parts, average repair time, bay utilization, discounts, warranty, outstanding |
</details>

<details>
<summary><b>✉️ Notifications (ADMIN)</b></summary>

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/notifications?visitId=&clientId=&status=` | Notifications sent to clients, newest first: `PENDING` · `SENT` · `FAILED` · `SKIPPED` |
| `GET` | `/notifications/{id}` | Notification with the full text |
| `POST` | `/notifications/{id}/retry` | Send a failed notification again |
| `GET` | `/notifications/staff` | Staff inbox of the current user (by role): latest 30 and the unread count |
| `POST` | `/notifications/staff/read` | Mark the staff inbox as read |
</details>

---

## 🎬 Demo Scenario

| Step | What happens | Where to see it |
|:---:|---|---|
| 1 | 🚗 **Toyota** arrives: *"squeak when braking"*. It gets **Bay 3**, the counter goes **5 → 6** | Dashboard in **two** browser windows |
| 2 | 🔍 Mechanic finds **worn brake pads + discs** | Inspection page |
| 3 | 📝 Estimate sent; client **approves pads, rejects discs**, so the discs are released (compensation) | Approval page, RabbitMQ UI |
| 4 | 📦 Pads reserved; **filter out of stock** → `WAITING_PARTS` + auto supplier request | Warehouse page, Kafka UI |
| 5 | 🔧 Parts arrive → `IN_REPAIR` → `RepairCompleted` | Car details timeline |
| 6 | 💳 Invoice: labor + parts − bonus discount → paid → `CarReleased`. The bay is free and the **next car from the queue takes it automatically** | Invoices page, dashboard |
| 7 | ☠️ A failing message lands in the **DLQ** | RabbitMQ Management UI |
| 8 | 🛢 **Golf** comes for service: oil change with **Castrol EDGE 5W-30** + **Mahle** filter, spark plugs, alignment. Works are approved in advance, parts reserved, invoice says *"Ordered by client"* | Register arrival → Service, inspection page, invoice PDF |

---

## 🚀 Getting Started

### Prerequisites

| Tool | Version |
|---|---|
| JDK | 21 |
| Maven | 3.9+ |
| Docker Desktop | latest |
| Node.js | 22.22.3+ or 24.15+ (Angular 22) |
| Minikube + kubectl + Helm | latest |


### Run infrastructure

```bash
cp .env.example .env
docker compose up -d
```

An existing `.env` needs the new line `REDIS_PASSWORD=...` (see `.env.example`), otherwise `docker compose` stops with "Set REDIS_PASSWORD in .env". Look into Redis with `docker exec -it autoservice-redis redis-cli -a <password> --scan --pattern "autoservice:*"`.

| Service | URL | Credentials |
|---|---|---|
| Kafka UI | http://localhost:8090 | – |
| RabbitMQ Management | http://localhost:15672 | from `.env` |
| PostgreSQL | `localhost:5433` | from `.env` |
| Kafka (from host) | `localhost:9092` | – |
| Mailpit (client emails) | http://localhost:8025 | – |
| Redis | `localhost:6380` (container port 6379) | `REDIS_PASSWORD` from `.env` |

`postgres-init` creates any missing database on every start, so a new service database (for example `notification_db`) also appears in an existing Postgres volume.

### Run services

```bash
mvn install -DskipTests
mvn -pl services/reception-service spring-boot:run
mvn -pl services/diagnostics-service spring-boot:run
mvn -pl services/parts-service spring-boot:run
mvn -pl services/billing-service spring-boot:run
mvn -pl services/notification-service spring-boot:run
mvn -pl services/api-gateway spring-boot:run
```

| Service | Swagger UI | Health |
|---|---|---|
| reception-service | http://localhost:8081/swagger-ui.html | http://localhost:8081/actuator/health |
| diagnostics-service | http://localhost:8082/swagger-ui.html | http://localhost:8082/actuator/health |
| parts-service | http://localhost:8083/swagger-ui.html | http://localhost:8083/actuator/health |
| billing-service | http://localhost:8084/swagger-ui.html | http://localhost:8084/actuator/health |
| notification-service | http://localhost:8085/swagger-ui.html | http://localhost:8085/actuator/health |
| api-gateway | http://localhost:8080/swagger-ui.html | http://localhost:8080/actuator/health |

### Run web

```bash
cd web
npm ci
npm start
```

Open http://localhost:4200 and sign in as `admin`, `mechanic`, `warehouse` or `cashier` (passwords from `.env`). The dev server proxies `/api` to the gateway on `:8080`.

| What | How |
|---|---|
| Login | `POST /api/auth/login`, session (token, user, expiry) kept in `localStorage`, shared between tabs |
| HTTP interceptors | `Authorization: Bearer` + `X-Correlation-Id` on every `/api` call; `retry` for GET on network/5xx gateway errors; `401` → sign out, other errors → snackbar with the ProblemDetail message |
| Guards | `authGuard` → `/login?returnUrl=`, `guestGuard` keeps signed-in users away from login, `roleGuard` → `/forbidden` |
| Menu by role | `ADMIN` all sections; `MECHANIC` Diagnostics; `WAREHOUSE` Warehouse; `CASHIER` Reception, Billing |
| Session expiry | Automatic sign-out when the JWT expires |
| Live bay map | `@stomp/rx-stomp` over `/ws`: snapshot on subscribe + `/topic` pushes kept in `BehaviorSubject`s, `combineLatest` of bays, counters and waiting queue, auto reconnect, "Live / Offline" indicator; the dashboard tables reload on every push |
| Reception pages | Visits list with status tabs, live refresh, release / cancel (with reason) from the row menu; arrival form that finds a returning car by plate and fills the car and owner; car history with plate search (`debounceTime` + `distinctUntilChanged` + `switchMap` + autocomplete) |
| Diagnostics pages | Inspections list by status; inspection page: record faults with parts from the catalog (warranty marked automatically), complete inspection, client approval per fault with the billing estimate, start and complete repair |
| Warehouse pages | Spare parts with stock level bar and status tabs, receive delivery / write off / order from a supplier (offers with price and delivery days); supplier orders with receive and cancel |
| Billing pages | Invoices and estimates with status tabs and totals, payment and prepayment dialog (cash, card, transfer; recorded only), PDF opened in a new tab; reports with Chart.js: revenue per day and month, payment methods, frequent faults, bay utilization, most used parts |
| Client pages | Clients list, client page with cars, service history, invoices, bonuses and notifications; car page with the maintenance plan and the service history PDF |
| Tests | `npm test` (Vitest): auth, guards, interceptors, page helpers, bonus and maintenance helpers |

### Run everything in Docker

```bash
docker compose --profile app up -d --build
```

The first build takes a few minutes. Open http://localhost:4280 (the web app in nginx) or call the gateway on http://localhost:8080. Ports can be changed with `WEB_HOST_PORT` and `GATEWAY_HOST_PORT` in `.env`. `docker compose up -d` without the profile still starts only the infrastructure, for running the services from the IDE. Stop with `docker compose --profile app down`.

| Image | Size |
|---|---|
| reception, parts, billing, diagnostics, notification | ~450–490 MB |
| api-gateway | ~400 MB |
| web (nginx) | ~95 MB |

### Tests

```bash
mvn verify
cd web && npm test
```

| Kind | What is checked |
|---|---|
| Unit (JUnit 5, Mockito) | Maintenance plan rules, bonus earning and spending, closing and removing part requests, client and staff notification texts, rate limit keys, parts needed for faults |
| Integration (Testcontainers, PostgreSQL 16) | For every service with a database: all Flyway migrations apply on a real Postgres and match the JPA entities (`ddl-auto=validate`), seed data and repository queries, database constraints (one bonus credit per invoice, no negative balance, allowed oil intervals) |
| Frontend (Vitest) | Auth, guards, interceptors, page helpers, bonus and maintenance helpers |

The integration tests need Docker and are skipped without it. Docker Engine 29 accepts only newer API versions, so the build passes `api.version=1.44` to Testcontainers (`docker.api.version` in the parent POM).

### Run in Kubernetes (Minikube)

The manifests in `k8s/` run the whole system in one Minikube node with 5 GB of memory (about 4 GB used).

```bash
minikube start --driver=docker --cpus=4 --memory=5g
minikube addons enable ingress
minikube addons enable metrics-server
```

Build the images and load them into the cluster (Minikube uses containerd, the images are not pulled from a registry):

```bash
docker compose --profile app build
for i in reception-service diagnostics-service parts-service billing-service notification-service api-gateway web; do minikube image load autoservice/$i:local; done
```

In Windows `cmd` the loop is `for %i in (reception-service diagnostics-service parts-service billing-service notification-service api-gateway web) do minikube image load autoservice/%i:local`.

Create the secret from `.env` (it is never committed) and deploy:

```bash
kubectl apply -f k8s/namespace.yaml
kubectl -n autoservice create secret generic autoservice-secrets --from-env-file=.env
kubectl apply -k k8s
kubectl -n autoservice get pods -w
```

All pods are ready after about 2–3 minutes. Open the app through the Ingress:

```bash
minikube tunnel
```

Keep it running (on Windows in a terminal started as administrator) and open http://127.0.0.1. Without the tunnel: `kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8088:80` and http://localhost:8088.

| What | Command |
|---|---|
| Mailpit | `kubectl -n autoservice port-forward svc/mailpit 8025:8025` → http://localhost:8025 |
| RabbitMQ Management | `kubectl -n autoservice port-forward svc/rabbitmq 15672:15672` → http://localhost:15672 |
| Resource usage | `kubectl -n autoservice top pods` |
| Autoscaling | `kubectl -n autoservice get hpa` (gateway and reception scale to 2 pods above 70% CPU) |
| New image version | `minikube image load autoservice/<name>:local`, then `kubectl -n autoservice rollout restart deploy/<name>` |
| Stop / start | `minikube stop` / `minikube start` (data in the PVCs stays) |
| Remove everything | `kubectl delete namespace autoservice` |

| Resource | Kind | Memory limit |
|---|---|---|
| reception, diagnostics, parts, billing, notification, api-gateway | Deployment, `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=55` | 640 Mi each |
| postgres (5 databases created on first start) | StatefulSet + 2 Gi PVC | 384 Mi |
| kafka (KRaft, topics created by the `kafka-topics` Job) | StatefulSet + 1 Gi PVC | 768 Mi |
| rabbitmq | Deployment | 512 Mi |
| redis | Deployment | 128 Mi |
| mailpit | Deployment | 128 Mi |
| web (nginx, proxies `/api` and `/ws` to the gateway) | Deployment | 96 Mi |

### Run with Helm

The chart deploys the same system as `k8s/` and is the recommended way: one release, versioned upgrades and rollbacks. Prepare Minikube and the images as in the previous section, then:

```bash
kubectl create namespace autoservice
kubectl -n autoservice create secret generic autoservice-secrets --from-env-file=.env
helm install autoservice helm/autoservice -n autoservice
kubectl -n autoservice get pods -w
```

| What | Command |
|---|---|
| Change a value | `helm upgrade autoservice helm/autoservice -n autoservice --set autoscaling.maxReplicas=3` |
| History | `helm history autoservice -n autoservice` |
| Roll back | `helm rollback autoservice <revision> -n autoservice` |
| Images from GHCR (built by CI) | `kubectl -n autoservice create secret docker-registry ghcr-pull --docker-server=ghcr.io --docker-username=<user> --docker-password=<token with read:packages>`, then `helm upgrade autoservice helm/autoservice -n autoservice -f helm/autoservice/values-ghcr.yaml` |
| Render without installing | `helm template autoservice helm/autoservice -n autoservice` |
| Remove | `helm uninstall autoservice -n autoservice` (the PVCs with the data stay until the namespace is deleted) |

| Value | Default | Meaning |
|---|---|---|
| `image.registry` / `image.namePrefix` / `image.tag` | `autoservice` / – / `local` | Image name `<registry>/<namePrefix><service>:<tag>` |
| `existingSecret` | `autoservice-secrets` | Secret with the `.env` values, never part of the chart |
| `services.<name>.resources`, `.dependsOn`, `.autoscaling` | see `values.yaml` | Per service limits, dependencies the init container waits for, HPA on/off |
| `autoscaling.minReplicas` / `maxReplicas` / `targetCPUUtilizationPercentage` | 1 / 2 / 70 | HPA for the gateway and reception; `maxReplicas: 0` turns it off and the Deployments get `replicas: 1` |
| `postgres.enabled`, `kafka.enabled`, `rabbitmq.enabled`, `redis.enabled`, `mailpit.enabled` | true | Switch off a part to use an external service instead |
| `ingress.enabled` / `ingress.host` | true / – | Ingress NGINX in front of the web app |

A deployment made earlier with `kubectl apply -k k8s` can be taken over without losing data: annotate its objects with `meta.helm.sh/release-name=autoservice` and `meta.helm.sh/release-namespace=autoservice`, label them `app.kubernetes.io/managed-by=Helm`, delete the finished `kafka-topics` Job and run `helm install ... --force-conflicts`. The StatefulSets keep their PVCs, because the chart uses the same names.

### GitOps with Argo CD

Argo CD runs inside the cluster and keeps the `autoservice` namespace equal to the chart `helm/autoservice` in Git. A push that changes the chart or `values.yaml` reaches the cluster within a minute; manual changes in the cluster are reverted (self-heal); objects removed from the chart are deleted (prune).

```
git push ──► GitHub (helm/autoservice) ◄── Argo CD polls every 60 s ──► namespace autoservice
```

Install Argo CD (after Minikube and the images, see above):

```bash
kubectl apply --server-side -k argocd/install
kubectl -n argocd rollout status statefulset/argocd-application-controller
```

The repository is private, so Argo CD needs a read-only GitHub token (fine-grained, only this repository, Contents: Read-only). It is stored only in the cluster:

```bash
kubectl -n argocd create secret generic autoservice-repo --from-literal=type=git --from-literal=url=https://github.com/RehimMammadov/autoservice-system.git --from-literal=username=<github user> --from-literal=password=<token>
kubectl -n argocd label secret autoservice-repo argocd.argoproj.io/secret-type=repository
```

Create the application secret from `.env` (as for Helm) and the Application:

```bash
kubectl create namespace autoservice
kubectl -n autoservice create secret generic autoservice-secrets --from-env-file=.env
kubectl apply -f argocd/application.yaml
```

The Application follows `main` (production). For a test week or a release check, point it at another branch and back afterwards:

| Stage | Command |
|---|---|
| Test the sprint | `kubectl -n argocd patch application autoservice --type merge -p '{"spec":{"source":{"targetRevision":"sprint/week-08"}}}'` |
| Release check | `kubectl -n argocd patch application autoservice --type merge -p '{"spec":{"source":{"targetRevision":"develop"}}}'` |
| Back to production | `kubectl apply -f argocd/application.yaml` |
| Which branch is deployed | `kubectl -n argocd get application autoservice -o jsonpath="{.spec.source.targetRevision} {.status.sync.revision}"` |

| What | Command |
|---|---|
| Web UI | `kubectl -n argocd port-forward svc/argocd-server 8081:80` → http://localhost:8081, user `admin` |
| Initial admin password | `kubectl -n argocd get secret argocd-initial-admin-secret -o jsonpath="{.data.password}"` and decode it from Base64 |
| Status | `kubectl -n argocd get application autoservice` (SYNC STATUS, HEALTH STATUS) |
| Resources and their state | `kubectl -n argocd get application autoservice -o jsonpath="{range .status.resources[*]}{.kind}/{.name} {.status} {.health.status}{'\n'}{end}"` |
| Sync now | `kubectl -n argocd patch application autoservice --type merge -p '{"operation":{"sync":{}}}'` |

A release installed earlier with Helm is taken over without restarts: the chart renders the same objects, Argo CD adds its tracking annotation on the first sync, and the Helm records (`kubectl -n autoservice delete secret -l owner=helm,name=autoservice`) are removed so that only Argo CD manages the namespace. Deleting the Application leaves the running system in place (no finalizer).

### CI

`.github/workflows/ci.yml` runs on every push to `main`, `develop`, `sprint/**`, `feature/**` and on pull requests:

| Job | Steps |
|---|---|
| Backend tests | JDK 21, `mvn -B verify` (unit + Testcontainers), test reports uploaded on failure |
| Frontend tests | Node 24, `npm ci`, `ng test`, production build |
| Docker Compose config | `docker compose config` with and without the `app` profile |
| Kubernetes manifests and Helm chart | `kubectl kustomize` for `k8s/` and `argocd/install`, `helm lint` with both values files, `helm template` |
| Images | 7 images built with Buildx and the GitHub Actions cache; pushed to `ghcr.io/<owner>/autoservice-<name>` with the commit SHA, branch and `latest` tags only on pushes to `main` and `develop` |

### Commit convention

[Conventional Commits](https://www.conventionalcommits.org/): `feat(scope):` · `chore:` · `test:` · `build:` · `ci:` · `deploy(k8s):` · `docs:`


<div align="center">

**Author:** `Rahim Mammadov` · Distributed Systems Final Project· 2026

</div>
