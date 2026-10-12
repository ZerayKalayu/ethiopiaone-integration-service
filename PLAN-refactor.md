# PLAN — Refactor to the Core Domain (DDD + Hexagonal)

Status: **DRAFT for review.** No code changed, no migration written. This doc is
the scope contract for the refactor; it supersedes none of the approved items in
`AGENTS.md` and must be read alongside them.

## 1. Goal

Make the platform's **core domain** the spine of the codebase and remove the
accidental complexity around it:

> A citizen applies to a **public service** using a **dynamic form**;
> government officials get **tasks**; the outcome is decided by **DMN**
> decision logic over the submitted data; all of it runs on **one** workflow
> engine as a versioned **process package** (BPMN + DMN + Form).

The core concepts already exist. The problem is that **two of everything** also
exists: two engines, two table families, two form paths, three DMN paths, two
BPMN parsers, two task APIs. Each pair is a place where behaviour can diverge.

## 2. Decisions (confirmed this session)

| # | Decision | Choice |
|---|---|---|
| D1 | Legacy Camunda/Zeebe path | **Isolate first, remove next.** Route all submissions to the Malam engine, freeze the Camunda path behind a flag, delete it in a later phase. |
| D2 | Legacy tables (`workflow_definition/instance/task`, `process_definition_metadata`) | **Migrate data, then drop** (retain `service_workflow_binding` — it is the service→package binding, not legacy). |
| D3 | First deliverable | **Plan doc, then review** (this file). |
| D4 | Package restructure | **In-place layering fixes first; package-by-context rename last** (mechanical phase). |

Zeebe/Camunda is **legacy**; the Malam homegrown engine (`customwf/**`) is the
target. The engine's current feature scope — user tasks, service tasks,
exclusive/parallel gateways, DMN — is exactly the scope the core domain needs.

## 3. The core domain (bounded contexts)

| Context | Aggregate root | Tables today | Action |
|---|---|---|---|
| **Catalog** | `PublicService` | `public_service`, `public_service_category`, `public_service_type`, `public_service_document`, `public_organization`, `service_type_reference` | keep; `service_type_reference` is a second registry duplicating `public_service_type` → deprecate (P6) |
| **Intake** | `CitizenApplication` | `citizen_applications`, `citizen_profiles`, `uploaded_documents`, `citizen_application_status_histories`, `service_requests`/`request_status_history` | keep; `engine_type`/`custom_instance_key` (V34) become constant after Camunda removal (P3) |
| **Forms** | `FormDefinition` | `form_definition` + YAML `type-form-schemas` | collapse to DB only (P4) |
| **Decisions** | `DecisionDefinition` | `custom_wf_dmn` + Camunda `.dmn` + hard-coded `DecisionEvaluator` | collapse to `custom_wf_dmn` only (P5) |
| **Workflow** | `ProcessDefinition`, `ProcessInstance`/`Token`/`UserTask` | `custom_wf_*` + `workflow_definition`/`_instance`/`_task` | one family: `custom_wf_*` (P2/P3) |
| **Packages** | `WorkflowPackage` = BPMN+DMN+Form | `wf_package`, `wf_package_dmn`, `wf_package_form`, `service_workflow_binding` (+ `process_definition_metadata`) | keep package tables; drop `process_definition_metadata` (P3) |
| **Tasklist** | `UserTask` read model, `TaskNote` | `custom_wf_task`, `task_note` | rehome `task_note` off `workflow_task` (P3) |
| **Identity** | `User`, `ApiKey` | `user_workflow_roles`, `api_keys` | keep |

Flow: **Catalog** → `/apply` → **Forms** validates input → **Workflow** starts a
`ProcessInstance` → **Tasklist** user tasks → **Decisions** evaluate the
submitted variables → status back to **Intake**. **Packages** define and version
the whole thing and bind it to a service.

## 4. Accidental complexity (grounded in code)

