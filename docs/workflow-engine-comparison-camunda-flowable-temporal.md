# Workflow Engine Comparison: Camunda vs Flowable vs Temporal

**Prepared for:** EthiopiaOne ServiceFlow Platform
**Topic:** Enterprise Process Orchestration engine selection
**Date:** September 2026
**Scope:** Compare three leading workflow/process engines across architecture, modeling, runtime, deployment, and public-sector suitability.

---

## 1. Executive Summary

Camunda, Flowable, and Temporal represent **three fundamentally different philosophies** for automating business processes:

- **Camunda 8** (Zeebe) — a **BPMN-native, cloud-native, message-driven** process engine. Best for *structured, auditable, human-in-the-loop workflows* modeled visually in BPMN.
- **Flowable** — a **lightweight, embeddable** BPMN/Workflow engine (fork of the original Activiti). Best for *embedding workflow inside an existing Spring/Java application* with minimal infrastructure.
- **Temporal** — a **durable-execution / orchestration** framework (not BPMN). Best for *long-running, code-first, fault-tolerant backend pipelines* where developers write workflows as plain code/Java methods.

For a **public-sector service platform** like EthiopiaOne ServiceFlow — which needs **human task approval chains, role-based worklists, correction loops, notifications, and auditability** — **Camunda 8 is the most appropriate fit.** This document justifies that recommendation and provides the evidence to revisit it later if requirements shift.

---

## 2. At-a-Glance Comparison

| Dimension | Camunda 8 (Zeebe) | Flowable | Temporal |
|---|---|---|---|
| **Primary model** | BPMN (visual) + DMN (decisions) | BPMN + CMMN + DMN (visual) | Code-first (Java/SDK methods) |
| **Engine style** | External, cloud-native, distributed | Embeddable library / app | External service, durable execution |
| **Human tasks** | Native (`zeebe:userTask`, candidateGroups) | Native (user tasks, groups) | **Not BPMN** — human tasks are often apps/workflows you build |
| **Decisions** | Native DMN | Native DMN | No native DMN (encode rules in code) |
| **Communication** | Message/event broker (pull/push jobs) | In-process calls / REST | Task queue, deterministic replay |
| **State** | Event-sourced, replicated, partition-based | DB-backed (tables in your DB) | Event history in Temporal store |
| **Scale model** | Horizontal, partition sharding | Vertical / DB-bound | Highly scalable, horizontally |
| **Spring Boot fit** | Starter (`spring-boot-starter-camunda-sdk`) | `flowable-spring-boot-starter` | `temporal-spring-boot-starter` |
| **Observability** | Operate web UI, metrics, Zeebe records | Admin UI, REST | Web UI, metrics, code-based tracing |
| **License (vendor)** | Camunda 8 (SaaS/self-managed; commercial + community) | Flowable (commercial + open core) | Temporal (Temporal Cloud / self-host; MIT for Temporal server) |
| **Community/ecosystem** | Very large, BPMN-first | Large (Activiti lineage) | Very large, code-first/SRE culture |

---

## 3. Architectural Philosophy (the core difference)

### 3.1 Camunda 8 — BPMN-native, message-driven, cloud-native
- **Zeebe** is an event-sourced, distributed workflow engine. Workflows run as a stream of commands/events partitioned across brokers (like a Kafka-style log, not a relational DB).
- **Asynchronous, non-blocking, horizontal scale.** Each partition can process many instances; the engine pushes work to **job workers** and **user task records**.
- **Model-as-code repository:** BPMN files are versioned and deployed; the platform stays *model-driven*.
- **Best for:** structured, human-approval, auditable processes — exactly the passport / driving-license / business-registration flows.

### 3.2 Flowable — embeddable, lightweight, process-anywhere
- Runs **inside your JVM/Spring app** as a library (or standalone server). State lives in **your relational database** (ACID via JPA).
- Very fast to ingest (in-process), easy to start; *low infrastructure footprint*.
- **Best for:** embedding a workflow inside one application where the same DB is shared and you don't want a separate engine cluster.

### 3.3 Temporal — durable execution / orchestration of code
- **Not a BPMN engine.** You write a workflow as a **Java method** annotated with `@WorkflowMethod`; the engine guarantees it runs *to completion*, **deterministically replayed**, surviving crashes/restarts.
- Every step is recorded as an **event history**; a **Worker** executes activity code; the Temporal server coordinates.
- **Best for:** long-running, code-heavy backend pipelines (data processing, multi-service sagas, retries, cron jobs), where the "process" is code, not a diagram.