1. **Two engines, two table families.** `custom_wf_*` (Malam) vs
   `workflow_definition`/`_instance`/`_task` (Camunda mirror). Duplicate status
   enums: `CustomWfInstanceStatus`/`CustomWfTaskState` vs
   `WorkflowInstanceStatus`/`WorkflowTaskState`.
2. **The branch.** `CitizenWorkflowOrchestrationService.startWorkflowForApplication`
   picks custom (`:88-102` → `startCustomWorkflowForApplication` `:167-181`) vs
   Camunda (`:104-159` → `workflowEngine.startInstance` `:127`,
   `syncOpenTasks` `:199`). The `WorkflowEngine` port (`application/port/out/WorkflowEngine.java`)
   has **one** impl — `ZeebeWorkflowEngineAdapter`; the custom engine is *not*
   behind the port.
3. **Two BPMN parsers.** `infrastructure/workflow/camunda/BpmnModelParser.java`
   (Camunda metadata) vs `customwf/infrastructure/engine/parser/BpmnXmlParser.java`
   (full control flow). Plus `BpmnDiagramLayoutEngine`, `CustomWfModelParserAdapter`,
   `PackageDescriptorParser.java:57`.
4. **Three decision paths.** Camunda DMN (`business-registration-eligibility.dmn`,
   `Passport_Service_Fee.dmn`); the `custom_wf_dmn` kernel
   (`DmnXmlParser` + `DmnDecisionEvaluator`); and a hard-coded
   `customwf/domain/decision/DecisionEvaluator.java` that re-implements
   `businessEligibility` and is selected at `CustomDecisionEvalHandler.java:72`
   (a Platform Rule 6 violation — `:20-22` hardcodes share-capital minimums).
5. **Two form systems.** YAML `form-schema`/`type-form-schemas`
   (`WorkflowProperties`, application.yaml:182-720) vs DB `form_definition`
   (`FormDefinitionService` + `FormSchemaService.resolveFromDb`). Two stored
   shapes: JSON Schema `properties` vs form-js `components`.
6. **Duplicated APIs.** `/api/v1/workflows/tasks` (`WorkflowTaskController`) +
   `/api/v1/workflows/applications/{app}/tasks` (`WorkflowBusinessTaskController`)
   + `/api/tasks` (`CamundaUserTaskController`); `/api/v1/workflows/instances`
   (`WorkflowInstanceController`) vs custom `/instances`; `WorkflowDeploymentController`
   + `ProcessDeploymentController`.
7. **Layering violations.** `application/**` → `infrastructure/**`:
   `DashboardService`, `ServiceTypeReferenceService`, `ProcessDefinitionMetadataService`,
   `CitizenWorkflowOrchestrationService`, `WorkflowTaskService`,
   `WorkflowTransitionService`, `ManageDocumentService`. And
   `customwf.application` → `customwf.infrastructure`: `CustomWfDmnService`
   (`DmnXmlParser`), `CustomWorkflowEngineService` (`ConditionEvaluator`,
   `BpmnDiagramLayoutEngine`), `WfPackageService`, `PackageValidator`.
8. **Camunda coupling surface.** 8 classes import `io.camunda`;
   `spring-boot-starter-camunda-sdk` at `pom.xml:175-179`; `camunda.client.*`
   at `application.yaml:160-171`; `application-docker.yml:59-69`; the
   auto-config exclusion at `application.yaml:8-14`.

## 5. What is already done (do not redo)

The `AGENTS.md` **Schema Proposal (APPROVED WITH AMENDMENTS v3)** is largely
implemented by migrations **V40–V46**: `wf_package`, `wf_package_dmn`,
`form_definition`, `wf_dmn_input_binding`, `wf_task_role_override` (V40/V41/V45),
`service_workflow_binding` ALTER + `fk_swb_service` (V46), business-tracking
`engine_type`/`custom_instance_key` (V34), `custom_wf_task.form_id`/`form_key`
snapshots (V44/V45). The remaining schema work is small; **this plan is mostly
about code and a few retirement migrations.**