---

## 4. Detailed Comparison by Capability

### 4.1 Process Modeling & Notation

| | Camunda 8 | Flowable | Temporal |
|---|---|---|---|
| Notation | BPMN 2.0 (subset), DMN 1.3 | BPMN 2.0 (full), CMMN, DMN | None (code) |
| Modeler | Camunda Modeler (desktop) + Web | Flowable Modeler / Design | N/A (IDE code only) |
| Versioning of model | Yes, deploy-time versions | Yes | Version your code |
| Business-friendly diagram | Yes — the diagram IS the process | Yes | No diagram |
| DMN decisions | Yes | Yes | No (code rules) |
| Human tasks (worklists) | Yes (`candidateGroups`, assignee) | Yes (groups/tasks) | Manual (build your own task app) |
| Escalation / timers | Yes (timer/boundary events) | Yes | Yes (timers, `sleep`, schedule) |

**Public-sector takeaway:** BPMN is the *lingua franca* for documented, auditable public processes. Camunda and Flowable speak BPMN; **Temporal does not**, so a public-sector "process" would be code, not a reviewable diagram.

### 4.2 Runtime & State Management

| | Camunda 8 | Flowable | Temporal |
|---|---|---|---|
| State store | Zeebe event log (brokers) | Relational DB (tables) | Temporal history store |
| Transaction model | Command/event, sagas | ACID in one DB | Deterministic replay |
| Scaling | Horizontal (partitions) | Vertical / DB | Horizontal |
| Long-running support | Excellent (event logs) | Good (DB) | Excellent (durable) |
| Idempotency / retries | Job retries, backoff built-in | Retries via job definitions | Explicit retry policies |
| Hot reload of model | New version on deploy | New version/deploy | Not applicable |

### 4.3 Spring Boot Integration

**Camunda 8:**
```xml
<dependency>
  <groupId>io.camunda</groupId>
  <artifactId>spring-boot-starter-camunda-sdk</artifactId>
  <version>8.6.19</version>
</dependency>
```
```yaml
camunda.client:
  mode: self-managed
  zeebe.enabled: true
camunda.zeebe.client:
  broker.gateway-address: ${ZEEBE_GATEWAY:camunda:26500}
```
- Auto-provisions a `ZeebeClient`, supports `@JobWorker`-style handlers, config properties, metrics.

**Flowable:**
```xml
<dependency>
  <groupId>org.flowable</groupId>
  <artifactId>flowable-spring-boot-starter</artifactId>
  <version>7.1.0</version>
</dependency>
```
- Auto-configures `RuntimeService`, `TaskService`, tables in your DB; beans injected directly; runs synchronously within the app.

**Temporal:**
```xml
<dependency>
  <groupId>io.temporal</groupId>
  <artifactId>temporal-sdk</artifactId>
</dependency>
```
```yaml
temporal:
  connection:
    target: localhost:7233
```
- You define `Workflow` interfaces + `Worker`; wire with `@TemporalActivity`.

### 4.4 Human-in-the-Loop (the decisive factor for public services)

**Camunda 8 (native, first-class):**
```java
// Claim/complete a user task
zeebe.newCompleteCommand(userTaskKey).variables(Map.of("docValid", true)).send();
```
- `candidateGroups="REVIEWER,SUPERVISOR"` — role-based assignment out of the box.
- Worklist, claim, complete, delegate — all engine-native.

**Flowable (native, first-class):**
```java
taskService.complete(taskId, taskVariables);
```
- Groups, assignees, task listeners, delegation built in.

**Temporal (NOT native):**
- There is **no built-in "task inbox."** You model the human step as a `Workflow.await()`/signal or an activity that waits, then you must **build your own task list app, role model, and approval UI** on top.
- This is significant extra work for a human-approval-heavy platform.

**Conclusion:** If your platform is citizen → officer approval chains with role-based worklists, **Camunda or Flowable** are the correct fits; Temporal would require you to re-implement the worklist/role/audit layer.

---

## 5. Public-Sector Fit Assessment (EthiopiaOne ServiceFlow)