The **Hardcoding Audit** in `AGENTS.md` already mandates: BPMN/DMN are the source
of truth for task names/roles/decision refs; forms/bindings live in the DB; the
YAML per-process registry is deleted. P4/P5 below own the code side of that.

## 6. Target architecture

### 6.1 One engine

`customwf/**` (Malam) is the only orchestrator. `WorkflowEngine` is either
re-implemented as `CustomWfWorkflowEngineAdapter` or deleted; the Camunda
adapter, workers, schedulers and mirror tables go.

### 6.2 Hexagonal, per bounded context

`domain` (pure) ← `application` (use cases + ports) ← `infrastructure`
(adapters: JPA, web, engine). **No `application → infrastructure` import.**
Enforced by an ArchUnit test so it cannot regress.

### 6.3 Package-by-context (final shape, P7)

```
com.ethiopiaone.integration
├─ catalog/      {domain, application, infrastructure}
├─ intake/       {domain, application, infrastructure}
├─ forms/        {domain, application, infrastructure}
├─ decisions/    {domain, application, infrastructure}
├─ workflow/     {domain, application, infrastructure}   # the Malam engine (was customwf)
├─ packages/     {domain, application, infrastructure}
├─ tasklist/     {domain, application, infrastructure}
├─ identity/     {domain, application, infrastructure}
└─ shared/       # ids, errors, events, clock
```

### 6.4 Process package = process application

`WorkflowPackage` (BPMN + N DMN + M Form) is published as one unit and bound to a
`PublicService` via `service_workflow_binding`. Instance pins `package_id` so
decisions are package-scoped (Schema Proposal A3).

## 7. Phased plan

Each phase is independently shippable and has an explicit exit gate. Order is
dependency-driven; P1 is the keystone.

| Phase | Goal | Key actions | Exit gate |
|---|---|---|---|
| **P0** | Baseline & rollback safety | `pg_dump -Fc service_integration_db` snapshot; `mvnw test` green; confirm FE consumers of `/api/tasks`, `/api/v1/workflows/*` (ServiceFlow UI, modeler) | snapshot stored; test count recorded; consumer list agreed |
| **P1** | **Single-engine routing** | Seed a published `wf_package` + `service_workflow_binding` for every YAML process (A4/A11); force the custom path in `CitizenWorkflowOrchestrationService`; put the Camunda branch behind `ethiopiaone.workflow.legacy-camunda-enabled` (default **true** = current behaviour, flip later) | every `/apply` on a seeded service creates a `custom_wf_instance`; zero Zeebe traffic |
| **P1b** | **Migrate ServiceFlow UI off the legacy APIs** (prerequisite for P2 — see §11 Q1) | Repoint `task.service.ts` (`/workflows/tasks/**`, `/workflows/applications/**`), `deploy.ts` (`/workflows/definitions`), `reset-password-page.ts` (`/workflows/roles`) at the Malam endpoints (`/custom-workflows/tasks`, `/custom-workflows/**`, `/api/v1/forms`, `/api/v1/packages`); retire `features/tasks` in favour of `features/custom-workflow` + `features/tasklist`; `WorkflowService` (`/citizen-applications/{app}/workflow*`) stays but must be confirmed to be engine-agnostic | no ServiceFlow UI code references `/api/v1/workflows/*` or `/api/tasks`; officer tasklist works end-to-end on the Malam engine |
| **P2** | **Remove Camunda** (gated on P1b) | Delete the 8 `io.camunda` classes + `CamundaUserTaskController` + `SessionCookieCredentialsProvider` + `DefinitionCaptureScheduler` + `WorkflowTaskReconciliationScheduler` + `ServiceTaskJobWorker`; drop `spring-boot-starter-camunda-sdk` (`pom.xml:175-179`); remove `camunda.client.*` (yaml:160-171, docker:59-69) + auto-config exclusion (yaml:8-14); replace `WorkflowAutoDeployRunner` deploy with `customwf` package deploy; delete dead YAML per Hardcoding Audit "Stays in YAML"; merge task/instance controllers | `grep -ri "io.camunda"` = 0 in `src/main`; app boots with Zeebe container stopped; UI still green |
| **P3** | **Retire legacy tables** | Migrate `workflow_definition`/`_instance`/`_task` + `process_definition_metadata` data onto `custom_wf_*`/`wf_package`; rehome `task_note` FK to `custom_wf_task`; make `citizen_applications.engine_type` constant; then `DROP` the mirror tables | one workflow table family remains; `/api/v1/workflows/*` serves from `custom_wf_*` |
| **P4** | **Unify forms** | `form_definition` is sole source; delete YAML `form-schema`/`type-form-schemas`; `FormSchemaService` resolves DB-first and drops the YAML fallback; one stored shape (JSON Schema) + form-js codec | a form edit changes behaviour with no restart; YAML form blocks deleted |
| **P5** | **Unify decisions** | Deploy the two `.dmn` files into `custom_wf_dmn`; delete `customwf/domain/decision/DecisionEvaluator` + its branch in `CustomDecisionEvalHandler:72`; delete Camunda `.dmn`; implement package-scoped resolution (A3); fix `saveDraft` in-place mutation (open defect 1) | one DMN path; `businessEligibility` comes from the store; Platform Rule 6 restored |
| **P6** | **Layering hygiene (in-place)** | Introduce ports for the `application→infrastructure` violations (§4.7); move DTO mapping out of services; deprecate `service_type_reference` or merge into `public_service_type`; add the ArchUnit boundary test | ArchUnit green; no `application/**` → `infrastructure/**` imports |
| **P7** | **Package-by-context rename** | Mechanical restructure to §6.3; update imports/beans/component-scan | compiles; tests green; ArchUnit boundaries hold |

### P1 detail (the keystone)

The custom path already works *when an active `custom_wf_definition` matches the
bound process id* (`CitizenWorkflowOrchestrationService.java:88-89`). So P1 is
mostly **data + default flip**:

1. For each YAML `process-definitions[]` entry, deploy its BPMN into
   `custom_wf_definition` and create a PUBLISHED `wf_package` (idempotent
   seeding, Schema Proposal A11).
2. Create the `service_workflow_binding` row pointing at the package (real
   `public_service.id`, A4/A11).
3. Flip the Camunda branch to opt-in (`legacy-camunda-enabled=false` default);
   log when it is taken.

### P1b detail (Option A — re-home the façade)

**Decision (this session): Option A.** Rather than build new native Malam
tasklist endpoints and repoint the ServiceFlow UI (Option B), make the existing
legacy task façade **engine-agnostic** so UI changes stay minimal and P2 can
delete only the Zeebe adapter/classes (not the task API). Chosen sub-decisions:

- **Addressing**: resolve by lookup order — `workflow_task` (Camunda mirror)
  first, else `custom_wf_task` by id; no schema change (the mirror is retired in
  P3 anyway).
- **Return shape**: map `CustomWfTask`/`CustomWfInstance` to an **ephemeral**
  `WorkflowTask`/`WorkflowTaskResponse` in memory; **nothing is written to the
  `workflow_task` mirror**.
- **Domain side-effects**: the custom branch does **not** reuse the Camunda
  element-id-specific `advanceDomainIfAllowed`/gateway/correction-rejection
  logic; instead it delegates to the engine-agnostic
  `CustomWorkflowDomainAdvancementService.advanceAfterCompletion`, the same
  bridge the native custom controller uses, so the token, the application
  status and the `TaskNoteService` notes all stay in step. (Originally recorded
  here as "bypasses domain side-effects"; corrected in increment 3.)
- **Scope**: all façade endpoints in one increment.