### 5.1 Requirements from this platform
- Multi-service BPMN orchestration (passport, driving license, business registration, National ID…)
- Service *types* (new/renew/lost/emergency) routed inside one model
- Human **approval chains** with role-based assignment (RECEPTIONIST → REVIEWER → PAYMENT → SUPERVISOR)
- **Correction loop** (official returns → citizen resubmits)
- Email notifications at decision points
- Deploy-time BPMN metadata extraction (roles, task names, forms)
- **Auditability** (who decided what, when — notes/decision thread)
- Config-driven addition of new services (no per-service engine code)

### 5.2 Scoring (1–5)

| Requirement | Camunda 8 | Flowable | Temporal |
|---|---|---|---|
| BPMN modeling & visual audit | 5 | 5 | 1 |
| Human task worklists + roles | 5 | 5 | 2 |
| Correction/return loops | 5 | 5 | 2 |
| Email/notification at decisions | 5 | 5 | 3 (via code) |
| Deploy-time model metadata | 5 (Zeebe records) | 4 | 1 |
| Audit trail | 5 | 4 | 4 (event history) |
| Scalability / cloud-native | 5 | 3 | 5 |
| Low infra footprint / embeddability | 3 | 5 | 3 |
| Spring Boot DX | 5 | 5 | 4 |
| DMN decision rules | 5 | 5 | 1 |
| **TOTAL (weighted toward human/audit)** | **≈48** | **≈46** | **≈22** |

### 5.3 Verdict
**Camunda 8 is the recommended engine** for EthiopiaOne ServiceFlow because it offers the **best balance of native human-task workflow, BPMN/DMN modeling, auditability, and cloud-native scalability** — all of which this platform needs. It also matches the current codebase (already uses `spring-boot-starter-camunda-sdk` 8.6.19).

Consider **Flowable** only if the organization wanted to **avoid running a separate engine** and preferred to embed workflow inside the same Spring Boot artifacts with the DB of record.

Consider **Temporal** only if the dominant workload shifts away from structured human approval toward **heavy, code-first backend pipelines** (e.g., mass data reconciliation, cross-agency event processing) — potentially as a *complement* to Camunda, not a replacement.

---

## 6. Migration / Coexistence Strategy

- **Keep Camunda 8 as the primary orchestration engine** for citizen-facing structured workflows.
- **Use Spring Boot + a generic worker layer** (already present: `SimulationServiceTaskHandler`, `SendApplicationEmailHandler`) as the integration seam — this isolates engine-specifics and makes swapping/adding engine adapters easier behind the `WorkflowEngine` port.
- **If a code-heavy pipeline emerges** (e.g., overnight tax reconciliation across thousands of records), **evaluate Temporal as a separate, complementary system** for those jobs — do not re-platform the citizen workflows.
- **Maintain the abstraction** (`WorkflowEngine` port) so the choice remains reversible and testable (mock engines for tests).

---

## 7. Recommendations & Next Steps

1. **Proceed with Camunda 8** for citizen service orchestration (already in place).
2. **Formalize a `WorkflowEngine` port** (application-side interface) so engine vendor is swappable; keep engines behind adapters.
3. **Add automated BPMN/DMN lint** at build/CI to catch model bugs before deploy (the class of issues already encountered — FEEL errors, undeployed forms).
4. **Document a decision record (ADR)** capturing this comparison and the Camunda choice, so future engineers understand *why*.
5. **Revisit only if** a dominant code-first pipeline workload emerges; then scope Temporal as complementary.

---

## 8. Appendix — Quick Reference

| Term | Meaning |
|---|---|
| BPMN | Business Process Model & Notation — diagram-based process modeling standard |
| CMMN | Case Management Model & Notation (Flowable; Camunda 8 does not fully support) |
| DMN | Decision Model & Notation — table-based decision rules |
| User Task | A step assigned to a human (worklist) |
| Service Task | An automated step executed by a worker |
| Business Rule Task | Executes a DMN decision |
| Zeebe | Camunda 8's workflow engine (event-sourced) |
| Job Worker | Code that polls & executes service tasks |
| Deterministic Replay | Temporal replays recorded events to restore workflow state after a crash |
| Saga | Long-running transaction split into compensable steps |

---

*This document is a decision-support artifact for the EthiopiaOne ServiceFlow platform. It should be treated as living documentation and revisited when requirements change.*