**Increment 1 (DONE this session, not deployed).** `WorkflowTaskService`:
injected `CustomWorkflowEngineService`; added `findOpenLegacyTask`,
`findOpenCustomTask`, `businessKeyForTask`, `toEphemeralTask`,
`parseCandidateGroups`, `mapCustomTaskState`, `getTaskByKey`. Made
`claimTask`/`completeTask` (by key), `claimTaskByElementId`/
`completeTaskByElementId`, `getOpenTasksForApplication`, `getOpenTasks`
engine-agnostic (legacy path unchanged; extracted `completeLegacyTaskByElement`).
`WorkflowTaskController.getByKey` now delegates to `getTaskByKey` (dropped its
direct `WorkflowTaskRepository` use). Verified: `mvnw test-compile` clean;
`mvnw test -Dtest=customwf.**,application.service.workflow.**` = **197/197 green**.

**Increment 2 (DONE this session, not deployed).** Closed the two façade gaps left
by increment 1:

- `WorkflowTaskService.citizenResubmit` was Camunda-only (`findOpenTask` →
  `completeTaskInternal`), so `POST /applications/{app}/tasks/Citizen_Resubmit/resubmit`
  threw `WorkflowInstanceNotFoundException` on a custom-engine app. It now tries the
  legacy task first, else resolves the open `Custom_Resubmit` custom task and completes
  it, delegating the domain side-effect (the RESUBMISSION note + `UNDER_REVIEW`) to
  `CustomWorkflowDomainAdvancementService.advanceAfterCompletion`. The now-unused
  `findOpenTask` helper was deleted.
- `CitizenWorkflowOrchestrationService.syncOpenTasksForApplication`
  (`GET …/tasks/sync`) also required a legacy instance; it now no-ops for custom-engine
  apps (no mirror to reconcile) and `WorkflowBusinessTaskController.syncTasks` returns
  the façade's merged open-task set, so both engines see a consistent list.

**Increment 3 (DONE this session, not deployed).** Increments 1–2 made the façade
*address* engine-agnostic, but `completeTask(long userTaskKey, …)` and
`completeTaskByElementId(…)` still returned straight after `customEngine.completeTask`
with **no domain bridge** — so completing a custom task through `/api/v1/workflows/**`
left `CitizenApplication.applicationStatus` stale and recorded no notes, making the
"UI works end-to-end with no changes" goal false. Both custom branches now call
`advanceAfterCompletion` (after the engine completes, in the same transaction, mirroring
the legacy branch's `advanceDomainIfAllowed`), with two new helpers: `advanceCustomDomain`
(no-ops on unknown application/element) and `mergeNotesIntoVariables` (folds the façade's
standalone `comment`/`correctionReason` into the bridge variables). No `try/catch`: the
bridge runs in the caller's transaction, so engine + domain stay atomic; its internal
`IllegalArgumentException`/`DuplicateWorkflowStateException` handling already makes
ordinary no-ops graceful. Note `decision` is still not threaded into the custom branch —
the bridge never reads it, and the UI only offers a decision for three hard-coded legacy
element ids, so custom tasks advance by candidate-group role inference alone.

**Engine-agnosticism confirmed by inspection.** `/citizen-applications/{ref}/workflow`
(`getWorkflowState`) is pure domain state + status history — engine-neutral. The two
legacy-only reads that remain (no crash, but empty for custom) are
`getWorkflowProgress` (`:503`) and `getWorkflowDiagram` (`:529`); making the latter
custom-aware needs a decision on the custom BPMN-XML source.

**Remaining P1b work**: verify the ServiceFlow UI `TaskService` end-to-end on a
custom-engine application with no UI changes; make `getWorkflowProgress`/
`getWorkflowDiagram` custom-aware; retire the `features/tasks` duplication only if
still redundant. A pre-existing `ServiceAutoBindingService.autoBind` idempotency bug
(guard keyed on `service_category`, uniqueness on `(service_id, service_type)`) is a
P2 concern — see master log §59.

## 8. Data migrations

- **P1 seeding** is API/seeder work (idempotent, per Schema Proposal A11/A13),
  not a Flyway migration.
- **P3** is a Flyway migration: backfill `custom_wf_definition`/`instance`/`task`
  from the Camunda mirror where needed, rehome `task_note`, then `DROP TABLE`
  `workflow_definition`, `workflow_instance`, `workflow_task`,
  `process_definition_metadata`. Rehearse on a **copy** of dev (Schema Proposal
  A12 — P3 copy run is mandatory).
- No new PostgreSQL enum types (Platform Rule 8: `VARCHAR` + `CHECK`).

## 9. Verification

- Unit/integration: `mvnw test` green at every phase.
- Data: P3 migration replayed on a **copy** of the dev DB (not live), with row
  counts recorded; live `service_integration_db` untouched.
- E2E: the passport demo (`§49` in the master log) must still run
  form → task → DMN fee → COMPLETED after each phase.
- Static: ArchUnit boundary test (P6) + `grep io.camunda` gate (P2).
- Playbook coherence: master log §36/§56 Flyway replay must still reach the
  latest version from empty.

## 10. Risks & rollback

| Risk | Mitigation |
|---|---|
| Submission regression during P1 flip | keep the Camunda branch deployable behind the flag until P2; snapshot + feature branch |
| Currently-bound instances on the Camunda path | freeze, do not migrate in-flight; let them finish or cancel-and-restart on the custom engine |
| Malam engine gaps (timers, boundary/message events, incidents, multi-instance) | out of scope for the core domain; document explicitly, raise incidents rather than continue silently (Platform Rule 4) |
| P3 data loss | reversible by restoring the P0 snapshot; backfill is idempotent and rehearsed on the copy |
| P7 rename noise | deferred to last, purely mechanical, no behaviour change |

## 11. Open questions / preconditions

1. **Frontends** — **ANSWERED in P0 (partial).** The **modeler** already uses
   only the Malam endpoints (`/api/v1/custom-workflows/**`, `/api/v1/forms`,
   `/api/v1/packages`). The **ServiceFlow UI** is **not** migrated:
   - `core/services/task.service.ts:19` → `/api/v1/workflows/tasks` (worklist, open, get,
     claim, complete) and `/api/v1/workflows/applications/{app}/...` (complete-by-element,
     notes, resubmit, open tasks). Used by `features/tasks` (`my-tasks`, `task-detail`),
     `features/applications/workflow-panel`, `features/citizen-applications`.
   - `features/deploy/deploy.ts:94,131` → `/api/v1/workflows/definitions[/deploy]`.
   - `features/admin/reset-password/reset-password-page.ts:63` → `/api/v1/workflows/roles`.
   - Already on Malam: `core/services/custom-workflow.service.ts` →
     `/api/v1/custom-workflows/**` (used by `features/custom-workflow`, `features/tasklist`).
   - `core/services/workflow.service.ts` → `/api/v1/citizen-applications/{ref}/workflow|transition|diagram`
     (still to confirm engine-agnostic).

   Consequence: **P1b (UI migration) is a hard prerequisite for P2.** This also
   means a **second tasklist UI already exists** (`features/custom-workflow` +
   `features/tasklist`); the legacy `features/tasks` should be retired, not
   ported.
   **Approach chosen (this session): Option A — re-home the façade.** The legacy
   task façade is made engine-agnostic (see §7 "P1b detail"), so the UI's
   `TaskService` can stay on `/api/v1/workflows/tasks/**` and still reach custom
   tasks. `reference "retire features/tasks"` becomes optional/cleanup rather
   than a hard rewrite.
2. **Open defect 1** (`saveDraft` mutates a deployed definition at the same
   version) is a precondition for P5 / A3.
3. **`service_type_reference`**: deprecate or merge into `public_service_type`
   (P6)?
4. **Seeding**: does P1 seeding run as a boot `ApplicationRunner` (like
   `WorkflowBindingSeeder`) or as an operator script? Affects idempotency shape.
5. **Engine gap policy**: confirm timers/message events are explicitly deferred
   and raise incidents.
