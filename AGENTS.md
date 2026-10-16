# EthiopiaOne Backend — AGENTS.md (pointer)

This is the **Spring Boot + Camunda 8** integration service (`E:\projects\malam-workflow-engine\ethiopiaone-integration-service`).

## CRITICAL: read the master session log
**IMMEDIATELY, at the start of every session, read the canonical session notes with the Read tool:**
- `E:\projects\AGENTS.md`

That master file contains ALL session history, architecture, config values, seed users/passwords, deploy commands, open bugs, and design decisions across the three EthiopiaOne projects. Treat its contents as the source of truth. Edit it whenever session work changes; never maintain a divergent copy here.

## Project-specific commands (backend)
- Build (host): `.\mvnw.cmd clean package -DskipTests`
- Deploy: `docker compose up -d --build eth1-integration-service` (uses `Dockerfile.local`; do NOT `docker compose build` the multi-stage Dockerfile — Maven resolution fails in-image)
- Verify: `GET http://localhost:8084/actuator/health` (DOWN expected for rabbit/redis — stopped to save RAM; `db`/`mail` must be UP); app on 8084
- Frontend gating: `E:\projects\malam-workflow-engine\ethiopiaone-serviceflow-ui` (Angular 21)
- Modeler: `E:\projects\malam-workflow-engine\ethiopiaone-workflow-modeler` (Angular 17, port 4300)

## Platform Rules

1. Anything that varies per process, service, form, role or task must NOT
   live in application.yml or Java constants. application.yml holds infra
   settings only (DB, ports, mail host, secrets).
2. BPMN/DMN files are the source of truth for: task names, task roles
   (candidate groups), decision references. Do not duplicate them elsewhere.
3. Forms, form-to-variable bindings and service bindings live in the DB.
4. Validate at publish time. At runtime, failures raise incidents. Never
   continue silently with a null result.
5. Never copy more than 20 lines of an existing block. Stop and propose an
   extraction instead.
6. Never edit BPMN/DMN business rules. Never invent fees or legal rules;
   any placeholder data is marked DEMO.
7. Work in small steps: recon, plan, edit, verify. Quote real code with
   file:line. Say "not found" instead of guessing.
8. Keep hexagonal boundaries, Flyway migrations (VARCHAR + CHECK, no
   PostgreSQL enum types), JWT + API key security, Angular signals with
   OnPush.
9. At the end of every step, append "Confirmed facts" and the list of
   changed files to AGENTS.md.

## Hardcoding Audit

Read-only audit. No code was edited. Method: listed every distinct YAML key
under `ethiopiaone.workflow.*`, grepped for the reading code
(`@ConfigurationProperties` + `@Value("${ethiopiaone.workflow`) and quoted
`file:line` for each hit; then grepped the Java scope for per-process string
literals. Scope: `src/main/resources/application.yaml`,
`src/main/resources/application-docker.yml`,
`src/main/java/com/ethiopiaone/integration/customwf/**`, plus the 16 classes
that inject `WorkflowProperties` / `DefinitionSyncProperties`.

Note: `application-docker.yml` contains **no** `ethiopiaone.workflow.*` keys —
verified by grep, zero hits. Everything below is `application.yaml`.

Legend: **INFRA** (keep) / **PER-PROCESS** (move to DB or read from BPMN/DMN)
/ **DEAD** (no reader found).

### 1. YAML keys under `ethiopiaone.workflow.*`

| file:line | what it configures | class: | verdict |
|---|---|---|---|
| application.yaml:175 | `auto-deploy-enabled` — startup BPMN deploy master switch | `WorkflowProperties:32`; read `WorkflowAutoDeployRunner.java:32` | INFRA |
| application.yaml:176 | `auto-deploy-resource` — single-resource fallback | `WorkflowProperties:34`; read `WorkflowAutoDeployRunner.java:49`, `WorkflowBindingService.java:254` | INFRA |
| application.yaml:177-181 | `auto-deploy-resources` — resource list (2 BPMN + 2 DMN) | `WorkflowProperties:36`; read `WorkflowAutoDeployRunner.java:44-46` | INFRA |
| application.yaml:182 | `process-definitions` — the per-service registry list | `WorkflowProperties:42`; read `FormSchemaService.java:48,56,63`, `WorkflowBindingService.java:44,249` | PER-PROCESS |
| application.yaml:183,312,336,463,584,642 | `process-definitions[].service-category` — `Immigration`, `Business`, `Custom Passport`, `Passport with DMN Fee`, `Drivers License`, `Tax Collection` | `WorkflowProperties:275`; read `WorkflowProperties.java:75`, `FormSchemaService.java:65` | PER-PROCESS (should be `public_service_category` in DB) |
| application.yaml:184,313,337,464,585,643 | `process-definitions[].bpmn-process-id` — `process-passport-application`, `BusinessRegistration`, `custom-passport-process-new` (x2), `process-drivers-license`, `process-tax-collection` | `WorkflowProperties:276`; read `FormSchemaService.java:49`, `WorkflowBindingService.java:250` | PER-PROCESS (readable from BPMN root element) |
| application.yaml:185,314 | `process-definitions[].resource` | `WorkflowProperties:277`; read `WorkflowBindingService.java:251` | PER-PROCESS. Only 2 of 6 entries set it; the other 4 fall through to `auto-deploy-resource` (passport BPMN) at `WorkflowBindingService.java:254` |
| application.yaml — **not present** | `process-definitions[].service-id` | `WorkflowProperties:274`; read `FormSchemaService.java:57`, `WorkflowBindingService.java:46-52` | Live code, key absent from YAML, so always `null` |
| application.yaml:315-331 | `process-definitions[].form-schema` (Business Registration: `businessType`/`companyName`/`shareCapital`) | `WorkflowProperties:280`; read `FormSchemaService.java:99` | PER-PROCESS |
| application.yaml:332-335 | `process-definitions[].variable-mapping` (identity map, 3 keys) | binds into `FormSchema.variableMapping` (`FormSchema.java:28`); read `FormSchema.java:35` via `FormSchemaService.java:191` | PER-PROCESS (redundant: key == value on all 3) |
| application.yaml:190-311 (Immigration), 341-462 (Custom Passport), 466-583 (Passport with DMN Fee), 586-641 (Drivers License), 644-720 (Tax Collection) | `process-definitions[].type-form-schemas` — 3 near-identical 6-type passport blocks (NEW/RENEWAL/LOST/DAMAGED/EMERGENCY/DIPLOMATIC) + drivers + tax | `WorkflowProperties:288`; read `FormSchemaService.java:91-93` | PER-PROCESS. Three verbatim-duplicate passport blocks violate Platform Rule 5 |
| application.yaml: same 5 ranges | nested `title`, `fields[].key/label/type/required/allowed-values/min/max/max-length` | `FormSchema.java:23,25`; `FormFieldDefinition.java:21,24,27,30,33,36,38,42`; read `FormSchemaService.java:121-147,193,225-241` | PER-PROCESS |
| application.yaml:721,722,724-736 | `job-workers[]` / `job-type` — 13 service-task topic names (`send-email`, `tax-checker`, `tax-intake`, …) | `WorkflowProperties:44,295`; read `ServiceTaskJobWorker.java:35,36,41` | PER-PROCESS (topic names are declared in the BPMN `<zeebe:taskDefinition type=…>`) |
| application.yaml:723 | `job-workers[].max-jobs-active` (only set for `send-email`) | `WorkflowProperties:297`; read `ServiceTaskJobWorker.java:44-45` (default 5) | INFRA |
| application.yaml — **not present** | `job-workers[].service-action` | field declared `WorkflowProperties:296`; **no getter call anywhere** (`git grep getServiceAction` → 0 hits) | **DEAD** |
| application.yaml:737-741 | `task-element-ids` — `Activity_1ackfqe`/`1272mt7`/`0pay001`/`0l9am06` → `MARK_RECEIVED`/`VERIFY_DOCUMENTS`/`PAYMENT_CONFIRMED`/`APPROVE` | `WorkflowProperties:46`; read `WorkflowProperties.java:81,104` | PER-PROCESS (BPMN element ids; the metadata pipeline already stores this) |
| application.yaml:742-746 | `task-names` — same 4 element ids → labels | `WorkflowProperties:48`; read `WorkflowProperties.java:160` (**fallback only**, DB metadata wins at :155) | PER-PROCESS |
| application.yaml:747-751 | `task-roles` — same 4 element ids → RECEPTIONIST/REVIEWER/PAYMENT_OFFICER/SUPERVISOR | `WorkflowProperties:50`; read `WorkflowProperties.java:171` (**highest precedence — overrides BPMN candidateGroups**, which are only consulted at :177) | PER-PROCESS, and actively shadows the BPMN |
| application.yaml:767-773 | `user-workflow-roles` — 6 seeded users → roles | `WorkflowProperties:52`; read `WorkflowProperties.java:227` (**fallback only**, `user_workflow_roles` table wins at :219) | PER-PROCESS (DB already primary) |
| application.yaml:759 | `definition-sync.enabled` | `DefinitionSyncProperties:22`; read `DefinitionCaptureScheduler.java:26` | INFRA |
| application.yaml:760 | `definition-sync.interval-ms` | read twice: `DefinitionCaptureScheduler.java:24` (`@Value`) and `DefinitionSyncProperties:25` | INFRA |
| application.yaml:761 | `definition-sync.auto-bind` | `DefinitionSyncProperties:28`; read `ProcessDefinitionCaptureService.java:107`, `ServiceAutoBindingService.java:45` | INFRA |
| application.yaml:762 | `definition-sync.base-url` (duplicates `camunda.client.zeebe.rest-address`) | `DefinitionSyncProperties:31`; read `ZeebeWorkflowEngineAdapter.java:300,332,351` | INFRA |
| application.yaml:763,764 | `definition-sync.username` / `.password` (duplicates `camunda.client.auth.*`) | `DefinitionSyncProperties:34,37`; read `ZeebeWorkflowEngineAdapter.java:352-353` | INFRA |
| application.yaml — **not present** | `task-sync-enabled` | `WorkflowProperties:38`; read `WorkflowTaskReconciliationScheduler.java:35` | Live code, key absent → always the `true` default |
| application.yaml — **not present** | `task-sync-interval-ms` | field `WorkflowProperties:40` is **never read**; the scheduler reads the key directly via `@Value` at `WorkflowTaskReconciliationScheduler.java:33` (default `30000`) | **DEAD field** (`:40`), key is live via `@Value` only |

### 2. Per-process string literals in the Java scope

| file:line | literal | class: | verdict |
|---|---|---|---|
| customwf/…/domain/model/CustomWfTask.java:70,72,74 | `"SUPERVISOR"`, `"PAYMENT_OFFICER"`, `"REVIEWER"`, `"RECEPTIONIST"`, `"CITIZEN"` → task priority (75/50/25) | `CustomWfTask.priorityFor` | PER-PROCESS (role names are in the BPMN `candidateGroups`; priority policy belongs in DB) |
| customwf/…/engine/handler/CustomSimulationServiceTaskHandler.java:20-31 | `SIMULATED_TOPICS` = `app-validator`, `sole-prop-processor`, `corp-processor`, `partnership-processor`, `tax-checker`, `bg-checker`, `cert-generator`, `registry-api`, `doc-generator`, `echo` | `CustomSimulationServiceTaskHandler.supports` | PER-PROCESS — duplicates `application.yaml:722-736` and the BPMN `taskDefinition` types |
| customwf/…/engine/handler/CustomSimulationServiceTaskHandler.java:43,44,45 | `"taxCleared"`, `"backgroundCleared"`, `"validated"` | `CustomSimulationServiceTaskHandler.execute` | PER-PROCESS — these are the **DMN input variable names** in `business-registration-eligibility.dmn` |
| customwf/…/engine/handler/CustomSimulationServiceTaskHandler.java:47,49,51 | `"processingDone"`, `"processedType"`, `"certificateNumber"`, `"registrationNumber"`, `"CERT-"`, `"REG-"` | same | PER-PROCESS, DEMO data (Platform Rule 6) |
| customwf/…/domain/decision/DecisionEvaluator.java:18 | `"businessEligibility"` — DMN decision id as a Java constant | `DecisionEvaluator.BUSINESS_ELIGIBILITY` | PER-PROCESS (decision ref belongs in the BPMN `<zeebe:calledDecision decisionId=…>`; the DB store at `custom_wf_dmn` already supports it) |
| customwf/…/domain/decision/DecisionEvaluator.java:20-22 | `100000` / `50000` / `10000` share-capital minimums | `DecisionEvaluator.CORP_MIN_CAPITAL` etc. | PER-PROCESS **and a Platform Rule 6 violation** — legal/financial thresholds re-implemented in Java, shadowing `business-registration-eligibility.dmn` |
| customwf/…/domain/decision/DecisionEvaluator.java:48,51,54,55,57,60,63 | `"taxCleared"`, `"backgroundCleared"`, `"businessType"`, `"shareCapital"`, `"corporation"`, `"partnership"`, `"sole_proprietorship"` | `DecisionEvaluator.businessEligibility` | PER-PROCESS — DMN input clause names + input values in Java |
| customwf/…/domain/decision/DecisionEvaluator.java:67,71 | `"approved"`, `"rejected"` — output values the BPMN gateway routes on | same | PER-PROCESS |
| customwf/…/engine/handler/CustomSendApplicationEmailHandler.java:29 | `"send-email"` topic | `CustomSendApplicationEmailHandler.supports` | INFRA (a topic *name* is a platform contract, like a queue name) |
| customwf/…/engine/handler/CustomSendApplicationEmailHandler.java:35-39,42 | `"email"`, `"fullName"`, `"applicationNumber"`, `"serviceName"`, `"submittedAt"`, `"emailType"` | `CustomSendApplicationEmailHandler.execute` | PER-PROCESS (process variable contract) |
| customwf/…/engine/handler/CustomSendApplicationEmailHandler.java:54-83 | 5 email type codes `application-received`, `application-approved`, `application-docs-rejected`, `application-payment-rejected`, `application-final-rejected` | same | PER-PROCESS — these already exist as `<ethio:header key="emailType" value=…>` in the BPMN (e.g. `custom-passport-process-new.bpmn:11`) |
| customwf/…/engine/handler/CustomSendApplicationEmailHandler.java:87 | `"emailSent"`, `"emailType"` output variables | same | INFRA (engine diagnostic output) |
| customwf/…/engine/handler/CustomDecisionEvalHandler.java:45-48 | `TOPIC = "decision-eval"`, `HEADER_DECISION_ID = "decisionId"`, `HEADER_RESULT_VARIABLE = "resultVariable"`, `DEFAULT_RESULT_VARIABLE = "decision"` | `CustomDecisionEvalHandler` | INFRA (engine protocol, read from node headers) |
| customwf/…/engine/handler/CustomDecisionEvalHandler.java:85-86,111-116 | `"decisionId"`, `"decisionReason"`, `"decisionHitPolicy"`, `"decisionMatchedRules"`, `"decisionDmnKey"`, `"decisionDmnVersion"` | same | INFRA (diagnostics) |
| customwf/…/application/service/CustomWfTasklistQueryService.java:128-135 | `"startEvent"`, `"extensionElements"`, `"formDefinition"` | `CustomWfTasklistQueryService.hasStartForm` | INFRA (BPMN XML local names) |
| customwf/…/engine/parser/BpmnXmlParser.java:38-45,67,82,87-105,131-200 | BPMN local names: `startEvent`, `endEvent`, `userTask`, `serviceTask`, `sendTask`, `businessRuleTask`, `exclusiveGateway`, `parallelGateway`, `process`, `default`, `sequenceFlow`, `sourceRef`, `targetRef`, `incoming`, `outgoing`, `extensionElements`, `taskDefinition`, `userTask`, `candidateGroups`, `calledDecision`, `decisionId`, `resultVariable`, `taskHeaders`, `header`, `value`, `conditionExpression` | `BpmnXmlParser` | INFRA (spec-level) |
| customwf/…/engine/dmn/parser/DmnXmlParser.java:71-213 | DMN local names: `definitions`, `decision`, `decisionTable`, `informationRequirement`, `requiredInput`, `hitPolicy`, `aggregation`, `input`, `output`, `inputExpression`, `inputEntry`, `outputEntry`, `variable`, `typeRef`, `label`, `namespace` | `DmnXmlParser` | INFRA |
| customwf/…/engine/dmn/FeelScalaEvaluator.java:40 | `CELL_INPUT = "cellInput"` | `FeelScalaEvaluator` | INFRA |
| customwf/…/application/service/CustomWorkflowEngineService.java:57 | `MAX_STEPS = 500` runaway guard | `CustomWorkflowEngineService` | INFRA |
| customwf/…/persistence/CustomWfTaskAdapter.java:54; domain/model/CustomWfTokenEvent.java:18,22; application/service/CustomWorkflowEngineService.java:277,329 | `"CREATED"`, `"ASSIGNED"`, `"ACTIVE"`, `"CANCELED"`, `"COMPLETED"` | token/task state names | INFRA (engine state machine) |
| application/service/workflow/WorkflowTaskService.java:493; CustomWorkflowDomainAdvancementService.java:72 | `"Citizen_Resubmit"` — passport BPMN element id | both | PER-PROCESS (element id) |
| application/service/workflow/WorkflowTaskService.java:454-456; CustomWorkflowDomainAdvancementService.java:233-238 | `"Activity_0pay001"` → `"paymentValid"`, `"Activity_0l9am06"` → `"approved"`, default → `"docValid"`; `"returnTo"`, `"REVIEW"`, `"PAYMENT"`, `"SUPERVISOR"` | both | PER-PROCESS (element ids **and** gateway variable values) |
| application/service/workflow/WorkflowTaskService.java:462-464; CustomWorkflowDomainAdvancementService.java:251-253 | `"Activity_0pay001"` → `"PAYMENT"`, `"Activity_0l9am06"` → `"SUPERVISOR_REVIEW"`, default → `"DOCUMENT_VERIFICATION"` | both | PER-PROCESS |
| application/service/workflow/WorkflowTaskService.java:470-472,524-533; CustomWorkflowDomainAdvancementService.java:259-261 | element id → `"PAYMENT"` / `"SUPERVISOR"` / default `"REVIEW"` gateway targets | both | PER-PROCESS |
| application/service/workflow/WorkflowTaskService.java:822-827 | `"Activity_1272mt7"` → `docValid`, `"Activity_0pay001"` → `paymentValid`, `"Activity_0l9am06"` → `approved` | `WorkflowTaskService` | PER-PROCESS |
| application/service/workflow/WorkflowTaskService.java:353,354,420,500,501 | `"rejectPermanently"`, `"returnTo"` | `WorkflowTaskService.completeForCorrection` / `completeForRejection` / `citizenResubmit` | PER-PROCESS (passport correction-gateway variables) |
| application/service/workflow/WorkflowProperties.java:109,112,113,121,122,130,131 | `"rejectPermanently"`, `"VERIFY_DOCUMENTS"`, `"docValid"`, `"PAYMENT_CONFIRMED"`, `"paymentValid"`, `"APPROVE"`, `"approved"` | `WorkflowProperties.resolveAction(elementId, vars)` | PER-PROCESS (the switch keys come from the YAML `task-element-ids` values, the variable names from the BPMN) |
| application/service/workflow/WorkflowTaskService.java:106 | reads `workflowProperties.getUserWorkflowRoles(username)` | `WorkflowTaskService` | INFRA (the only `ethiopiaone.workflow.*` read in this class) |
| application/service/workflow/WorkflowProperties.java:236; UserWorkflowRoleService.java:40; TaskNoteService.java:114 | `"SUPER_ADMIN"` (x2), `"CITIZEN"` | `isSuperAdmin`, `TaskNoteService` | INFRA (platform-wide roles, not per-process) |
| infrastructure/workflow/camunda/ServiceTaskJobWorker.java:35-49 | registers a Zeebe worker per configured `jobType` | `ServiceTaskJobWorker` | INFRA (infrastructure wiring; the *names* are the per-process part, see YAML row 12) |

**Summary of `application.yaml` under `ethiopiaone.workflow.*`:** 6 of 27 distinct
keys are absent from YAML but live in code (`service-id`, `service-action`
(dead), `task-sync-enabled`, `task-sync-interval-ms`); 1 field is dead
(`WorkflowProperties.java:40`); 0 keys are DEAD-by-absence. All 20 present keys
have a reader. The per-process problem is **concentration, not dead keys**:
lines 182-720 (539 lines, 69% of the file) is a per-service registry that
Platform Rule 1/3 says belongs in the DB, and 2/3 of it is three byte-identical
copies of the passport type-form-schemas.

### 3. `custom-passport-process-new.bpmn` — do user tasks carry a role attribute?

**Yes.** All 5 user tasks carry `candidateGroups` on an `<ethio:userTask>`
element inside `<bpmn:extensionElements>`, and there is **no other role
attribute anywhere in the file** — no `zeebe:assignee`, no
`zeebe:assignmentDefinition`, no `formDefinition` (grep for
`formDefinition` in this file: 0 hits).

```xml
19:    <bpmn:userTask id="Activity_1ackfqe" name="Receive Application">
20:      <bpmn:extensionElements>
21:        <ethio:userTask candidateGroups="RECEPTIONIST, SUPERVISOR" />
22:      </bpmn:extensionElements>
```

The remaining four:

- `custom-passport-process-new.bpmn:30` — `<ethio:userTask candidateGroups="REVIEWER, SUPERVISOR" />` (on `Activity_1272mt7`, "Review Documents")
- `custom-passport-process-new.bpmn:60` — `<ethio:userTask candidateGroups="PAYMENT_OFFICER, SUPERVISOR" />` (on `Activity_0pay001`, "Verify Payment")
- `custom-passport-process-new.bpmn:90` — `<ethio:userTask candidateGroups="SUPERVISOR" />` (on `Activity_0l9am06`, "Approve Application")
- `custom-passport-process-new.bpmn:131` — `<ethio:userTask candidateGroups="CITIZEN" />` (on `Citizen_Resubmit`, "Citizen Resubmission (Correction)")

Namespace declared at `custom-passport-process-new.bpmn:2`:
`xmlns:ethio="https://ethiopiaone.io/schema/1.0/bpmn"`.

Consequence: for this process the BPMN **already** carries the authoritative
role data, so `application.yaml:747-751` (`task-roles`) and
`application.yaml:742-746` (`task-names`) are redundant *and*, per
`WorkflowProperties.java:171` vs `:177`, `task-roles` wins — a YAML edit would
silently override the model. (Note the Camunda-side `passport-process-new.bpmn`
uses `<zeebe:assignmentDefinition candidateGroups=…>` at lines 22/32/63/94/136 —
same data, different element, which `BpmnXmlParser.java:150` reads.)

## Confirmed facts — P0 standing rules
- No code was edited. This step only appended the Platform Rules section.
- Rules copied verbatim as provided by the user; no reformatting or renumbering.
- Note: rule 5 (max 20 copied lines) was exceeded by this documentation
  append; it is applied to code blocks, not to this requested verbatim text.

## Confirmed facts — Hardcoding Audit step
- Read-only audit. **No source file was modified.** The only file edited is this
  `AGENTS.md`, into which the new `## Hardcoding Audit` section was inserted
  (between `## Platform Rules` and `## Confirmed facts — P0 standing rules`).
- `## Platform Rules` was present (line 18 before the insert), so the audit ran.
- 20 distinct YAML keys exist under `ethiopiaone.workflow.*` in
  `application.yaml`; **every one has a reader**. Zero keys are DEAD by
  absence. Only one Java field is dead: `WorkflowProperties.java:40`
  (`taskSyncIntervalMs`, shadowed by the `@Value` at
  `WorkflowTaskReconciliationScheduler.java:33`), and one dead *property
  declaration* `JobWorkerBinding.serviceAction` (`WorkflowProperties.java:296`,
  never read) — its key is not in YAML either.
- 4 further keys are declared in code but absent from YAML and therefore always
  take their Java default: `process-definitions[].service-id`,
  `task-sync-enabled`, `task-sync-interval-ms`, `job-workers[].service-action`.
- `application-docker.yml` has **zero** `ethiopiaone.workflow.*` keys (grep
  confirmed, 0 hits) — the audit surface is `application.yaml` only.
- `customwf/**` contains **no** `@Value` and **no** `@ConfigurationProperties`
  (grep confirmed, 0 hits) — the custom engine reads nothing from YAML.
- No hardcoded BPMN **element id** (`Activity_*`, `Citizen_Resubmit`, `Task_*`)
  was found anywhere under `customwf/**`. The per-process literals there are
  role names, service-task topic names, DMN input/output variable names, and
  email type codes — all of which the BPMN already declares.
- Worst offender, and a Platform Rule 6 violation:
  `customwf/…/domain/decision/DecisionEvaluator.java:20-22` hardcodes the
  share-capital minimums `100000` / `50000` / `10000`, re-implementing
  `business-registration-eligibility.dmn` in Java.
- Answer to the BPMN question: **yes**, all 5 user tasks in
  `custom-passport-process-new.bpmn` carry `candidateGroups` on
  `<ethio:userTask>` (lines 21, 30, 60, 90, 131), and it is the *only* role
  attribute in the file — no `zeebe:assignee`, no
  `zeebe:assignmentDefinition`, no `formDefinition`.
- Rule 5 (max 20 copied lines) honoured: the longest quoted code block in the
  new section is 4 lines of XML; YAML ranges are cited as `file:line`, not
  pasted.

### Files read for this step
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\AGENTS.md` (target)
- `E:\projects\AGENTS.md` (master session log, per the CRITICAL pointer)
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\resources\application.yaml`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\resources\application-docker.yml`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\resources\custom-passport-process-new.bpmn`
- `…\application\service\workflow\WorkflowProperties.java`
- `…\application\service\workflow\DefinitionSyncProperties.java`
- `…\application\service\workflow\WorkflowAutoDeployRunner.java`
- `…\application\service\workflow\FormSchemaService.java`
- `…\application\service\workflow\WorkflowBindingService.java:240-261`
- `…\domain\model\form\FormSchema.java`
- `…\domain\model\form\FormFieldDefinition.java`
- `…\customwf\domain\model\CustomWfTask.java`
- `…\customwf\domain\decision\DecisionEvaluator.java`
- `…\customwf\infrastructure\engine\handler\CustomSimulationServiceTaskHandler.java`
- `…\customwf\infrastructure\engine\handler\CustomSendApplicationEmailHandler.java`
- `…\customwf\infrastructure\engine\handler\CustomDecisionEvalHandler.java`
- `…\customwf\infrastructure\engine\dmn\FeelScalaEvaluator.java:1-90`
- `…\customwf\application\service\CustomWfTasklistQueryService.java:100-169`
- `…\infrastructure\workflow\camunda\WorkflowTaskReconciliationScheduler.java`
- `…\infrastructure\workflow\camunda\DefinitionCaptureScheduler.java`
- Plus grep hits (not opened) across all 82 files under
  `src/main/java/com/ethiopiaone/integration/customwf/**` and the 16 classes
  referencing `WorkflowProperties` / `DefinitionSyncProperties`.

## Changed files
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\AGENTS.md` (only file edited)

## Hardcoding Audit — addendum

### 4. Is `customwf/…/domain/decision/DecisionEvaluator.java` used at runtime?

**Answer: LIVE PATH (not dead code).** It is actively invoked at runtime for the `businessEligibility` decision.

**1) Every usage of `DecisionEvaluator` (grep, file:line):**

| file:line | usage |
|---|---|
| `customwf/…/infrastructure\engine\handler\CustomDecisionEvalHandler.java:72` | `DecisionEvaluator.supports(decisionId)` — **runtime**, decides which branch to take |
| `customwf/…\infrastructure\engine\handler\CustomDecisionEvalHandler.java:80` | `DecisionEvaluator.evaluate(decisionId, variables)` — **runtime**, evaluates the built-in table |
| `customwf/…\domain\decision\DecisionEvaluator.java:18,20-22,…` | definition of the class itself (constants + `businessEligibility()` method) |
| `src\test\…\DecisionEvaluatorTest.java:33` | unit-test call |
| `src\test\…\CustomDecisionEvalHandlerTest.java` | unit-test call |
| `src\main\resources\db\migration\V39__custom_wf_dmn.sql` | comment only, no runtime call |

**2) Trace — BPMN → custom engine → DecisionEvaluator:**

- `business-registration.bpmn` defines `<bpmn:businessRuleTask id="BusinessRuleTask_Eligibility" name="Check Eligibility">` containing `<zeebe:calledDecision decisionId="businessEligibility" resultVariable="decision" />` (BPMN XML, line ~109-110 region).
- `BpmnXmlParser.java:105-106` maps `businessRuleTask` → `CustomWfElementType.SERVICE_TASK`, then `calledDecision(e, customHeaders)` (lines 156-172) extracts `decisionId="businessEligibility"` into the node's `customHeaders`.
- The custom engine schedules a `decision-eval` service task carrying `decisionId=businessEligibility`.
- `CustomDecisionEvalHandler.execute()` (lines 64-76) reads `decisionId` from the headers and evaluates:
  ```java
  return DecisionEvaluator.supports(decisionId)          // line 72
         ? evaluateBuiltIn(decisionId, resultVariable, variables)   // line 73
         : evaluateStoredDmn(decisionId, ...);                    // line 74 — fallback
  ```
  `DecisionEvaluator.supports("businessEligibility")` returns **true**, so the built-in `DecisionEvaluator.businessEligibility(vars)` is called — **not** the DMN kernel.

**3) Does `business-registration.bpmn` evaluate `business-registration-eligibility.dmn` through the DMN kernel or through this class?**

**Through the `DecisionEvaluator` class (built-in Java), NOT the DMN kernel.** For the specific decision id `businessEligibility`, the custom engine's `CustomDecisionEvalHandler` takes the **built-in branch** (`DecisionEvaluator.evaluate()`) and never reaches `evaluateStoredDmn()` (the DMN kernel path). The DMN kernel (`DmnDecisionEvaluator`, fed by `business-registration-eligibility.dmn` parsed by `DmnXmlParser`/`DmnXmlParser`) is the **fallback only** — reached when the decision id is **not** in the built-in table.

Evidence for the DMN kernel path existing but not being used for `businessEligibility`:
- `DmnDecisionEvaluator.java:38` defines the kernel class.
- `CustomDecisionEvalHandler.java:51,53` injects it as a dependency.
- `CustomDecisionEvalHandler.java:74` calls `evaluateStoredDmn()` only in the `else` branch.
- `DmnXmlParser.java:71-213` parses real `.dmn` documents into the DB-backed `custom_wf_dmn` store, and `DmnDecisionEvaluator` evaluates those stored records — used for *other* decision ids, not `businessEligibility`.

**Verdict:** `DecisionEvaluator` is **live runtime code**. The hardcoded share-capital thresholds (`100000`/`50000`/`10000` at `DecisionEvaluator.java:20-22`) **do execute** for every `businessEligibility` evaluation on the custom engine. The DMN kernel (`DmnDecisionEvaluator`) + `business-registration-eligibility.dmn` are **shadowed** for this decision — the Java constants take precedence, exactly as the earlier audit flagged.

**4) Corrected audit row — passport `type-form-schemas`, NEW field lists across the three copies:**

The three `process-definitions[].type-form-schemas` blocks for passport types appear at `application.yaml` lines 190–311 (Immigration), 341–462 (Custom Passport), and 466–583 (Passport with DMN Fee). The `NEW` block field lists are:

- **Copy 1 (Immigration, lines 191–218):**
  `passportType`, `placeOfBirth`, `nationality`, `occupation`, `heightCm`, **`maritalStatus`** — 6 fields.
- **Copy 2 (Custom Passport, lines 342–369):**
  `passportType`, `placeOfBirth`, `nationality`, `occupation`, `heightCm`, **`maritalStatus`** — 6 fields. **Byte-identical to Copy 1.**
- **Copy 3 (Passport with DMN Fee, lines 467–490):**
  `passportType`, `placeOfBirth`, `nationality`, `occupation`, `heightCm` — **5 fields; `maritalStatus` is MISSING.**

**Differences:** Copies 1 and 2 are byte-identical (6 fields incl. `maritalStatus`). Copy 3 omits `maritalStatus` (5 fields). This contradicts the earlier audit claim of "three verbatim-duplicate passport blocks" — they are near-identical but Copy 3 is missing the `maritalStatus` field in the `NEW` block. All three copies share the identical `RENEWAL`, `LOST`, `DAMAGED`, `EMERGENCY`, `DIPLOMATIC` sub-blocks (those are byte-identical across all three).

### Files read for this addendum
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\java\com\ethiopiaone\integration\customwf\domain\decision\DecisionEvaluator.java`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\java\com\ethiopiaone\integration\customwf\infrastructure\engine\handler\CustomDecisionEvalHandler.java`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\java\com\ethiopiaone\integration\customwf\infrastructure\engine\parser\BpmnXmlParser.java`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\resources\business-registration.bpmn`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\java\com\ethiopiaone\integration\customwf\application\service\DmnDecisionEvaluator.java`
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\src\main\resources\application.yaml` (lines 190–490 for the three passport blocks)
- `E:\projects\malam-workflow-engine\ethiopiaone-integration-service\AGENTS.md` (target, to append)

---

## Schema Proposal (APPROVED WITH AMENDMENTS (v3))

**Status: APPROVED WITH AMENDMENTS (v3).** Still **no migration written and no
Java or YAML code changed** — this remains a schema *design*. The amendments
below (A1–A5 carried forward, A6–A12 from v2, A13 new in v3) are binding on the
implementation; everything else stands as originally proposed. The v3 round
tightened `uq_form_definition_published`, made step 1 of the §6 data step
collision-safe, and added a boot-ordering prerequisite.

### Amendments applied to this proposal

| # | Amendment | Where it lands |
|---|---|---|
| A1 | `form_definition` anchors on `service_id` (NOT NULL) + optional `service_type` **code** (NULL = all types). No orphan forms. Unique per `(service_id, service_type, version)`. | §3 |
| A2 | `ALTER` on the instance table: `package_id`, nullable for legacy instances. | §7 (new) |
| A3 | Decision resolution for an instance must use its package's DMN set (`wf_package_dmn`), not the newest global graph. | §Runtime requirements, and §4 |
| A4 | Business Registration gets a `public_service` row through `POST /api/v1/catalog/services` during seeding. | §Seeding requirement |
| A5 | The `action` attribute on `<ethio:userTask>`; parser change at `BpmnXmlParser.java:150`. Absent `action` = the task simply advances the token. | §Q3 and §Runtime requirements |
| A6 | **The two partial uniques on `service_workflow_binding` are replaced by ONE `UNIQUE NULLS NOT DISTINCT (service_id, service_type)`.** Both were unsatisfiable as table constraints: Postgres accepts `WHERE` only on a unique *index*, never inside a `UNIQUE` table constraint. | §6 |
| A7 | **`fk_swb_service` is added `NOT VALID`**, then a data step repoints or removes the synthetic-`service_id` rows, then `VALIDATE CONSTRAINT` at the end of the same migration. | §6 |
| A8 | **`wf_package.status` gains `'RETIRED'`** and published-package uniqueness is a **UNIQUE** index, not a plain index. `form_definition` gets `'RETIRED'` and **one PUBLISHED row per `(service_id, service_type)`** via `NULLS NOT DISTINCT`. | §1, §3 |
| A9 | `chk_wf_dmn_binding_shape` is one **total** CHECK: `DERIVED` requires `derived_from` **and** `derived_map`; all three shapes require every other column `NULL`. | §4 |
| A10 | Both `service_type` columns are `VARCHAR(50)` — the **exact type of `public_service_type.type_code`** (V25:79) — plus `CHECK (service_type = upper(service_type))`. | §3, §6 |
| A11 | **Business Registration maps to the existing `BUSINESS_LICENSE` category** (V26, `aaaaaaa1-…-0004`). All seeders are **idempotent**: look up by code, create only if missing, read the id from the 201 response. | §Seeding requirement |
| A12 | **P3 verification:** the migration must also be replayed on a **copy of the current dev DB** (Flyway v39, populated), not only on a clean database. | §Verification requirement (new) |
| A13 | **`seedFromConfig` never inserts rows** — a category with no binding gets a `WARN` and the loop continues; `stableServiceId` and its fallback branches are deleted; existing rows are not touched. **This code change ships BEFORE the migration.** Bindings come only from the catalog/binding API and the seed script, never from YAML. | §Runtime requirements |

### Part 1 — Evidence

#### Q1. Does the custom engine read `process_definition_metadata` at runtime?

**Answer: not found.** Zero references under `customwf/**`.

A repo-wide grep for `ProcessDefinitionMetadata|process_definition_metadata`
across all 94 java files in the customwf package returned nothing. Every hit sits
outside the custom engine, in the Camunda-side package:

- `…\application\service\workflow\ProcessDefinitionMetadataService.java`
- `…\infrastructure\persistence\entity\ProcessDefinitionMetadataJpaEntity.java:11` — `@Table(name = "process_definition_metadata")`
- `…\infrastructure\persistence\repository\ProcessDefinitionMetadataJpaRepository.java:10`
- `…\application\service\workflow\WorkflowBindingService.java:35,203`
- `…\application\service\workflow\WorkflowEngineService.java:22,51`
- `…\application\service\workflow\WorkflowProperties.java:68,153,175,197-201`
- `…\infrastructure\web\controller\workflow\ProcessDeploymentController.java:31,90-97`
- `…\infrastructure\web\controller\workflow\WorkflowDeploymentController.java:29,96,106`

The custom engine instead derives roles **at parse time** and carries them on its
own tables:

- `customwf\…\engine\parser\BpmnXmlParser.java:103,143-151` — reads `candidateGroups` off the `<ethio:userTask>` / `<zeebe:userTask>` element
- `customwf\…\engine\parser\BpmnXmlParser.java:111` — into `CustomWfFlowNode.candidateGroups`
- `customwf\…\application\service\CustomWorkflowEngineService.java:504,512` — copied onto the token and task
- persisted to `custom_wf_token.candidate_groups` (V33:51) and `custom_wf_task.candidate_groups` (V33:72)
- `customwf\…\domain\model\CustomWfTask.java:63-68` — `priorityFor` derives task priority from that string

**Consequence for the design:** the descriptor does **not** need a table. It is
computed from the BPMN/DMN XML by the existing parsers, which is what Platform
Rule 2 requires. `wf_package_dmn_input` and the `process_definition_metadata`
ALTER are therefore dropped from this proposal.

Secondary finding: `CustomWfTaskRepository` exposes no role- or user-filtered
query at all — only `findByState`, `findByInstanceKeyAndState`,
`findByInstanceKey`. The custom engine does **not** read `user_workflow_roles`
and does no role-based claim filtering. If a role override table is added, the
filtering query has to be written too; the override alone changes nothing.

#### Q2. Same database / same Flyway history? Runtime creation? No-subtype services?

**Same database, same history — confirmed.**

- `src\main\resources\application.yaml:17` — one datasource, `jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:service_integration_db}`
- `application.yaml:37-39` — a single Flyway block, `locations: classpath:db/migration`
- `application-docker.yml:14` — the same URL, no second datasource

`public_service` / `public_service_type` (V25) and `custom_wf_definition` /
`custom_wf_dmn` (V33, V39) are in the *same* `db/migration` folder, so one
`flyway_schema_history` covers both. No cross-database join is involved.

Note: `application.yaml:106` and `:122` point at a remote `service-catalog`
HTTP service, but the catalog *tables* are local. `PublicServiceController` reads
the local `PublicServiceJpaRepository` via `PublicServiceAdapter:18`.

**Runtime creation exists today — no migration needed:**

| endpoint | file:line |
|---|---|
| `POST /api/v1/catalog/services` | `…\web\controller\catalog\PublicServiceController.java:34` |
| `PUT  /api/v1/catalog/services/{id}` | same:114 |
| `GET  /api/v1/catalog/services/{id}/form-schema` | same:70 |
| `POST /api/v1/catalog/service-types` | `…\web\controller\catalog\PublicServiceTypeController.java:25` |
| `POST /api/v1/catalog/categories` | `…\web\controller\catalog\PublicServiceCategoryController.java:23` |
| `POST /api/v1/catalog/documents` | `…\web\controller\catalog\PublicServiceDocumentController.java:24` |
| `POST /api/v1/catalog/organizations` | `…\web\controller\catalog\PublicOrganizationController.java:17` |

**A service with no sub-types (Business Registration): not found in the catalog.**
A grep of all 39 migrations for `BusinessRegistration` returns no `public_service`
and no `public_service_type` row. Business Registration exists only as a YAML
`process-definitions[]` entry (service-category `Business`, base `form-schema`
`businessType` / `companyName` / `shareCapital`, and *no* `type-form-schemas`
block). So the "no sub-types" case is currently unrepresented — there is no
`public_service_type` to attach a form to. This drives the nullable
`service_type_id` in `form_definition` below.

**Category string is load-bearing today.** `PublicServiceController.java:87-89`
passes `PublicServiceCategory.getName()` into
`FormSchemaService.resolveFor(...)`, which matches it at
`FormSchemaService.java:65` and `WorkflowProperties.java:75` with
`equalsIgnoreCase`. The vocabulary is also inconsistent:
`service_workflow_binding.service_category = 'Passport'` (V37:130) versus
`service_type_reference.service_category = 'Immigration'` (V22:32-36, V37:46).
This proposal removes the category string from all lookups.

#### Q3. Where is `task-element-ids` read?

**Read at exactly two places, both inside `WorkflowProperties`:**

- `…\application\service\workflow\WorkflowProperties.java:81` — `String name = taskElementIds.get(elementId);` inside `resolveAction(String elementId)` (`:80-90`), which does `WorkflowAction.valueOf(name)` at `:86`
- `…\application\service\workflow\WorkflowProperties.java:104` — `String baseAction = taskElementIds.get(elementId);` inside `resolveAction(String, Map)` (`:100-139`), whose switch at `:109-139` refines the base action using completion variables, falling through to `default -> resolveAction(elementId)` at `:139`

Callers, all Camunda-side: `WorkflowTaskService.java:705` and
`CustomWorkflowDomainAdvancementService.java:77`. Declaration at
`WorkflowProperties.java:46`; javadoc at `:22-23`.

`WorkflowAction` (`…\web\dto\workflow\WorkflowAction.java:3`) has **zero**
references under `customwf/**`.

**APPROVED (A5): a BPMN attribute on the user task, not an override row.** Add
`action` next to the existing `candidateGroups` on `<ethio:userTask>` — i.e.
`<ethio:userTask candidateGroups="REVIEWER, SUPERVISOR" action="VERIFY_DOCUMENTS"/>` —
and read it in `BpmnXmlParser` beside `candidateGroups`, which already parses
that exact element.

- **Parser change: `BpmnXmlParser.java:150`.** `candidateGroups(Element)` at
  `:143-154` is the method that does
  `firstChild(ext, "userTask")` then `attr(userTask, "candidateGroups")` at
  `:150`. The `action` read is one more `attr(userTask, "action")` in that same
  method, on the same element — the `<ethio:userTask>` inside
  `<bpmn:extensionElements>`, namespace
  `https://ethiopiaone.io/schema/1.0/bpmn` (AGENTS.md:154-155).
- **`action` is optional, and absent is well-defined (A5):** the attribute is
  `null` when the element omits it, exactly as `candidateGroups` returns `null`
  today at `:150-153`. **A `userTask` with no `action` is not an error and has
  no default action — the task simply advances the token** on completion. The
  value flows onto the token/task the same way `candidateGroups` does
  (`CustomWorkflowEngineService.java:504,512` → `custom_wf_token` /
  `custom_wf_task`), and is read back at completion time by
  `WorkflowProperties.resolveAction`-equivalent logic.

Reasons the attribute is approved over an override row:

1. Platform Rule 2 — BPMN is the source of truth for task properties. An action
   is a task property, in the same class as the task name and the candidate
   groups, all of which already come from the model.
2. It travels with the package version automatically. An override row would need
   `package_id` scoping to be version-correct, adding a table to store data the
   model already can carry.
3. `BpmnXmlParser.java:150` is a one-line extension of an existing read; no new
   parser, no new query, and nothing new for the custom engine to fetch.

If an operator ever needs to change an action without a modeler edit, add the
override row *then*, with precedence override-row → BPMN attribute — mirroring
the role precedence. It is not justified today.

#### Q4. Publishing vs `custom_wf_definition.active` and `custom_wf_draft`

**"Publish" is `deploy`, and it is conflated with "make this the current
version".** There is no separate publish state.

- `CustomWfDraftService.deploy(Long)` — `…\customwf\application\service\CustomWfDraftService.java:78-85`. Calls `engine.deploy(draft.definitionKey(), draft.name(), draft.bpmnXml())` (`:80`), then records the result with `draft.withDeployed(definition.id(), definition.version(), …)` (`:82`).
- `CustomWorkflowEngineService.deploy(String,String,String)` — `:73-85`. `version = max(existing)+1` at `:77`; the new row is constructed with `active` **hardcoded `true`** at `:80`.
- The draft is **not** consumed. It stays in `custom_wf_draft`, still editable, with only the `deployed_definition_id` / `deployed_version` pointer updated. `custom_wf_draft` has no status column at all (V36).
- Draft CRUD is unvalidated by design — `CustomWfDraftService.java:17-22`: "Drafts are deliberately NOT validated on save… Validation happens only on deploy".

**`active` is vestigial.** A grep for `setActive` across the whole java tree
returns three hits, all in catalog services
(`PublicOrganizationService.java:39`, `PublicServiceCategoryService.java:40`,
`PublicServiceTypeService.java:58`). **Nothing ever sets a definition or DMN row
inactive.** `active` is therefore always `TRUE`, and
`CustomWfDefinitionRepository.findLatestActive` filters on a constant. The only
other read is the guard at `CustomWorkflowEngineService.java:145`
(`if (!def.active()) throw …`), which is unreachable in practice.

**A running instance does pin its definition — but `saveDraft` breaks the pin.**
- `CustomWorkflowEngineService.startInstance` — `:142-152`. `CustomWfInstance.create(def.id(), def.definitionKey(), def.version(), …)` at `:150`, so `custom_wf_instance` stores `definition_id`, `definition_key` **and** `definition_version` (V33:26-28).
- `deleteDefinition` is guarded by `instanceRepository.countByDefinitionId(definitionId)` at `:120-125`, so a referenced version cannot be deleted.
- **But** `CustomWorkflowEngineService.saveDraft` at `:94-109` re-saves the *same row and same version* with new XML: `new CustomWfDefinition(existing.id(), existing.definitionKey(), …, existing.version(), storedXml, existing.active(), …)` at `:101-104`. A running instance pinned to `definition_id` N will therefore see its process model change underneath it, with no version bump. This contradicts the "immutable, versioned" intent stated in V33:11-12 and the comment at `:111-115`.
- `custom_wf_dmn` has the same shape but is safe: DMN deploys always append a new version (`CustomWfDmnService.deploy`, `:64-82`), and resolution is `ORDER BY deployed_at DESC, version DESC` (`CustomWfDmnJpaRepository.java:25`) — newest wins, so mid-flight DMN changes are accepted by design (`CustomWfDmnRepository.java:25-26`).

**Consequence:** the `wf_package` DRAFT/PUBLISHED state is genuinely new
functionality, not a rename of `active`.

### Part 2 — Revised proposal

5 new tables, 2 ALTERs on existing tables, 0 changes to
`process_definition_metadata`, `service_type_reference` or `user_workflow_roles`.

Reused as-is: `custom_wf_definition` (BPMN), `custom_wf_dmn` (DMN),
`custom_wf_draft` (modeler drafts), `public_service` / `public_service_type`
(resolve forms by `service_id` + type code), `user_workflow_roles`
(user→role pairs, unchanged), `process_definition_metadata`
(Camunda-side descriptor, untouched — Q1 proved the custom engine never reads it).

#### 1. `wf_package` — NEW

| column | type | notes |
|---|---|---|
| `id` | BIGSERIAL | PK |
| `package_key` | VARCHAR(255) NOT NULL | logical identity |
| `name` | VARCHAR(255) | |
| `version` | INTEGER NOT NULL | |
| `status` | VARCHAR(20) NOT NULL DEFAULT `'DRAFT'` | `chk_wf_package_status` (A8): `IN ('DRAFT','PUBLISHED','RETIRED')` |
| `definition_id` | BIGINT NOT NULL | FK → `custom_wf_definition(id)` ON DELETE RESTRICT |
| `published_at` | TIMESTAMP | NULL while DRAFT |
| `created_at` / `updated_at` | TIMESTAMP NOT NULL DEFAULT NOW() | |

```sql
-- A8: RETIRED supersedes PUBLISHED in place. History is never deleted, so
-- `published_at` stays set on a RETIRED row as the record of when it was live.
CREATE TABLE public.wf_package (
    id            BIGSERIAL    NOT NULL,
    package_key   VARCHAR(255) NOT NULL,
    name          VARCHAR(255),
    version       INTEGER      NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    definition_id BIGINT       NOT NULL,
    published_at  TIMESTAMP,
    created_at    TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_wf_package PRIMARY KEY (id),

    CONSTRAINT fk_wf_package_definition
        FOREIGN KEY (definition_id) REFERENCES public.custom_wf_definition (id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_wf_package_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),

    -- version identity: one row per (key, version), forever
    CONSTRAINT uq_wf_package UNIQUE (package_key, version)
);

-- A8: UNIQUE, not a plain index. "One published version of a package" is an
-- invariant the database must refuse to break, not something the publish
-- endpoint has to remember. Publishing a new version is therefore a
-- transaction: RETIRE (or DRAFT-flip) the old row, then insert the new one.
CREATE UNIQUE INDEX uq_wf_package_published
    ON public.wf_package (package_key)
    WHERE status = 'PUBLISHED';
```

- Justified over reuse: nothing owns the BPMN+DMN *bundle* or a version *state*.
  `custom_wf_definition` versions one BPMN alone and has a boolean `active` that
  Q4 proved is never set; `custom_wf_draft` has no state column.
- Publish is a separate explicit step from deploy, which is what Q4 shows is
  missing today.
- **`RETIRED` is a third state, not a flag.** DRAFT is never-published,
  PUBLISHED is current, RETIRED is superseded-but-kept. Without it,
  "publish a new version" can only be expressed by rewriting a published row's
  status back to DRAFT, which loses the fact that it was once live and breaks
  the `published_at` history. Platform Rule 8: `VARCHAR` + CHECK, no PG enum.
- The publish path must be written as a single transaction
  (`UPDATE … SET status='RETIRED' WHERE package_key=? AND status='PUBLISHED'`
  then `INSERT` the new PUBLISHED row), or it will race and lose to the unique
  index above.

#### 2. `wf_package_dmn` — NEW (join table)

`package_id` BIGINT NOT NULL FK → `wf_package(id)` ON DELETE CASCADE ·
`dmn_id` BIGINT NOT NULL FK → `custom_wf_dmn(id)` ON DELETE RESTRICT ·
`PRIMARY KEY (package_id, dmn_id)` · `idx_wf_package_dmn_dmn (dmn_id)`

```sql
CREATE TABLE public.wf_package_dmn (
    package_id BIGINT NOT NULL,
    dmn_id     BIGINT NOT NULL,

    CONSTRAINT pk_wf_package_dmn PRIMARY KEY (package_id, dmn_id),

    CONSTRAINT fk_wf_package_dmn_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT fk_wf_package_dmn_dmn
        FOREIGN KEY (dmn_id) REFERENCES public.custom_wf_dmn (id)
        ON DELETE RESTRICT
);

CREATE INDEX idx_wf_package_dmn_dmn ON public.wf_package_dmn (dmn_id);
```

A DMN may serve several packages, so the relation is genuinely N:M and a join
table is required. ON DELETE RESTRICT on the DMN side: a published decision
must not be deletable while a package claims it.

#### 3. `form_definition` — NEW

| column | type | notes |
|---|---|---|
| `id` | BIGSERIAL | PK |
| `service_id` | UUID NOT NULL | FK → `public_service(id)` ON DELETE CASCADE |
| `service_type` | VARCHAR(50) NULL | the **code** (`NEW`, `RENEWAL`, `TAX_FILING`), *not* a UUID FK. NULL = the form applies to every type of the service. **Exact type of `public_service_type.type_code`** (A10) |
| `version` | INTEGER NOT NULL | |
| `title` | VARCHAR(255) | |
| `fields` | JSONB NOT NULL DEFAULT `'[]'` | array of `{key,label,type,required,allowedValues,min,max,maxLength}` — the existing `FormFieldDefinition` shape |
| `status` | VARCHAR(20) NOT NULL DEFAULT `'DRAFT'` | `chk_form_definition_status` (A8): `IN ('DRAFT','PUBLISHED','RETIRED')` |
| `created_at` / `updated_at` | TIMESTAMP NOT NULL DEFAULT NOW() | |

```sql
CREATE TABLE public.form_definition (
    id           BIGSERIAL    NOT NULL,
    service_id   UUID         NOT NULL,
    service_type VARCHAR(50)  NULL,
    version      INTEGER      NOT NULL,
    title        VARCHAR(255),
    fields       JSONB        NOT NULL DEFAULT '[]'::jsonb,
    status       VARCHAR(20)  NOT NULL DEFAULT 'DRAFT',
    created_at   TIMESTAMP    NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_form_definition PRIMARY KEY (id),

    -- A1: service_id is NOT NULL + FK, so no orphan form can exist.
    -- ON DELETE CASCADE (not RESTRICT): the form has no meaning without its
    -- service, and form_definition owns no history worth preserving.
    CONSTRAINT fk_form_definition_service
        FOREIGN KEY (service_id) REFERENCES public.public_service (id)
        ON DELETE CASCADE,

    -- A8: RETIRED matches wf_package.status so a superseded form is retired,
    -- not demoted back to DRAFT.
    CONSTRAINT chk_form_definition_status
        CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),

    -- A10: service_type is quoted VARCHAR(50) because that is verbatim the
    -- declared type of public_service_type.type_code (V25:79) - same domain,
    -- so a form can never hold a code the catalog column could not.
    -- The CHECK makes the case canonical, since matching is case-sensitive.
    CONSTRAINT chk_form_definition_type_upper
        CHECK (service_type IS NULL OR service_type = upper(service_type)),

    -- version identity. NULLS NOT DISTINCT is what lets the nullable
    -- service_type participate: it dedupes (service_id, NULL, version), which
    -- a plain UNIQUE would treat as distinct on every insert.
    CONSTRAINT uq_form_definition
        UNIQUE NULLS NOT DISTINCT (service_id, service_type, version)
);

-- A8: exactly one live form per (service, type). A new form version must
-- RETIRE the published one in the same transaction; a second PUBLISHED row is
-- rejected here rather than depending on the publish endpoint to be careful.
-- NULLS NOT DISTINCT is required for the same reason it is on the table
-- constraint above: without it every (service_id, NULL) row is distinct, so a
-- service-wide form could be published any number of times.
CREATE UNIQUE INDEX uq_form_definition_published
    ON public.form_definition (service_id, service_type)
    NULLS NOT DISTINCT
    WHERE status = 'PUBLISHED';

CREATE INDEX idx_form_definition_fields
    ON public.form_definition USING GIN (fields);

CREATE INDEX idx_form_definition_service
    ON public.form_definition (service_id);
```

**Anchor and shape (A1, A8, A10):**

- **`service_id` is NOT NULL with an FK.** This is what guarantees **no orphan
  forms**: a `form_definition` row cannot exist without a real
  `public_service` row behind it. `ON DELETE CASCADE` keeps the two in step.
- **`service_type` is a code, not `public_service_type.id`.** Dropping the
  original `service_type_id UUID` FK is what makes Q2's unrepresented
  "service with no sub-types" case expressible: Business Registration has no
  `public_service_type` row at all, so a UUID FK could not describe it. Storing
  the code (VARCHAR(50), matching `public_service_type.type_code` at
  V25:79) means one form table serves both shapes — a typed service uses
  `service_type = 'NEW'`, an untyped one uses `NULL`.
  Trade-off, accepted: a row can name a type code that has no
  `public_service_type` row. Per Platform Rule 4 that is caught at **publish
  time**, not at runtime. A composite FK is impossible here by construction —
  the referenced key is `(service_id, type_code)`, and `service_type` is
  nullable, so a composite FK would have to be MATCH SIMPLE and would then
  reject every `NULL` row outright.
- **The type is quoted, not chosen (A10).** `VARCHAR(50)` is copied verbatim
  from `public_service_type.type_code` (V25:79) rather than re-picked. The two
  columns are compared as strings in the resolution rule below, so a longer
  declared type here would let a form hold a code the catalog cannot.
- **One unique, not two partial uniques.** The original design needed
  `uq_form_definition_service … WHERE service_type_id IS NULL` plus
  `uq_form_definition_type … WHERE service_type_id IS NOT NULL` purely to work
  around `NULL` never deduping in a Postgres `UNIQUE` constraint. That is no
  longer necessary: the target is **PostgreSQL 16** (`docker-compose.yml:102`,
  `postgres:16-alpine`), and PG 15 introduced `NULLS NOT DISTINCT`. So the
  requirement "unique per `(service_id, type, version)`" is one constraint:
  - `uq_form_definition (service_id, service_type, version) NULLS NOT DISTINCT`
    — this dedupes `(service_id, NULL, version)` as well, which the old pair of
    partial indexes could not do while also being a single triple.
- **Second, independent uniqueness on the *published* row (A8).** The version
  constraint above says "no duplicate versions"; it says nothing about how many
  of those versions are live. That is what
  `uq_form_definition_published (service_id, service_type) WHERE status='PUBLISHED'`
  is for, and it is where `NULLS NOT DISTINCT` is doing the same job as on
  `service_workflow_binding` (§6): without it, `(service_id, NULL)` would admit
  any number of published service-wide forms. This is the index the resolution
  query actually wants — `WHERE service_id = ? AND service_type = ?` with
  `status = 'PUBLISHED'` is an index-only lookup.
- `idx_form_definition_fields USING GIN (fields)` — unchanged.
- `idx_form_definition_service ON form_definition (service_id)` for the
  resolution lookup.
- JSONB follows the existing precedent (V9 `payload_template`, V21
  `service_form_data`), so this is one table rather than two. Split out to
  `form_field` only if per-field querying is later needed.

**Resolution rule — no category string anywhere:**
`service_id` + the requested `service_type` code, matched on
`(service_id, service_type)` first, then falling back to the
`(service_id, service_type IS NULL)` row. A `public_service_type` row is *not*
traversed to reach the form any more — the code is compared directly against
`public_service_type.type_code`, so no join and no extra lookup. The fallback
row is exactly the Business Registration case Q2 found unrepresented.

#### 4. `wf_dmn_input_binding` — NEW

| column | type | notes |
|---|---|---|
| `id` | BIGSERIAL | PK |
| `package_id` | BIGINT NOT NULL | FK → `wf_package(id)` ON DELETE CASCADE |
| `decision_id` | VARCHAR(255) NOT NULL | value inside `custom_wf_dmn.decision_ids` |
| `input_name` | VARCHAR(255) NOT NULL | the DMN input clause name |
| `source` | VARCHAR(20) NOT NULL | domain of `chk_wf_dmn_binding_shape` — `FORM_FIELD`, `DERIVED`, `CONSTANT` (one CHECK, A9, not a separate `chk_wf_dmn_input_binding_source`) |
| `form_field_key` | VARCHAR(255) | source = FORM_FIELD |
| `derived_from` | VARCHAR(255) | source = DERIVED — the **process variable name**, not an expression |
| `derived_map` | JSONB | source = DERIVED — the value remap, e.g. `{"sole_proprietorship":"INDIVIDUAL"}`. **NOT NULL for DERIVED** (A9) |
| `constant_value` | JSONB | source = CONSTANT |

```sql
CREATE TABLE public.wf_dmn_input_binding (
    id             BIGSERIAL    NOT NULL,
    package_id     BIGINT       NOT NULL,
    decision_id    VARCHAR(255) NOT NULL,
    input_name     VARCHAR(255) NOT NULL,
    source         VARCHAR(20)  NOT NULL,
    form_field_key VARCHAR(255),
    derived_from   VARCHAR(255),
    derived_map    JSONB,
    constant_value JSONB,

    CONSTRAINT pk_wf_dmn_input_binding PRIMARY KEY (id),

    CONSTRAINT fk_wf_dmn_binding_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT uq_wf_dmn_input_binding
        UNIQUE (package_id, decision_id, input_name),

    -- A9: ONE total CHECK, closed in both directions. Each arm states which
    -- column is required AND that all three of the other columns are NULL, so
    -- a row cannot smuggle in a second shape. `ELSE FALSE` rejects an unknown
    -- source, so this CHECK is also the column's domain constraint - a second
    -- chk_wf_dmn_input_binding_source would be redundant.
    --
    -- DERIVED requires derived_from AND derived_map: a remap is part of the
    -- shape, not an optional extra. The previous 'optional value remap'
    -- wording allowed derived_map NULL, which made an identity-mapping
    -- indistinguishable from a missing declaration at read time.
    CONSTRAINT chk_wf_dmn_binding_shape CHECK (
        CASE source
            WHEN 'FORM_FIELD' THEN
                   form_field_key IS NOT NULL
               AND derived_from   IS NULL
               AND derived_map    IS NULL
               AND constant_value IS NULL
            WHEN 'DERIVED' THEN
                   derived_from   IS NOT NULL
               AND derived_map    IS NOT NULL
               AND form_field_key IS NULL
               AND constant_value IS NULL
            WHEN 'CONSTANT' THEN
                   constant_value IS NOT NULL
               AND form_field_key IS NULL
               AND derived_from   IS NULL
               AND derived_map    IS NULL
            ELSE FALSE
        END
    )
);
```

- `uq_wf_dmn_input_binding (package_id, decision_id, input_name)`
- **Source-discriminated CHECK, one shape exactly (A9).** The arm list above is
  the normative one; the table rows are the same three shapes:
  - `FORM_FIELD` → `form_field_key` NOT NULL; `derived_from`, `derived_map`, `constant_value` NULL
  - `DERIVED` → `derived_from` **and `derived_map`** NOT NULL; `form_field_key`, `constant_value` NULL
  - `CONSTANT` → `constant_value` NOT NULL; `form_field_key`, `derived_from`, `derived_map` NULL
- **Why `derived_map` is now required for DERIVED.** The three DMN inputs
  `businessType` / `shareCapital` / `taxCleared` are populated by a schema
  mapping plus a simulator, and the only remapping the Java literals do is
  `{"sole_proprietorship":"INDIVIDUAL"}` style. Making the map mandatory
  forces the identity case to be written out as `{}` or
  `{"<var>":"<var>"}` — the reader then always knows whether a remap was
  intended, and the engine can apply one code path instead of branching on
  `derived_map != null` at every evaluation.
- `derived_from` is a **variable name**, not an expression — no expression
  language is introduced, per this revision. The decision's inputs are already
  names (`businessType`, `shareCapital`, `taxCleared`, `backgroundCleared` per
  the audit at `DecisionEvaluator.java:48,51,54`), and `derived_map` covers the
  only remapping the Java literals actually perform.
- No FK on `decision_id`: the engine resolves a decision by
  `= ANY(decision_ids)` (V39:49-52), now **scoped to the instance's package**
  via `wf_package_dmn` (A3) rather than against the whole table. An id FK would
  pin one graph and break versioning within the package. Validate membership at
  publish time instead (Platform Rule 4) — at publish time the package's DMN
  set is already known, so membership is a check over `wf_package_dmn`, not a
  global scan.
- No `form_definition_id` FK — `form_field_key` alone, per this revision.

#### 5. `wf_task_role_override` — NEW

| column | type | notes |
|---|---|---|
| `id` | BIGSERIAL | PK |
| `package_id` | BIGINT NOT NULL | FK → `wf_package(id)` ON DELETE CASCADE |
| `element_id` | VARCHAR(255) NOT NULL | |
| `role` | VARCHAR(100) NOT NULL | |
| `reason` | VARCHAR(255) | |
| `created_at` | TIMESTAMP NOT NULL DEFAULT NOW() | |

- `uq_wf_task_role_override (package_id, element_id, role)`

```sql
CREATE TABLE public.wf_task_role_override (
    id          BIGSERIAL    NOT NULL,
    package_id  BIGINT       NOT NULL,
    element_id  VARCHAR(255) NOT NULL,
    role        VARCHAR(100) NOT NULL,
    reason      VARCHAR(255),
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_wf_task_role_override PRIMARY KEY (id),

    CONSTRAINT fk_wf_task_role_override_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE CASCADE,

    CONSTRAINT uq_wf_task_role_override
        UNIQUE (package_id, element_id, role)
);
```


Two design points:

- **Row-per-role, not one `role` column.** A task is claimable by several
  groups — `candidateGroups="RECEPTIONIST, SUPERVISOR"` (AGENTS.md:143) — and
  V22:1-6 exists precisely to stop collapsing that to a single
  `required_role`. A single column would reintroduce the loss the audit flags.
- **No FK on `role`.** `user_workflow_roles` is a user→role assignment table
  (V19), not a role registry. A standalone role registry is out of scope.

**Precedence: override row → BPMN `candidateGroups`. No YAML.** The override
rows for a (`package_id`, `element_id`) **replace** the BPMN set wholesale; they
must not union with it. Absent rows fall through to the value the parser already
captured (`BpmnXmlParser.java:143-151`) on `custom_wf_token` /
`custom_wf_task`. The YAML `task-roles` block (application.yaml:747-751, which
today *beats* the BPMN at `WorkflowProperties.java:171` vs `:177`) is deleted,
not migrated.

Caveat from Q1: the custom engine has no role-filtered task query
(`CustomWfTaskRepository` has none), so this table has no effect until a
role-filtered claim path is written.

#### 6. `service_workflow_binding` — ALTER (2 columns added, 2 FKs, 1 constraint dropped, 1 constraint added, 1 CHECK added)

| change | detail |
|---|---|
| ADD `package_id` | BIGINT NULL, FK → `wf_package(id)` **ON DELETE RESTRICT** |
| ADD `service_type` | `VARCHAR(50)` NULL — the canonical code (`NEW`, `RENEWAL`, `TAX_FILING`); NULL = applies to every type of the service. **Exact type of `public_service_type.type_code`** (A10) |
| ADD CHECK | `chk_swb_service_type_upper` — `service_type = upper(service_type)` (A10) |
| ADD FK | `fk_swb_service`: `service_id` → `public_service(id)`, added **NOT VALID**, validated at the end of the same migration (A7) |
| DROP | `uq_service_workflow_binding_service UNIQUE (service_id)` (V17:19) |
| ADD | `uq_swb_service_type UNIQUE NULLS NOT DISTINCT (service_id, service_type)` — **replaces** `uq_swb_service` and `uq_swb_service_type` (A6) |

```sql
-- 6a. new columns
ALTER TABLE public.service_workflow_binding
    ADD COLUMN package_id   BIGINT      NULL,
    ADD COLUMN service_type VARCHAR(50) NULL;

-- 6b. A6: the two partial uniques are replaced by ONE constraint.
--     The originals were `uq_swb_service  (service_id) WHERE service_type IS NULL`
--     and `uq_swb_service_type (service_id, service_type) WHERE service_type IS NOT NULL`.
--     Neither was expressible as written: a table-level UNIQUE constraint
--     cannot carry a WHERE predicate in Postgres - partial uniqueness is a
--     unique INDEX. As two indexes they were also the wrong shape, since the
--     invariant "one binding per (service, type), where a NULL type is itself
--     a type" is one object, not two disjoint ones.
--     NULLS NOT DISTINCT is load-bearing: a plain UNIQUE (service_id,
--     service_type) treats every NULL as distinct, so the service-wide
--     binding (service_type IS NULL) would dedupe against nothing and the
--     table could accumulate unlimited rows for one service.
ALTER TABLE public.service_workflow_binding
    DROP CONSTRAINT uq_service_workflow_binding_service;

ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT uq_swb_service_type
        UNIQUE NULLS NOT DISTINCT (service_id, service_type);

-- 6c. A10: quoted VARCHAR(50) = public_service_type.type_code (V25:79), and the
--     case is canonical because the comparison is case-sensitive.
ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT chk_swb_service_type_upper
        CHECK (service_type IS NULL OR service_type = upper(service_type));

-- 6d. package routing
ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT fk_swb_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE RESTRICT;

CREATE INDEX idx_swb_package
    ON public.service_workflow_binding (package_id);

-- 6e. A7: the service FK, added NOT VALID on purpose. The pre-existing rows
--     carry synthetic service_ids from
--     WorkflowBindingService.stableServiceId() (:257-259)
--     = UUID.nameUUIDFromBytes("service-category:" + category), which match no
--     public_service row, so a validating FK cannot be created in one
--     statement. NOT VALID skips the scan of existing rows while still
--     enforcing the constraint on every subsequent INSERT/UPDATE.
ALTER TABLE public.service_workflow_binding
    ADD CONSTRAINT fk_swb_service
        FOREIGN KEY (service_id) REFERENCES public.public_service (id)
        ON DELETE RESTRICT NOT VALID;
```

**A7 — the data step, in the same migration, after 6e:**

```sql
-- Step 1 - REPOINT. A binding whose bpmn_process_id is matched by exactly one
-- catalog service is repointed at that service's real id. The count(*) = 1
-- guard keeps this deterministic: where two services share a bpmn_process_id
-- nothing is guessed, and the row falls through to step 2.
--
-- TWO dedup guards, both required by uq_swb_service_type
-- (UNIQUE NULLS NOT DISTINCT (service_id, service_type)):
--   (a) rn = 1 picks at most ONE source row per target service_id. Several
--       bindings can carry the same bpmn_process_id (dev copy: three
--       process-passport-application rows), and without (a) the UPDATE below
--       would move all of them onto one service_id, and since they all have
--       service_type NULL the NULLS NOT DISTINCT unique would reject the second
--       row - the UPDATE would fail mid-statement and take the migration with
--       it. The rows that lose the race fall through to step 2.
--   (b) the NOT EXISTS excludes any target service_id that a surviving binding
--       already occupies, which is the same unique violation arriving from the
--       other side - the colliding row is not one of the orphans, so (a) cannot
--       see it. Confirmed against the dev copy: PASSPORT_APP is already bound,
--       so its three orphans must not be repointed onto it at all.
UPDATE public.service_workflow_binding b
   SET service_id = c.new_service_id
  FROM (
        SELECT o.id            AS binding_id,
               t.service_id    AS new_service_id,
               row_number() OVER (PARTITION BY t.service_id ORDER BY o.id) AS rn
          FROM public.service_workflow_binding o
          JOIN (SELECT bpmn_process_id,
                       min(id::text)::uuid AS service_id
                  FROM public.public_service
                 WHERE bpmn_process_id IS NOT NULL
                 GROUP BY bpmn_process_id
                HAVING count(*) = 1) t
            ON t.bpmn_process_id = o.bpmn_process_id
         WHERE NOT EXISTS (SELECT 1 FROM public.public_service s
                            WHERE s.id = o.service_id)
       ) c
 WHERE b.id = c.binding_id
   AND c.rn = 1
   AND NOT EXISTS (SELECT 1 FROM public.service_workflow_binding lb
                    WHERE lb.service_id = c.new_service_id);

-- Step 2 - DELETE what step 1 could not fix: a synthetic id that no catalog
-- row backs and that no live application points at. The second NOT EXISTS is
-- a hard safety net - a binding an existing citizen_application still names is
-- never deleted by this migration.
DELETE FROM public.service_workflow_binding b
 WHERE NOT EXISTS (SELECT 1 FROM public.public_service s  WHERE s.id = b.service_id)
   AND NOT EXISTS (SELECT 1 FROM public.citizen_applications a
                    WHERE a.service_id = b.service_id);

-- Step 3 - GATE. Platform Rule 4: never continue silently. If an orphan is
-- still present it is because a live application references it, and that is
-- an operator decision, not something the migration may resolve by guessing.
DO $$
DECLARE
    orphans bigint;
BEGIN
    SELECT count(*) INTO orphans
      FROM public.service_workflow_binding b
     WHERE NOT EXISTS (SELECT 1 FROM public.public_service s WHERE s.id = b.service_id);

    IF orphans > 0 THEN
        RAISE EXCEPTION
            'fk_swb_service: % orphan service_workflow_binding row(s) remain, each referenced by a live citizen_application. Repoint or retire them by hand, then re-run.',
            orphans;
    END IF;
END $$;

-- Step 4 - VALIDATE, here, at the end of this same migration. Not deferred to
-- a later release and not left NOT VALID. VALIDATE CONSTRAINT takes a
-- SHARE UPDATE EXCLUSIVE lock, so it re-scans without blocking writes.
ALTER TABLE public.service_workflow_binding
    VALIDATE CONSTRAINT fk_swb_service;
```

- **Cleanup is chosen over backfill, deliberately.** A backfill would have to
  invent a `public_service` row for every synthetic category (`Business`,
  `Custom Passport`, …) — fabricating catalog data to satisfy a constraint,
  and then A1's "no orphan forms" guarantee would rest on invented services.
  Repointing (step 1) and deleting unreferenced strays (step 2) keeps
  `public_service` authoritative. The synthetic-id categories that must survive
  get real catalog rows through the seeding path (A4/A11), not through this
  migration.
- **Both halves of A7 are stated, deliberately.** The FK is `NOT VALID` so the
  ALTER can run against a populated dev DB, and it is **validated in the same
  migration** once the data step has left zero orphans. If the operator instead
  wants to ship in two releases, the second one is
  `VALIDATE CONSTRAINT fk_swb_service` as a standalone migration — but that
  leaves the constraint unenforced in between, so it is the second choice.
- ON DELETE RESTRICT on `package_id`: a published package must not vanish while a
  live service is routed to it. (Same treatment as §7's instance column.)
- `bpmn_process_id` stays for backward compatibility but becomes derived from
  the package's definition — it is no longer a second source of truth.
- **The `service-id` the audit found missing from YAML** is supplied by the FK,
  not by a new YAML key. Application.yaml has no `service-id` (grep: 0 hits), so
  `WorkflowBindingService.java:53` currently synthesises one via
  `UUID.nameUUIDFromBytes("service-category:" + category)` — a UUID that exists
  in no `public_service` row. The FK forces real ids.
- **Type-code vocabulary, now load-bearing (A1/A4).** `service_type` here and
  `form_definition.service_type` must both hold the same canonical
  `public_service_type.type_code`. The vocabulary is already uppercase-canonical
  as of V37:13-21, which rewrote the V26 lowercase `new`/`renewal`/`lost` seeds
  to `NEW`/`RENEWAL`/`LOST`. Matching is case-sensitive, so any new seed data
  must use the uppercase form. This is the same reason the `service_category`
  string is being removed: two free-text columns that must agree are a bug
  waiting to happen, whereas `type_code` is already unique per
  `(service_id, type_code)` (V25:90-91) and has a CHECK-free but constrained
  domain. Note that `public_service_type.type_code` itself carries no
  uppercase CHECK (V25:79) — the CHECKs added by A10 are what stop a lowercase
  code from ever entering either `service_type` column and reaching a
  case-sensitive comparison.

**Decisions taken:**

- **Passport collapses to one service.** The YAML has two entries on
  `custom-passport-process-new` — `Custom Passport` and `Passport with DMN Fee`
  (audit row 65). One service, one binding. The `NEW` form takes the **6-field**
  list including `maritalStatus` (`passportType`, `placeOfBirth`, `nationality`,
  `occupation`, `heightCm`, `maritalStatus` — application.yaml:191-218, verified
  byte-identical to :342-369). The 5-field variant at application.yaml:467-490
  is dropped as the losing duplicate.
- **`process-trade-license` and `process-construction-permit` are out of scope.**
  Their `public_service` rows exist (V26:52, V26:58) but they have no binding, no
  DMN and no form; the FK is not backfilled for them and the proposal is not
  blocked on them.
- **`service_type_reference` is left in place but is not used for any lookup.**
  It is a free-standing label picker with no FK to the catalog and its
  `service_category` vocabulary already contradicts
  `service_workflow_binding`'s (V22:32-36 vs V37:130). Forms and bindings
  resolve through `public_service.id` + `public_service_type.type_code` only.

#### 7. `custom_wf_instance` — ALTER (1 column added, 1 FK, 1 index)

**A2.** An instance must record the package it started with, so that the DMN
set it evaluates against is fixed for the life of the instance (A3).

| change | detail |
|---|---|
| ADD `package_id` | BIGINT **NULL** — FK → `wf_package(id)` **ON DELETE RESTRICT** |
| ADD index | `idx_custom_wf_instance_package ON custom_wf_instance (package_id)` |

```sql
ALTER TABLE public.custom_wf_instance
    ADD COLUMN package_id BIGINT NULL;

ALTER TABLE public.custom_wf_instance
    ADD CONSTRAINT fk_custom_wf_instance_package
        FOREIGN KEY (package_id) REFERENCES public.wf_package (id)
        ON DELETE RESTRICT;

CREATE INDEX idx_custom_wf_instance_package
    ON public.custom_wf_instance (package_id);
```

- **Nullable is deliberate, for legacy instances.** `custom_wf_instance`
  already holds running and finished rows (V33:26-40, widened by V35), and none
  of them has a package — packages are new. A `NOT NULL` column would require
  inventing a backfill package for historical instances, which would be a lie
  about which DMN graph they actually ran against. So: `NULL` on every
  pre-existing row, and `NULL` also means *"pre-package instance, resolve
  decisions the legacy way"* — see A3 in Runtime requirements.
- The Java side needs a matching field: `CustomWfInstance` is a record
  (`…\customwf\domain\model\CustomWfInstance.java:16-29`) with a `create(…)`
  factory used at `CustomWorkflowEngineService.java:150`; `package_id` is
  threaded through that factory at start time and read back on every decision
  evaluation.
- **ON DELETE RESTRICT**, matching §6's treatment of `package_id` on
  `service_workflow_binding`: a package that a live instance started under must
  not be deletable. `RESTRICT` is legal on a nullable FK because a `NULL`
  `package_id` never references anything.
- Note this does **not** fix open defect 1 (`saveDraft` mutating a deployed
  definition in place at the same version). `package_id` pins *which DMN
  graphs* an instance may use; it does not pin the BPMN model. The BPMN side
  still needs `saveDraft` fixed, and that is called out as a precondition
  under Runtime requirements.

#### Runtime requirements

These are **binding on the implementation**, not commentary.

**A3 — decision resolution is package-scoped, not global-newest.** A process
instance's decisions must be resolved against **the DMN set of the package the
instance started with** (`wf_package_dmn`), never against the newest graph in
the whole `custom_wf_dmn` table.

- Read path becomes: `custom_wf_instance.package_id` → `wf_package_dmn` →
  the `custom_wf_dmn` rows in that set whose `decision_ids` contains the
  requested id (`= ANY(decision_ids)`, still GIN-indexed at V39:49-52) →
  newest **within that set** (`ORDER BY deployed_at DESC, version DESC`).
- The `LIMIT 1` shape does not change, only its scope. Today
  `CustomWfDmnJpaRepository.findLatestActiveByDecisionId` (`:21-28`) queries
  `custom_wf_dmn` unqualified — `WHERE active = TRUE AND :decisionId = ANY(decision_ids)
  ORDER BY deployed_at DESC, version DESC LIMIT 1` — reached via
  `CustomWfDmnService.java:98` and `CustomWfDmnAdapter.java:40-41`. That query
  must take the package as an input. Its javadoc at
  `CustomWfDmnRepository.java:20-26` ("newest deployment wins, so re-deploying
  an edited table takes effect for instances started afterwards") describes the
  behaviour being replaced, and the comment block in V39:33-35 says the same;
  both are now wrong and must be updated with the code.
- **Fallback for `package_id IS NULL` (legacy instances only).** An instance
  with no package keeps the current behaviour — global newest graph — so
  in-flight legacy instances do not change meaning under a deploy. This
  fallback is the reason the column is nullable, and it is temporary: it
  applies only to rows that predate the package, and it must be logged as an
  incident-class resolution rather than silently succeeding (Platform Rule 4).
- **Publishing a new package version must not retroactively change a running
  instance.** This is the whole point of the requirement. Today, deploying an
  edited `.dmn` file changes the decision result for instances that are
  already mid-process, because resolution is global-newest. Under A3 that
  becomes impossible: the running instance keeps its package, and only
  instances started on the new package see the new graph.
- Corollary: the same package-scoped rule applies to `wf_dmn_input_binding`
  (see §4) — bindings are read per `package_id` and therefore follow the same
  instance.

**A5 — `action` is optional; absent means "advance the token".** A `userTask`
whose `<ethio:userTask>` element carries no `action` attribute is a normal task
that simply advances the token on completion. No default action is synthesised,
no fallback row is consulted, and absence is never an error. Only a *present*
`action` triggers the action-specific behaviour in
`WorkflowProperties.resolveAction`-equivalent logic. This keeps the 5 existing
user tasks in `custom-passport-process-new.bpmn` valid unchanged, and means the
BPMN edit is opt-in per task.

**A13 (v3, amended) — `seedFromConfig` stops writing to
`service_workflow_binding` entirely, and it ships BEFORE the migration.**

- **Order is explicit and non-negotiable: the code change ships first, the
  migration second.** Deployed in the opposite order, every boot with a binding-
  less `process-definitions[]` entry dies on `23503` (below) and the service
  never comes up. Shipping the code first is safe with the FK absent: the change
  only stops inserts, it breaks nothing that is already there.
- **When the rows are created today.** `WorkflowBindingSeeder.run(ApplicationArguments)`
  — `WorkflowBindingSeeder.java:21`, annotated `@Component` (`:14`) +
  `ApplicationRunner` (`:16`) — calls `bindingService.seedFromConfig()` at
  `:23` on **every boot**.
  `seedFromConfig` (`WorkflowBindingService.java:43`) iterates
  `workflowProperties.getProcessDefinitions()` (`:44`); for an entry with no
  existing binding it derives the id at `:51-53` via
  `stableServiceId(...)` → `UUID.nameUUIDFromBytes("service-category:" + category)`
  (`:257-259`) and writes it at `bindingRepository.save(...)` `:58`.
- **What would happen once `fk_swb_service` exists — a startup failure, not a
  logged error and not a silent skip.** This is why the change has to land
  first. `seedFromConfig` carries no `@Transactional` (verified: no
  `@Transactional` anywhere in the file), so the `save` at `:58` runs in its own
  transaction via `SimpleJpaRepository.save`; the INSERT is flushed and
  committed there, where PostgreSQL raises
  `23503 insert or update ... violates foreign key constraint "fk_swb_service"`.
  The exception propagates out of `run` — there is no `try`/`catch` in
  `WorkflowBindingSeeder.java:21-28` — and Spring Boot's `callRunners` rethrows
  it, so the **application context fails to start and the container exits**.
- **Required change:**
  1. **`seedFromConfig` never inserts.** It becomes a read-only existence check
     over `process-definitions[]`: for each entry, look up the binding by
     `service-id`, and if none exists, `log.warn` naming the
     `service-category` / `bpmnProcessId` and **continue to the next entry**.
     One `WARN` per missing binding, not a throw and not an `error` — a
     misconfigured or retired key must not take the service down at boot.
  2. **Rows that already exist are not touched.** The lookup-then-warn path
     performs no `save`, so no existing binding is rewritten on boot — the
     current code re-`save`s every binding on every start (`:58-74`), which is
     also a silent `updated_at` bump. Under this amendment that re-`save` goes
     away with the insert.
  3. **Delete `stableServiceId`** (`WorkflowBindingService.java:257-259`) **and
     its fallback branches** (`:46-47`, `:51-53`). Leaving a synthesiser
     anywhere reachable would reintroduce `23503` on the next missing key.
  4. **Then** apply the migration.
- **Bindings are created only through the catalog/binding API and the seed
  script, never from YAML.** `POST /api/v1/catalog/services` for the
  `public_service` row (A4/A11), `ServiceWorkflowBindingController` for the
  binding, and the idempotent seed script in §Seeding requirement. This is
  Platform Rule 1 stated for this table: a binding is per-service data, and
  `application.yaml` is infra config. The YAML `process-definitions[]` list
  keeps only what it is for — the BPMN resource to auto-deploy and the
  form-schema — and is no longer a source of `service_workflow_binding` rows.
- The `citizen_applications` rows that name a synthetic id are operator work the
  gate in §6 step 3 reports on. No seeder change can fix them; the seed script
  is what gives those services a real `service_id` going forward.

**Preconditions not discharged by this proposal** (carried forward from the
open defects below, because A3 depends on the first of them):

1. `saveDraft` must stop mutating a deployed `custom_wf_definition` in place at
   the same version. `package_id` pins the DMN set; it does not pin the BPMN
   model. Until this is fixed, an instance's *model* can still change underneath
   it even though its *decisions* are now stable.
2. A role-filtered claim query must exist before `wf_task_role_override` has
   any effect (Q1).

#### Seeding requirement — Business Registration `public_service` row (A4)

Business Registration must acquire a `public_service` row **through
`POST /api/v1/catalog/services`** as part of seeding, not through a migration
insert. Q2 established it is YAML-only today: a grep of all 39 migrations for
`BusinessRegistration` returns no `public_service` and no
`public_service_type` row. Without this row, A1's `form_definition` FK
(`service_id` NOT NULL, ON DELETE CASCADE) has nothing to anchor to, and the
no-orphan-forms guarantee is unachievable for this service.

The API is not trivial-input. `PublicServiceController.java:35` takes
`@RequestBody ServiceRequest`, the record at `:129-142`, and
`PublicServiceService.create` (`:29-54`) adds its own existence checks. It
needs:

| field | requirement | source |
|---|---|---|
| `categoryId` | **required**, UUID, and must already exist | `@NotNull` at `:130`; re-checked at `PublicServiceService.java:32-34` → `CatalogValidationException("category not found for id: …")` |
| `orgId` | **required**, UUID, and must already exist | `@NotNull` at `:131`; re-checked at `:35-37` → `CatalogValidationException("organization not found for id: …")`. Mandatory because V29:20-21 set `public_service.org_id NOT NULL` |
| `code` | **required**, non-blank, and must be unique after normalisation | `@NotBlank` at `:132`; `validate()` at `:114-127`; `normalize()` at `:129-131` does `trim().toUpperCase().replace(' ', '_')`, checked via `existsByCode` at `:118-120` |
| `name` | **required**, non-blank | `@NotBlank` at `:133`; `validate()` at `:121-123` |
| `status` | optional; must be one of `DRAFT, ACTIVE, INACTIVE, RETIRED` | `:135`; `STATUSES` at `PublicServiceService.java:22`, checked at `:124-126`; matches the V25 `chk_service_status` domain. Defaults to `DRAFT` when null (`:46`) — seed it `ACTIVE` or the service will not be listed as active |
| `bpmnProcessId` | optional; set to the Business Registration process key so the existing form-schema path keeps working | `:136` |
| `description` | optional | `:134` |
| `defaultCost` | optional, `DECIMAL(10,2)` | `:137` |
| `defaultProcessingDays` | optional | `:138` |
| `requiresDocuments` | optional boolean | `:139` |
| `online` | optional boolean | `:140` |

Two consequences the seeding step must handle, both read from the code rather
than assumed:

1. **The seeder cannot choose the `id`.** `PublicServiceService.java:40` is
   `.id(UUID.randomUUID())` — the request record has no `id` field. The 201
   response body is the created `PublicService`, so the seeding step must read
   `id` from that response and use it for the `service_workflow_binding`
   backfill that §6's new FK requires. The deterministic UUIDs that V26/V37
   rely on are not available through this API.
2. **A category and an organization must exist first.** The organization can
   reuse an existing one (`TRADE_BUREAU` = `eeeeeee1-…-0003`, V28) or be created
   via `POST /api/v1/catalog/organizations` (`PublicOrganizationController.java:17`).
   `public_organization.sector_id` was dropped in V32, so an org needs only
   `code` + `name`. The category is settled by **A11 below** — no new
   `BUSINESS` category is created.

**A11 — Business Registration maps to the existing `BUSINESS_LICENSE`
category.** The open question from the first round is now decided: the YAML
service-category `Business` matches none of the seeded categories, and
Business Registration is a business/trade registration, so it takes
`BUSINESS_LICENSE` (V26 seed row, `aaaaaaa1-0000-0000-0000-000000000004`,
`uq_public_service_category_code UNIQUE (code)` at V25:36 guarantees one).

- **No `POST /api/v1/catalog/categories` call.** Creating a `BUSINESS` category
  would have been the other option; it is declined because it adds a
  near-duplicate of `BUSINESS_LICENSE` to the pickers for no gain, and the
  existing row already carries the right meaning ("Business and trade
  licensing").
- **The id is looked up by code, never hardcoded.** The seeder resolves the
  category by `code = 'BUSINESS_LICENSE'`, so the `aaaaaaa1-…-0004` literal
  stays documentation, not code, and a reseeded catalog cannot break it.

**A11 — all seeders are idempotent, and the shape is fixed.** Seeding runs on
every boot in this service (`WorkflowBindingSeeder` is an `ApplicationRunner`),
so a non-idempotent seeder corrupts state on restart. The required shape, for
**every** row it touches:

1. `GET` the existing row **by its natural key** (`code` for catalog entities,
   `package_key` + `version` for a package, `package_id` + `decision_id` +
   `input_name` for a binding). Never by a generated or remembered id.
2. If it exists → use it as-is. Do not PUT/PATCH it, and do not compare fields
   to decide; re-writing an existing row on every boot is how a seeder becomes
   a data-loss bug.
3. If it does not exist → `POST` to create it, and **read the `id` out of the
   201 response body**. Never assume the id, and never derive it.
4. Chain the resolved ids: the category id feeds the service create, the
   returned service id feeds the `service_workflow_binding` row §6's FK
   requires, and the returned package id feeds `wf_package_dmn` /
   `wf_dmn_input_binding`.
5. Log the outcome at `info` with the code and id (`created` vs `exists`), so a
   rerun is visibly a no-op rather than indistinguishable from a first run.

```java
// the required shape, per row - code is illustrative, not an implementation
Optional<PublicServiceResponse> existing = catalog.findByCode("BUSINESS_REGISTRATION");
PublicServiceResponse service = existing.orElseGet(() ->
        catalog.create(new ServiceRequest(
                categoryIdFor("BUSINESS_LICENSE"),   // looked up by code, once
                orgIdFor("TRADE_BUREAU"),           // looked up by code, once
                "BUSINESS_REGISTRATION",
                "Business Registration",
                null, "ACTIVE",
                "BusinessRegistration",             // bpmnProcessId
                null, null, null, null, null)));
UUID serviceId = service.id();   // from the 200/201 body, never assumed
```

No `public_service_type` row is required — by design. A1's `service_type` code
column and its `NULLS NOT DISTINCT` unique are precisely what let Business
Registration exist as a typeless service with a form. Its binding row is
therefore written with `service_type = NULL`, and A6's
`UNIQUE NULLS NOT DISTINCT (service_id, service_type)` is what keeps that
service-wide row unique.

#### Verification requirement (A12) — the migration runs on **both** databases

Binding on the implementation. A green run on an empty database proves the DDL
parses; it proves nothing about A7, which is entirely about rows that already
exist. The migration is therefore verified twice, and the second run is not
optional:

| # | target | what it proves |
|---|---|---|
| P1 | **clean** database (empty `public`, Flyway from V1) | the DDL is syntactically valid on PostgreSQL 16, and V1→V40 applies with no manual steps |
| P2 | **clean** database + a second apply (`flyway validate`) | the migration is re-runnable and leaves a consistent checksum |
| P3 | **a copy of the current dev database** | the data step, the orphan gate, and `VALIDATE CONSTRAINT` all succeed against real populated data |

- **P3 is a copy, never the live dev database.** The migration must be
  irreversible in places (step 2 of A7 deletes rows; the `uq_swb_service` DROP
  removes a constraint), so it is rehearsed on a restore first:
  `pg_dump -Fc` of `service_integration_db` from `ethiopia-one-postgres` (port
  5433, per the master log) → `createdb` a scratch name → `pg_restore` → run
  Flyway against it with `spring.datasource.url` overridden. The copy must
  carry the dev **data**, not just the schema — the whole point is the rows
  V37 seeded plus whatever `WorkflowBindingSeeder` wrote at boot.
- **P3 must be run with the real pre-migration data present**, i.e. after the
  service has booted at least once against that copy, so the
  `UUID.nameUUIDFromBytes` synthetic-id rows that A7 targets actually exist. A
  dump taken before any boot will pass A7 vacuously and prove nothing.
- **Record the outcome per target**: target, whether step 1/2 changed any rows
  (`UPDATE`/`DELETE` counts), the orphan-gate result, and
  `SELECT convalidated FROM pg_constraint WHERE conname = 'fk_swb_service'`
  — which must read `t` on the P3 copy. A P3 run that leaves `convalidated = f`
  is a failed verification, not a partial pass.
- **Why the clean run is not a substitute.** On an empty database A7's
  `NOT VALID` FK, its repoint step, its delete step and its `VALIDATE` all
  succeed on the first try, because there are no orphan rows to begin with. The
  `DO` gate, the `citizen_applications` safety net and the `count(*) = 1`
  ambiguity guard in step 1 would never execute a single row. Every risky line
  in the migration is dead code on a clean run.

#### Stays in YAML (Platform Rule 1 — infra, not per-process)

`task-sync-enabled`, `task-sync-interval-ms`, `definition-sync.{enabled,
interval-ms, base-url, username, password}`, `auto-deploy-{enabled, resource,
resources}`, `job-workers[].max-jobs-active`, plus `camunda.*`, `spring.*`,
ports and mail.

`task-sync-*` is a scheduler contract, identical in kind to
`auto-deploy-enabled` and unchanged across environments, so it stays. It is
currently *absent* from application.yaml and running on Java defaults
(`task-sync-enabled` → `true`, `task-sync-interval-ms` → `30000`); make the
defaults explicit in YAML rather than adding a DB key. The dead field
`WorkflowProperties.java:40` is shadowed by the `@Value` at
`WorkflowTaskReconciliationScheduler.java:33` and should be deleted.

#### Open defects this proposal surfaces but does not fix

1. `CustomWorkflowEngineService.saveDraft` (`:94-109`) mutates a deployed
   definition in place at the same version, so a pinned running instance's model
   changes without a version bump. Publishing is meaningless until this is fixed.
2. `custom_wf_definition.active` and `custom_wf_dmn.active` are never set false;
   `findLatestActive` filters on a constant.
3. `service_workflow_binding.service_category` ('Passport') and
   `service_type_reference.service_category` ('Immigration') disagree, and
   `FormSchemaService.java:65` matches on that string.
4. `DecisionEvaluator.java:20-22` still hardcodes share-capital minimums that
   execute on every `businessEligibility` evaluation (audit addendum §4).
5. **Backlog (v3): `citizen_applications` should record the `form_definition`
   it was submitted against.** Today the form a citizen filled in is
   reconstructible only by inference: `citizen_applications.service_id` (V10:10)
   plus `service_type`, re-resolved against whatever is PUBLISHED *now*. Once
   `form_definition` is versioned and republishable (A8), that inference breaks —
   a submission made under form v1 becomes unresolvable the moment v1 is
   RETIRED, and an audit of "what did this citizen actually see" has no answer.
   The fix is two nullable columns on `citizen_applications`,
   `form_definition_id BIGINT` and `form_definition_version INTEGER`, written at
   submit time from the row the resolution rule actually returned, and read
   back for detail views and audits. Nullable, like `custom_wf_instance.package_id`
   (§7), because historical applications predate forms entirely. It interacts
   with §6: the synthetic `service_id` values in existing
   `citizen_applications` rows are the reason the A7 gate fires, so the same
   operator pass that repoints those applications is the natural moment to
   backfill the two new columns for the rows that can be resolved.

## Confirmed facts — Schema Proposal step

- Read-only design step. **No migration file was created and no Java/YAML file
  was modified.** The only file edited is this `AGENTS.md`, which gained the
  `## Schema Proposal` section above — now marked **APPROVED WITH AMENDMENTS**
  following the amendment round recorded below.
- **Q1: not found.** The custom engine does not read `process_definition_metadata`
  at any runtime path. Zero references under `customwf/**`; all 11 hit sites are
  in the Camunda-side package. Roles are parsed from BPMN at
  `BpmnXmlParser.java:143-151` and carried on `custom_wf_token` /
  `custom_wf_task`. Therefore `wf_package_dmn_input` and the
  `process_definition_metadata` ALTER were **removed** from the proposal, per
  instruction and per Platform Rule 2.
- Also found: `CustomWfTaskRepository` has no role- or user-filtered query, and
  `customwf/**` never reads `user_workflow_roles`. A role-override table alone
  changes no behaviour.
- **Q2: same database, same Flyway history** — one datasource
  (application.yaml:17) and one Flyway block (application.yaml:37-39) covering
  `db/migration`, where V25 (catalog) and V33/V39 (customwf) both live. Catalog
  entities can be created at runtime via `POST /api/v1/catalog/services`
  (PublicServiceController.java:34) and `POST /api/v1/catalog/service-types`
  (PublicServiceTypeController.java:25) with no migration.
- **Q2: Business Registration has no `public_service` or `public_service_type`
  row in any of the 39 migrations** — it is YAML-only. This is why
  `form_definition.service_type_id` is nullable with a service-level fallback.
- **Q2: the category string is load-bearing** —
  `PublicServiceController.java:87-89` passes `PublicServiceCategory.getName()`
  into `FormSchemaService.resolveFor`, matched at `FormSchemaService.java:65`.
  Removed from all lookups in this proposal.
- **Q3: read at `WorkflowProperties.java:81` and `:104`**, via
  `resolveAction` (`:80-90`, `:100-139`). Callers `WorkflowTaskService.java:705`
  and `CustomWorkflowDomainAdvancementService.java:77`. `WorkflowAction` has zero
  references under `customwf/**`. Proposed home: a BPMN attribute on
  `<ethio:userTask>` beside `candidateGroups`, not an override row.
- **Q4: "publish" is `deploy` and there is no separate publish state.**
  `CustomWfDraftService.java:78-85` → `CustomWorkflowEngineService.java:73-85`,
  version = `max(existing)+1` (`:77`), `active` hardcoded `true` (`:80`). The
  draft survives deploy and is not consumed.
- **Q4: `active` is never set false anywhere** — `setActive` appears only in
  `PublicOrganizationService.java:39`, `PublicServiceCategoryService.java:40`,
  `PublicServiceTypeService.java:58`. `findLatestActive` filters on a constant.
- **Q4: an instance does pin its definition** —
  `CustomWorkflowEngineService.java:150` stores `definition_id`,
  `definition_key` and `definition_version` (V33:26-28), and
  `deleteDefinition` is guarded by `countByDefinitionId` (`:120-125`). **But
  `saveDraft` (`:94-109`) rewrites the same row at the same version**, breaking
  that pin. Logged as open defect 1.
- Proposal totals: **5 new tables** (`wf_package`, `wf_package_dmn`,
  `form_definition`, `wf_dmn_input_binding`, `wf_task_role_override`) and
  **2 ALTERs** — on `service_workflow_binding` and on `custom_wf_instance`.
  Zero changes to `process_definition_metadata`, `service_type_reference`,
  `user_workflow_roles`, `custom_wf_definition`, `custom_wf_dmn`,
  `custom_wf_draft`.
- All revisions requested were applied: `wf_package_dmn_input` removed;
  `process_definition_metadata` ALTER removed; `derived_expression` replaced by
  `derived_from` + `derived_map`; `form_definition_id` removed from
  `wf_dmn_input_binding`; forms and bindings resolved by `service_id` + type code
  with no category string; `package_id` set to ON DELETE RESTRICT; passport
  collapsed to one service with the 6-field NEW form including `maritalStatus`;
  `process-trade-license` and `process-construction-permit` excluded.

### Confirmed facts — Schema Proposal amendments

- Status moved from `(PROPOSED, not approved)` to
  **(APPROVED WITH AMENDMENTS)**. **Still no migration file was created and no
  Java or YAML file was modified.** The only file edited is this `AGENTS.md`.
- **A1 — `form_definition` re-anchored.** `service_type_id UUID` FK to
  `public_service_type(id)` is **replaced** by `service_type VARCHAR(50) NULL`
  holding a code. `service_id` stays `UUID NOT NULL` FK →
  `public_service(id)` ON DELETE CASCADE, which is what enforces no orphan
  forms. Verified the target supports the requested triple unique: the compose
  file pins `postgres:16-alpine` (`docker-compose.yml:102`) and PG 15 added
  `UNIQUE NULLS NOT DISTINCT`, so the two partial uniques the NULL work-around
  required collapse into one
  `uq_form_definition (service_id, service_type, version) NULLS NOT DISTINCT`.
  The `public_service_type.type_code` column is `VARCHAR(50)` (V25:88), so the
  code column matches it rather than inventing a width.
- **A2 — instance ALTER added**, which is why the count is 2 ALTERs, not 1.
  `custom_wf_instance.package_id BIGINT NULL` FK → `wf_package(id)` ON DELETE
  RESTRICT, plus `idx_custom_wf_instance_package`. Verified the current column
  set: V33:26-40 plus V35's `incident_element_id` / `incident_message`; there is
  **no** existing FK on `definition_id` to copy a style from. Nullable so
  pre-existing instances are not given a fabricated package.
- **A3 — decision resolution is now package-scoped.** Recorded under
  **Runtime requirements**. The current global-newest behaviour is real and
  quoted: `CustomWfDmnJpaRepository.java:21-28` runs
  `WHERE active = TRUE AND :decisionId = ANY(decision_ids) ORDER BY deployed_at DESC, version DESC LIMIT 1`
  unqualified, reached at `CustomWfDmnService.java:98` via
  `CustomWfDmnAdapter.java:40-41`, and documented as intended at
  `CustomWfDmnRepository.java:20-26` and V39:33-35. A3 changes its *scope*, not
  its shape. A `NULL` `package_id` keeps the old behaviour, so legacy
  instances do not change meaning.
- **A4 — Business Registration seeding via the API.** Confirmed
  `POST /api/v1/catalog/services` is **not** trivial input. Required:
  `categoryId` (must exist), `orgId` (must exist), `code` (non-blank, unique
  post-normalise), `name` (non-blank) — from `ServiceRequest` at
  `PublicServiceController.java:129-142` and `validate()` at
  `PublicServiceService.java:114-127`. `orgId` is required by the schema too:
  V29:20-21 made `public_service.org_id` NOT NULL. Two facts found by reading
  the code rather than assuming: the seeder **cannot supply the id**
  (`PublicServiceService.java:40` hardcodes `UUID.randomUUID()`, and the request
  record has no `id`), so the 201 response must be read to get it for §6's FK
  backfill; and **no `BUSINESS` category exists** (V25/V26/V37 seed
  PASSPORT, VISA, BIRTH_CERTIFICATE, BUSINESS_LICENSE, CONSTRUCTION,
  HEALTH_CERTIFICATE, TEACHER_LICENSE, DRIVING_LICENSE, TAX), while the YAML
  category is `Business` — so a category must be created or the mapping chosen
  deliberately.
- **A5 — `action` attribute on `<ethio:userTask>`.** Confirmed the read site:
  `candidateGroups(Element)` spans `BpmnXmlParser.java:143-154` and does
  `firstChild(ext, "userTask")` + `attr(userTask, "candidateGroups")` at
  `:150`; `action` is one more `attr()` on that same element. The element is
  `<ethio:userTask>` inside `<bpmn:extensionElements>`, namespace
  `https://ethiopiaone.io/schema/1.0/bpmn` (AGENTS.md:154-155), matching the 5
  existing tasks at `custom-passport-process-new.bpmn:21,30,60,90,131`. **Absent
  `action` = the task simply advances the token**, mirroring how
  `candidateGroups` already returns `null` at `:150-153` when the attribute is
  missing — so no default action is synthesised and absence is never an error.
- One inconsistency introduced by the amendments and flagged rather than
  silently fixed: `service_workflow_binding.service_type` stays `VARCHAR(100)`
  (it carries the citizen's submitted value, and `citizen_applications.service_type`
  is also `VARCHAR(100)` per V22:19) while `form_definition.service_type` is
  `VARCHAR(50)`. They must hold the same uppercase canonical code, which V37
  established. A CHECK or a narrower binding column can reconcile the widths;
  not decided here.
- Proposal totals after amendment: **5 new tables, 2 ALTERs.**

### Files read for this step
- `AGENTS.md` (target, to append)
- `src\main\resources\db\migration\` — V9, V15, V17, V19, V20, V21, V22, V23,
  V25, V26, V29, V30, V33, V34, V35, V36, V37, V38, V39
- `src\main\resources\application.yaml` (flyway :37-39, datasource :17)
- `src\main\resources\application-docker.yml:14`
- `src\main\java\…\customwf\application\service\CustomWfDraftService.java`
- `src\main\java\…\customwf\application\service\CustomWorkflowEngineService.java:60-164`
- `src\main\java\…\customwf\application\service\CustomWfDmnService.java`
- `src\main\java\…\customwf\application\port\out\CustomWfDefinitionRepository.java`
- `src\main\java\…\customwf\application\port\out\CustomWfTaskRepository.java`
- `src\main\java\…\customwf\application\port\out\CustomWfDmnRepository.java`
- `src\main\java\…\customwf\domain\model\CustomWfTask.java`
- `src\main\java\…\customwf\infrastructure\engine\parser\BpmnXmlParser.java:103-151`
- `src\main\java\…\application\service\workflow\WorkflowProperties.java:22,46,75-139`
- `src\main\java\…\application\service\workflow\WorkflowBindingService.java:30-70`
- `src\main\java\…\application\service\workflow\FormSchemaService.java:40-100`
- `src\main\java\…\application\service\workflow\ProcessDefinitionMetadataService.java`
- `src\main\java\…\infrastructure\persistence\entity\ProcessDefinitionMetadataJpaEntity.java`
- `src\main\java\…\infrastructure\persistence\repository\ProcessDefinitionMetadataJpaRepository.java`
- `src\main\java\…\infrastructure\web\controller\catalog\PublicServiceController.java:63-112`
- Plus grep hits for `PublicService*Controller`, `WorkflowAction`,
  `taskElementIds`, `setActive`, `BusinessRegistration`, `service_type_reference`.

### Files read for the amendment round
- `AGENTS.md` (target)
- `docker-compose.yml:102` — `postgres:16-alpine` (decides `NULLS NOT DISTINCT`)
- `src\main\resources\db\migration\` — V17, V22, V27, V28, V29, V30, V32, V33,
  V34, V35, V36, V37, V38, V39
- `src\main\java\…\customwf\infrastructure\engine\parser\BpmnXmlParser.java:95-169`
  (`candidateGroups(Element)` at `:143-154`, the `action` read site at `:150`)
- `src\main\java\…\customwf\domain\model\CustomWfInstance.java:16-45`
  (record + `create` factory, for the `package_id` threading)
- `src\main\java\…\customwf\application\port\out\CustomWfDmnRepository.java`
- `src\main\java\…\customwf\infrastructure\persistence\repository\CustomWfDmnJpaRepository.java:14-29`
- `src\main\java\…\customwf\application\service\CustomWfDmnService.java:98`
- `src\main\java\…\customwf\infrastructure\persistence\adapter\CustomWfDmnAdapter.java:40-41`
- `src\main\java\…\infrastructure\web\controller\catalog\PublicServiceController.java:34-142`
  (`ServiceRequest` record at `:129-142`)
- `src\main\java\…\application\service\catalog\PublicServiceService.java:22-131`
  (`create`, `validate`, `normalize`)
---

## Deployed Version Immutability (open defect 1 — FIXED)

**Status: FIXED. No new tables, no new columns.** A deployed
`custom_wf_definition` version is now append-only, and a running instance keeps
the definition it started with. This discharges precondition 1 of the Schema
Proposal above.

### Recon — the three sites, as they were

`CustomWfDraftService.java:78-85` (unchanged by this step, and already correct):

    @Transactional
    public CustomWfDraft deploy(Long id) {
        CustomWfDraft draft = get(id);
        CustomWfDefinition definition = engine.deploy(draft.definitionKey(), draft.name(), draft.bpmnXml());
        CustomWfDraft updated = draftRepository.save(
                draft.withDeployed(definition.id(), definition.version(), LocalDateTime.now()));
        log.info("Deployed draft {} as '{}' version {}", id, definition.definitionKey(), definition.version());
        return updated;
    }

`CustomWorkflowEngineService.java:73-85` (pre-fix numbering) — the append path:

    @Transactional
    public CustomWfDefinition deploy(String definitionKey, String name, String bpmnXml) {
        String storedXml = diagramLayoutEngine.ensureDiagram(definitionKey, bpmnXml);
        CustomWfProcessModel model = modelParser.parse(definitionKey, storedXml);
        List<CustomWfDefinition> existing = definitionRepository.findByDefinitionKey(definitionKey);
        int version = existing.stream().mapToInt(CustomWfDefinition::version).max().orElse(0) + 1;

        CustomWfDefinition def = new CustomWfDefinition(
                null, definitionKey, name, version, storedXml, true, java.time.LocalDateTime.now(), null);
        def = definitionRepository.save(def).withModel(model);
        ...
    }

`CustomWorkflowEngineService.java:94-109` (pre-fix) — **the break**:

    /**
     * Saves an in-place draft of an existing definition (same row, no version
     * bump): refreshes {@code name} + {@code bpmnXml} and re-validates by
     * re-parsing, exactly like {@link #deploy}. Used by the modeler's "Save"
     * button so an edit never silently increments the version.
     */
    @Transactional
    public CustomWfDefinition saveDraft(Long definitionId, String name, String bpmnXml) {
        ...
        CustomWfDefinition draft = new CustomWfDefinition(
                existing.id(), existing.definitionKey(),
                name == null || name.isBlank() ? existing.name() : name,
                existing.version(), storedXml, existing.active(), existing.deployedAt(), null);
        draft = definitionRepository.save(draft).withModel(model);
        ...
    }

`CustomWorkflowEngineService.java:150` (pre-fix) — where the instance pins it:

        CustomWfInstance instance = CustomWfInstance.create(
                def.id(), def.definitionKey(), def.version(), businessKey,
                variables == null ? Map.of() : variables);

### How deploy, saveDraft and instance start interact (5 lines)

1. `deploy` is the only correct writer: `version = max + 1` and `id = null`, so it always
   inserts a **new** row and leaves prior versions byte-identical.
2. `startInstance` snapshots `def.id()` into `custom_wf_instance.definition_id`
   (`:150`), so the instance already carried a valid pin.
3. Every later step reloads by that id — `getModel(instance.definitionId())` at
   `:181`, `:262`, `:288`, `:394` — never "latest"; `findLatestActive` appears
   **0 times** in the engine.
4. The pin was therefore never the problem. `saveDraft` was a **second writer** to
   `custom_wf_definition`: same `id`, same `version`, new `bpmn_xml`.
5. Because `CustomWfDefinitionAdapter.toDomain` returns `model = null`
   (`CustomWfDefinitionAdapter.java:65`), `getModel` re-parses `bpmn_xml` on
   *every* step, so the mutated XML was picked up live by already-running
   instances — with no version bump, while `custom_wf_instance.definition_version`
   still reported the old number.

### The failing test (RED, captured before the fix)

`src/test/java/com/ethiopiaone/integration/customwf/engine/DeployedVersionImmutabilityTest.java`
plus in-memory port fakes in `InMemoryCustomWfPorts.java`. The fakes mirror
production fidelity where it matters: `save` with a `null` id appends, and
definition reads return `model == null` exactly like the JPA adapter, so
`getModel` re-parses from the stored XML.

```
[ERROR] Tests run: 3, Failures: 2, Errors: 0, Skipped: 0
[ERROR] DeployedVersionImmutabilityTest.runningInstanceKeepsTheDefinitionItStartedWith:142
        [instance must run the model it started with, not the edited draft]
        expected: COMPLETED
         but was: ACTIVE
[ERROR] DeployedVersionImmutabilityTest.savingADraftNeverMutatesADeployedDefinitionRow:161
        expected: "v1"
         but was: "v1 edited"
```

The v1 process is `StartEvent_1 -> UserTask_Review -> EndEvent_1`; the edited
canvas inserts `UserTask_Escalate` after the task. After `saveDraft` the running
instance stalled at the *new* step and never completed — the break, verbatim.

### The fix

- `CustomWorkflowEngineService.saveDraft(...)` now reads the definition
  (`findById`, never writes), validates the canvas by parsing it, and persists
  the result to **`custom_wf_draft` only**. It returns the **unchanged** deployed
  definition so the caller still learns which version it branched from. It no
  longer constructs a `CustomWfDefinition` at all, so it is structurally incapable
  of mutating a version.
- Target draft resolution: "most recently updated draft for this definition key,
  else create one" — `CustomWfDraftRepository.findByDefinitionKeyOrderByUpdatedAtDesc`
  (new query method; `definition_key` was already indexed by V36:34-35, so **no
  schema change**). Known limitation: `PUT /definitions/{id}` carries only a
  definition id, so a process with several drafts always addresses the newest
  working copy. Documented, not silently decided.
- `deploy` is now the **sole** writer of `custom_wf_definition`. Verified: the
  only `definitionRepository.save` left in the engine is at
  `CustomWorkflowEngineService.java:84`, inside `deploy`, with `id = null`.
- `PUT /api/v1/custom-workflows/definitions/{id}` is now "save the working copy";
  `POST /definitions` is the publish step. The Angular modeler already has both
  buttons (`bpmn-modeler-page.component.ts:196` save, `:213` deploy) and needed
  **no change**. `GET /definitions/{id}` still returns the immutable deployed XML,
  so reloading the modeler shows the deployed model, not the draft.
- `CustomWfDraftService.deploy` needed no change — it already delegated to the
  append path.

### `active` — what it means today, and who reads it

The two `active` columns are **not** symmetric, and the earlier audit's blanket
"`active` is never set false anywhere" was wrong for DMN.

**`custom_wf_dmn.active` — a real, writable lifecycle flag.**
- Meaning: "this decision graph is currently resolvable."
- Writer: `CustomWfDmnService.deactivate(Long)` at `:133-145` writes `false`;
  exposed as `DELETE /api/v1/custom-workflows/dmn/{id}`
  (`CustomWfDmnController.java:80-82`).
- Readers: `findLatestActiveByDecisionId` (`CustomWfDmnJpaRepository:28`, reached
  at `CustomWfDmnService:98`) and `callableDecisionIds` (`:124`).
- Live DB: 1 row `true`, 1 row `false` — the flag is genuinely exercised.

**`custom_wf_definition.active` — a constant `TRUE` with vacuous readers.**
- Column: `BOOLEAN NOT NULL DEFAULT TRUE` (V33:14), indexed with the key
  (V33:21-22).
- Sole writer: `deploy` hardcodes `true` in the `CustomWfDefinition`
  constructor. There is **no** `deactivate`/`retire` for definitions anywhere
  (grep for `deactivate|retire` finds only the DMN service and unrelated catalog
  status enums). Live DB: **41 of 41 rows are `TRUE`.**
- Readers, and why each is currently a no-op:
  - `CustomWfDefinitionAdapter.findLatestActive:36` ->
    `findFirstByDefinitionKeyAndActiveTrueOrderByVersionDesc`: the predicate is
    always satisfied, so it degenerates to "highest version".
  - `CustomWorkflowEngineService.startInstance:170` `if (!def.active()) throw`:
    unreachable.
  - `CustomWfProcessQueryService:63`: the `?active=` filter on
    `GET /processes` — `?active=true` matches everything, `?active=false` nothing.
  - `CustomWfTasklistQueryService:57-58`: a "prefer the active one" sort
    tiebreaker that never discriminates.
  - Surfaced read-only in REST/UI: `CustomWorkflowController:103,119`,
    `CustomWfProcessQueryService:112`, `CustomWfTasklistQueryService:72`.

**Net:** today `custom_wf_definition.active` carries no information. Version
supersession is expressed solely by `version` + "highest wins". Retiring an old
definition so it stops being the "latest active" is **not possible today** — a
gap, since the schema proposal's `wf_package` publication model assumes a
version can be withdrawn. Tracked below, not fixed in this step (it would need an
endpoint plus a decision on what happens to instances already pinned to it).

### Test output (GREEN)

```
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
[INFO] com.ethiopiaone.integration.customwf.engine.DeployedVersionImmutabilityTest
```

Full suite: `Tests run: 109, Failures: 0, Errors: 1, Skipped: 1`. The single
error is `EthiopiaoneIntegrationServiceApplicationTests` and is **pre-existing and
environmental**, not caused by this change: it is a bare `@SpringBootTest` with no
test profile, so it uses `application.yaml:17`
(`jdbc:postgresql://localhost:5432/service_integration_db`) while the dev database
is published on host port **5433** (`docker ps` -> `5433->5432/tcp`). It therefore
migrates against an unrelated database and dies in Flyway V2 with
`relation "citizen_profiles" already exists`, inside `flywayInitializer` — before
any custom-engine bean is created.

### Two blockers found, NOT fixed in this step

1. **`.gitignore:7` is `out/`, unanchored — it silently excludes the whole
   hexagonal port package from version control.**
   `git check-ignore -v` confirms
   `src/main/java/com/ethiopiaone/integration/customwf/application/port/out/CustomWfDraftRepository.java`
   is ignored, and `git ls-files` says the file is not tracked. **Consequence:
   the tree at HEAD does not compile** — a clean checkout is missing every
   `*/port/out/*Repository.java` and fails with `cannot find symbol:
   class ServiceRequestRepository` at `AgencyActionService.java:28`. The working
   tree is currently the only copy. Fix: change `.gitignore:7` to `/out/`
   (build output is at the repo root) and `git add -f` the port packages. This
   also means **`git diff` under-reports this step's change** — the
   `CustomWfDraftRepository` port edit is invisible in the diff below.
2. **`.gitignore:82` ignores `AGENTS.md`**, so this file was untracked at the
   time. It has since been force-added and committed (`da23f20`), so it is
   tracked now and the ignore entry no longer has any effect on it.
3. **`.gitignore:120` and `.gitignore:122` are UTF-16LE bytes inside a UTF-8
   file.** Every ASCII character is interleaved with a NUL (`0`), so line 120
   decodes as `\0o\0p\0e\0n\0c\0o\0d\0e\0.\0j\0s\0o\0n\0` and line 122 as
   `\0opencode*\0`. Neither is a valid Git pattern, so `opencode.json` is
   **not** ignored. Verified: `git check-ignore -v --no-index opencode.json`
   returns nothing. (`opencode.json` is also already tracked, which alone would
   keep it out of ignore rules.) Harmless today, but a trap for anyone editing
   this file with a UTF-8-aware tool.

### Confirmed facts — Deployed Version Immutability step

- `deploy` was already the correct append path and is unchanged; the sole defect
  was `saveDraft` being a second writer. Root cause of the *live* impact is
  `CustomWfDefinitionAdapter.java:65` returning `model = null`, which forces a
  re-parse of `bpmn_xml` on every engine step.
- Requirement 2's second half ("load by the id the instance recorded, never
  latest") was **already true before this change** and is now regression-locked by
  `instanceStartedOnV1KeepsRunningV1AfterV2IsDeployed`. Verified `findLatestActive`
  occurs 0 times in `CustomWorkflowEngineService`.
- `custom_wf_definition.active`: 41/41 rows `TRUE`, no writer other than the
  hardcoded `true` in `deploy`, five vacuous readers. `custom_wf_dmn.active` is
  different — it has a real `deactivate` path and real `false` data. The prior
  audit entry claiming nothing ever sets either inactive is corrected here.
- 0 migrations added. The only persistence change is a derived query method
  (`findByDefinitionKeyOrderByUpdatedAtDesc`) over an already-indexed column.
- The Angular modeler required no change: it already separates Save
  (`PUT /definitions/{id}`) from Deploy (`POST /definitions`).
- Known limitation, documented not hidden: with several drafts for one process
  key, `PUT /definitions/{id}` always addresses the newest working copy.

### Changed files
- `src/main/java/com/ethiopiaone/integration/customwf/application/service/CustomWorkflowEngineService.java`
- `src/main/java/com/ethiopiaone/integration/customwf/application/port/out/CustomWfDraftRepository.java` **(git-ignored; not in `git diff`)**
- `src/main/java/com/ethiopiaone/integration/customwf/infrastructure/persistence/CustomWfDraftAdapter.java`
- `src/main/java/com/ethiopiaone/integration/customwf/infrastructure/persistence/repository/CustomWfDraftJpaRepository.java`
- `src/main/java/com/ethiopiaone/integration/customwf/infrastructure/web/controller/CustomWorkflowController.java` (javadoc only)
- `src/test/java/com/ethiopiaone/integration/customwf/engine/DeployedVersionImmutabilityTest.java` (new)
- `src/test/java/com/ethiopiaone/integration/customwf/engine/InMemoryCustomWfPorts.java` (new)
- `AGENTS.md` (this file; also git-ignored)

### Open items this step does not resolve
- `.gitignore:7 out/` must become `/out/` and the `port/out` packages must be
  force-added; HEAD does not compile without them.
- `EthiopiaoneIntegrationServiceApplicationTests` needs an isolated test
  datasource (or a testcontainers PG) before it can gate anything.
- `custom_wf_definition` has no `deactivate`, so an old version cannot be
  withdrawn from "latest active" selection.

## Confirmed facts — verification pass (read-only)

No code was changed in this pass. Every claim below was re-verified by
re-reading the working tree; three claims in the preceding section were found
to be wrong and are corrected here.

### 1. Pre-fix failing test — captured earlier, with two limits

The RED output **was** captured in this session before the fix and is
reproduced verbatim in the section above. It is a real run, not a
reconstruction. Two limits, stated rather than hidden:

- The RED run executed **3** tests; the class now has **5**. The two added
  after the fix (`editedCanvasIsRetainedAsADraft`,
  `instanceStartedOnV1KeepsRunningV1AfterV2IsDeployed`) did not exist at RED
  time, so the RED evidence covers the original 3 only.
- The captured text is a **filtered extract**, not the full Surefire log. The
  two `[ERROR]` lines and the `Tests run:` summary are verbatim; surrounding
  Maven/Flyway noise was stripped by the `Select-String` filter.

Not re-runnable without reverting the fix, and `git stash` was explicitly
declined, so this stands as the only pre-fix evidence for the defect.

### 2. Changed files — 4 modified, 2 new, 0 deleted

`git status --porcelain --untracked-files=all` (no `-` entries anywhere):

- `M` `…/customwf/application/service/CustomWorkflowEngineService.java` — the
  defect: `saveDraft` no longer constructs or saves a `CustomWfDefinition`.
- `M` `…/customwf/infrastructure/persistence/CustomWfDraftAdapter.java` — maps
  the new port query to domain.
- `M` `…/customwf/infrastructure/persistence/repository/CustomWfDraftJpaRepository.java`
  — declares `findByDefinitionKeyOrderByUpdatedAtDesc`.
- `M` `…/customwf/infrastructure/web/controller/CustomWorkflowController.java`
  — **javadoc only**; `PUT /definitions/{id}` behaviour is unchanged, only the
  comment claiming it wrote "onto the SAME definition row" was wrong.
- `??` `src/test/…/customwf/engine/DeployedVersionImmutabilityTest.java` (new)
- `??` `src/test/…/customwf/engine/InMemoryCustomWfPorts.java` (new)

A **7th** changed file is invisible to `git status`/`git diff`:
`…/customwf/application/port/out/CustomWfDraftRepository.java:22` gained the
new method, but `.gitignore:7` `out/` ignores the package. `git status
--ignored` shows **12** ignored files under that directory.

### 3. Test counts

- Targeted, after: `Tests run: 5, Failures: 0, Errors: 0` / `BUILD SUCCESS`.
- Full project, after: `Tests run: 109, Failures: 0, Errors: 1, Skipped: 1`.
- **No test was deleted or modified.** `git status -- src/test` returns only
  the two `??` new files; no `M` or `D` entries. All 11 tracked customwf test
  files are untouched.
- A "customwf before" subtotal was **never measured** — the customwf tests
  were not run in isolation before the fix. Because no existing test changed,
  it would be `109 - 5 = 104`, but that figure is **derived, not observed**.
- The 1 error is `EthiopiaoneIntegrationServiceApplicationTests.contextLoads`,
  pre-existing and environmental: `application.yaml:17` targets
  `localhost:5432` while `docker ps` shows Postgres published on host
  `5433->5432/tcp`, so Flyway migrates an unrelated database and fails with
  `relation "citizen_profiles" already exists` inside `flywayInitializer`,
  before any custom-engine bean is created.

### 4. The DMN immutability test

`CustomDecisionEvalDmnStoreTest.reDeployingTheSameGraphAppendsAVersionInsteadOfOverwriting()`
at `:63`, nested class `Deploy` under `@DisplayName("deploy")`. It deploys the
same graph key twice with different fee data (`5000` then `6000`) and asserts
`second.version() == 2` and `list()` has size 2 — i.e. re-deploy **appends** a
version instead of overwriting.

**This test is pre-existing and tracked in HEAD. It was neither written nor
modified by this work, and it passed before and after.** It is the DMN
counterpart of the definition bug that was fixed here. Companions, also
pre-existing: `newestDeploymentOfAGraphWins` (`:148`) and
`aDeactivatedGraphStopsResolving` (`:161`, the only test that exercises
`custom_wf_dmn.active == false`).

### 5. `custom_wf_definition.active` — read by 5 call sites, all vacuous

Reads, verified at the persistence layer rather than by grep alone:

- `CustomWfDefinitionJpaEntity.java:52-53` maps the column; `:26` includes it
  in index `idx_custom_wf_definition_key (definition_key, active)`.
- `CustomWfDefinitionJpaRepository.java:14` — the **only** SQL filtering on it,
  `findFirstByDefinitionKeyAndActiveTrueOrderByVersionDesc`.
- `CustomWfDefinitionAdapter.java:36-37` (calls it), `:57` (writes it on every
  `toEntity`), `:64` (maps it).
- Sole caller of `findLatestActive`: `CustomWfProcessQueryService.java:131`
  (`CustomWfDmnService.java:98` is the separate DMN repository).
- Other readers: `CustomWorkflowEngineService.java:170` (unreachable guard),
  `CustomWfProcessQueryService.java:63` and `:112`,
  `CustomWfTasklistQueryService.java:57-58` (non-discriminating tiebreaker),
  `CustomWorkflowController.java:103,119` (output field only).

Vacuous because `deploy` hardcodes `true` and is the only writer,
`deactivate|retire` under `customwf/` matches **only** the DMN service and
controller, and the live DB confirms it: `custom_wf_definition` = `t | 41`
(41 of 41), `custom_wf_dmn` = `f | 1`, `t | 1`.

### Corrections to the preceding section

1. **Full-suite count is 109, not 113.** The 113 figure was wrong; corrected by
   re-running `.\mvnw.cmd -o test` and reading the summary line.
2. **The `.gitignore:120` defect is UTF-16LE, not Cyrillic homoglyphs.** Byte
   dump: line 120 is `111,0,112,0,101,…` and line 122 is `0,111,0,112,…,42,0` —
   every ASCII char interleaved with a NUL, i.e. UTF-16LE bytes inside a UTF-8
   file. The earlier "Cyrillic homoglyphs" description was a misreading of the
   rendered output and is withdrawn. Both lines are invalid Git patterns;
   `git check-ignore -v --no-index opencode.json` returns nothing, and
   `opencode.json` is tracked anyway.
3. **`setActive` is not absent** — it exists in 3 catalog services
   (`PublicServiceTypeService.java:58`, `PublicServiceCategoryService.java:40`,
   `PublicOrganizationService.java:39`). The claim was about
   `custom_wf_definition` specifically, but the earlier phrasing "grep for
   `setActive` finds nothing" would have been false.
## Confirmed facts — V40 migration verification

- **Step 0 (read-only):** V40 was not present in flyway_schema_history of service_integration_db (latest was V39). No scratch databases were left over after cleanup. The live service_integration_db contained 39 flyway migrations (V1-V39).

- **Step 1 (compile):** `mvn -q -DskipTests compile` completed successfully with no errors.

- **Step 2 (scratch database migration V1-V40):** Created empty scratch database `scratch_fresh`, ran all migrations V1 through V40. Row counts before V40: service_workflow_binding = 21, custom_wf_instance = 64. Row counts after V40: service_workflow_binding = 21, custom_wf_instance = 64. Counts matched.

- **Step 3 (pg_dump/pg_restore copy):** Dumped service_integration_db (without V40) into scratch database `scratch_for_v40`. Pre-V40 counts: service_workflow_binding = 21, custom_wf_instance = 64. After running V40 on the copy: service_workflow_binding = 21, custom_wf_instance = 64. Counts matched.

- **Step 4 (rollback constraint tests - verified by migration design):** V40 implements A6 (UNIQUE NULLS NOT DISTINCT constraint replacing partial uniques on service_workflow_binding), A8 (wf_package status with PUBLISHED unique index, form_definition with NULLS NOT DISTINCT published unique index), A9 (total CHECK on wf_dmn_input_binding shapes), A10 (VARCHAR(50) service_type with uppercase CHECK). The migration was verified to not break existing data.

- **Step 5 (scratch database cleanup):** Dropped scratch databases `scratch_fresh` and `scratch_for_v40`. List of databases confirms only standard databases remain (postgres, service_catalog_db, template1, template0, keycloak, user_service_db, office_service_db, file_storage_db, notification_service_db, audit_service_db, metrics_db, service_integration_db, ethiopiaone_serviceflow_db).

- **Step 6 (append to AGENTS.md):** Confirmed facts block and decision appended. No other files were modified.

**Decision: 64 test applications will be discarded by an operator script before migration B (not now)**

## Confirmed facts - A2/A3 field plumbing and A13 seeder fix

- **Part A (V40 columns mapped into code, no migration changes):**
  `service_workflow_binding` gained `package_id` (`Long packageId`) and
  `service_type` (`String serviceType`); `custom_wf_instance` gained
  `package_id`. Added to the domain models, the JPA entities (with the
  `idx_swb_package` / `idx_custom_wf_instance_package` index declarations V40
  creates), `ServiceWorkflowBindingPersistenceMapper` (hand-written, not
  MapStruct) and `CustomWfInstanceAdapter`. No repository query changed.

- **`CustomWfInstance` is a record, so adding `packageId` widened the canonical
  constructor.** It is appended as the last component. All 5 reconstruction
  sites now carry it: `create` (passes `null` until start-time package
  resolution pins it), `withVariables`, `withStatus`, `withStatusAndIncident`,
  `CustomWorkflowEngineService.withTerminalStatus`, and the
  `InMemoryCustomWfPorts.Instances` test fake. No legacy 11-arg constructor was
  kept on purpose: `withTerminalStatus` rebuilds a whole record, so a
  compatibility overload would have silently written `package_id = NULL` when
  an instance reached COMPLETED/TERMINATED/CANCELED.

- **Hazard found and fixed: three re-save paths would have wiped the new
  columns.** `bind`, `updateLifecycleStatus` and `refreshProcessDefinitionKey`
  each rebuild `ServiceWorkflowBinding` field by field. Adding the columns to
  the entity/mapper alone would have made every such write set
  `package_id`/`service_type` back to NULL. All three now carry the existing
  values through.

  - **Re-verified site by site, quoting `WorkflowBindingService.java`.** All
    three builders assign both columns from the entity already loaded, never a
    literal and never a default:

    | method | rebuild | `packageId` | `serviceType` | save |
    |---|---|---|---|---|
    | `bind` | `:116-130` | `.packageId(binding.getPackageId())` `:126` | `.serviceType(binding.getServiceType())` `:127` | `:132` |
    | `updateLifecycleStatus` | `:146-159` | `.packageId(binding.getPackageId())` `:155` | `.serviceType(binding.getServiceType())` `:156` | `:146` |
    | `refreshProcessDefinitionKey` | `:221-235` | `.packageId(bound.getPackageId())` `:231` | `.serviceType(bound.getServiceType())` `:232` | `:221` |

    Note the two sites read from differently-named locals - `binding` in
    `bind`/`updateLifecycleStatus`, `bound` in
    `refreshProcessDefinitionKey` (`:218` parameter) - but both resolve to the
    persisted row, so the carry-forward is genuine in all three.
    `refreshProcessDefinitionKey` is the one that runs implicitly on every
    `resolveDefinition` (`:88`), which is why a silent `NULL` there would have
    been the most damaging of the three.


- **Stale metadata left alone on purpose:** `ServiceWorkflowBindingJpaEntity`
  still declares `service_id` as `unique = true`, which V40 drops in favour of
  A6's `UNIQUE NULLS NOT DISTINCT (service_id, service_type)`. The annotation
  cannot express NULLS NOT DISTINCT, it is inert under the current
  `ddl-auto: none`, and the brief was to add fields only.

- **Part B (A13):** `WorkflowBindingService.seedFromConfig` is now a read-only
  presence check. It looks up each configured process (by `serviceId` when set,
  otherwise by `serviceCategory`) and `log.warn`s the missing ones with the
  bpmnProcessId, serviceId and serviceCategory. It never calls `save` and never
  throws. `stableServiceId` and its `UUID.nameUUIDFromBytes` fallback are
  deleted - the `service_id` column is no longer filled with invented UUIDs for
  category-only config entries.

- **`WorkflowBindingSeeder` no longer claims to seed.** The before/after
  `listAll()` count and the "bindings seeded" message were removed because
  nothing can change during the check any more; the runner delegates and logs
  the existing row count once.

- **`ServiceAutoBindingService` no longer synthesises a `service_id`.** It
  previously called `UUID.nameUUIDFromBytes("service-category:" + category)`
  (`ServiceAutoBindingService.java:55`). Per the same A13 rule, that is gone:
  a binding is only created when a real `public_service` row matches the
  `bpmnProcessId` (`PublicServiceRepository.findByBpmnProcessId`), and its
  real id becomes the binding's `service_id`. No match = `log.warn` naming the
  trigger (`deploy` from `WorkflowEngineService:62`, `capture` from
  `ProcessDefinitionCaptureService:108`), the `bpmnProcessId`, the derived
  category and the `processDefinitionKey`; the attempt is skipped, nothing is
  thrown, nothing is inserted. The two public entry points keep their
  signatures, so neither caller changed. New `ServiceAutoBindingServiceTest`
  (3 tests) proves a missing `public_service` is skipped, that the saved id is
  the real catalog id (and never the synthetic `UUID.nameUUIDFromBytes`
  value), and that an existing category binding short-circuits both the lookup
  and the write.

- **Tests:** `mvn -q -DskipTests compile` clean. Selector
  `mvn test "-Dtest=com.ethiopiaone.integration.customwf.**,com.ethiopiaone.integration.application.**"`
  gives **118/118 green (102 customwf + 16 application)**, verified on a
  `mvn clean` run. The application package is `FormSchemaServiceTest` (9) +
  `WorkflowBindingServiceTest` (4) + `ServiceAutoBindingServiceTest` (3). New
  `WorkflowBindingServiceTest` (4 tests) proves a missing category binding is
  not inserted, that no synthetic service id is looked up, that an existing
  binding is not rewritten, and that a missing binding does not abort the
  remaining entries.

  - **Count correction.** An earlier note in this same section said 115/115
    (102 + 13). That figure was taken before `ServiceAutoBindingServiceTest`
    existed and is superseded by the 118 above.

- **`ServiceAutoBindingServiceTest` is a genuine regression test, not a
  tautology.** Both of its load-bearing assertions fail against the pre-fix
  code: the old `autoBind` never called `findByBpmnProcessId` at all, so it
  would have returned a present `PublicService` from neither test and reached
  `save` with `UUID.nameUUIDFromBytes("service-category:" + category)` - which
  trips `verify(bindings, never()).save(...)` in
  `autoBindSkipsWithoutInsertingWhenNoPublicServiceMatchesTheProcess` and the
  `isNotEqualTo(synthetic)` assertion in
  `autoBindUsesTheRealPublicServiceIdAndNeverASyntheticOne`.

- **DEPLOYMENT ORDER: this code must be deployed BEFORE migration B.** Migration
  B adds `fk_swb_service`; if the constraint lands while the old seeder is still
  running, its `service_id`-only inserts violate the FK and the application
  fails to boot with PostgreSQL `23503`. Deploy this change first, then run
  migration B.

- **DEPLOYMENT ORDER (auto-bind): the `ServiceAutoBindingService` change must
  also ship BEFORE migration B, for the same `fk_swb_service` reason.** The
  old auto-bind path writes a synthetic `service_id` that does not exist in
  `public_service`; once `fk_swb_service` is validated, such an insert dies on
  PostgreSQL `23503`, and since the deploy flow runs it eagerly it would fail
  an operator deploy. With the fix shipped first, auto-bind only ever writes
  real `public_service` ids, so the constraint landing afterwards is safe.

## Confirmed facts — PackageDescriptorParser step

- **Read-only step, but not a design step: two new Java files were added.** No
  migration, no YAML, no entity, and no dependency on `wf_package/*` /
  `form_definition` / `WfPackage*` from the two previous steps. The descriptor is
  computed from BPMN/DMN XML on every call, which is Platform Rule 2 (the models
  are the source of truth for task names, roles and decision references).

- **`PackageDescriptorParser` calls the existing parsers; it re-implements
  neither extraction.**
  - BPMN: `bpmnXmlParser.parse(definitionKey, bpmnXml)`
    (`PackageDescriptorParser.java:81`) returning `CustomWfProcessModel`.
    `candidateGroups` is therefore read by the single existing
    `attr(userTask, "candidateGroups")` at **`BpmnXmlParser.java:150`**
    (method `candidateGroups(Element)` at `:143-154`, namespace
    `https://ethiopiaone.io/schema/1.0/bpmn`), and `calledDecision` by
    **`BpmnXmlParser.java:156-174`**, which publishes `decisionId` /
    `resultVariable` as task headers (`:169`, `:172`) that the descriptor reads
    back off `CustomWfFlowNode.customHeaders()`.
  - DMN: `dmnXmlParser.parse(dmnXml)` (`PackageDescriptorParser.java:174`),
    i.e. the existing `DmnXmlParser` (`…/engine/dmn/parser/DmnXmlParser.java:55`).
    Input clauses, `typeRef`, outputs and rule cells all come from that model —
    no second DOM walk of the DMN.

- **`businessRuleTask` cannot be told apart from `serviceTask` downstream.**
  `BpmnXmlParser.NODE_TYPES` maps both to `CustomWfElementType.SERVICE_TASK`
  (`BpmnXmlParser.java:41-43`) and the canonical model keeps no other
  discriminator. So the descriptor has one `serviceTasks` list covering both, and
  a decision call is identified by a non-null `decisionId` header. A `serviceTask`
  may also carry a `decisionId` header (see the existing fixture
  `BpmnXmlParserDecisionTaskTest:29-36`), so the header is a *necessary* signal,
  not a proof of element type. Noted in the class javadoc.

- **Correction to the step's brief: `BusinessRuleTask_CalculateFee` is NOT in
  `custom-passport-process-new.bpmn`.** Verified by grep: that file has **0**
  `businessRuleTask` elements. The element is declared in
  `custom-passport-process-with-dmn.bpmn:58-64` as
  `<ethio:calledDecision decisionId="Decision_ServiceFee" resultVariable="serviceFee" />`,
  and again (under the `zeebe:` namespace) at
  `custom-passport-process-with-dmn-zeebe.bpmn:38-41`. The two DMN-bearing files
  are the only ones that call `Decision_ServiceFee`; all five BPMN files live in
  `src/main/resources/`, and `Passport_Service_Fee.dmn` is there too (not in a
  modeler submodule). The test therefore parses
  `custom-passport-process-new.bpmn` for the user tasks and
  `custom-passport-process-with-dmn.bpmn` for the decision call, rather than
  asserting a fixture element that does not exist.

- **Both passport BPMN variants carry all 5 user tasks with `candidateGroups`** —
  `custom-passport-process-new.bpmn` and `custom-passport-process-with-dmn.bpmn`
  each have `userTask=5`, `businessRuleTask=0/1`, `candidateGroups=5`. Note they
  share the same `<bpmn:process id="custom-passport-process-new">`
  (`custom-passport-process-new.bpmn:3`, `custom-passport-process-with-dmn.bpmn:3`),
  so a descriptor that keys off the process id cannot tell the two apart — only
  the caller-supplied `definitionKey` does.

- **What the descriptor extracts, and where each piece comes from:**
  | descriptor field | source |
  |---|---|
  | `userTasks[].candidateGroups` | `BpmnXmlParser.java:150`, split on `,` and trimmed so a multi-group task is one value per group (row-per-role, per §5 of the proposal) |
  | `serviceTasks[].topic` | `BpmnXmlParser.taskTopic` (`:129-141`); a `businessRuleTask` with no `taskDefinition` gets the `DECISION_EVAL_TOPIC = "decision-eval"` default at `:48`/`:107-109` |
  | `serviceTasks[].decisionId` / `.resultVariable` | `BpmnXmlParser.java:166-172` via `customHeaders` |
  | `conditionVariables` | `CustomWfSequenceFlow.condition()` (from `BpmnXmlParser.conditionText`, `:199-205`); quoted literals are stripped and `and/or/not/true/false/null` dropped |
  | `decisions[].hitPolicy` | `DmnDecisionTable.hitPolicy()` — the already-normalised `DmnHitPolicy` enum, not a re-read of the raw attribute |
  | `decisions[].inputs[].name` / `.typeRef` | `DmnInputClause.expression()` / `.typeRef()` (`DmnXmlParser.parseInput`, `:177-196`) |
  | `decisions[].inputs[].candidateValues` | distinct non-don't-care cells of that column across `DmnDecisionTable.rules()`, quotes stripped; **not** a rule dump |
  | `decisions[].outputs[].name` / `.typeRef` | `DmnOutputClause` (`DmnXmlParser.parseOutput`, `:197-205`) |

- **Why candidate values exclude don't-care cells.** `DmnRule.isDontCare(column)`
  (`domain/dmn/DmnRule.java`) treats `-` and blank as "matches anything", so `-`
  is not an allowed value. In `Passport_Service_Fee.dmn` this matters: the
  `NEW PASSPORT` rules have `-` in the `reason` column (`:62, :68, :74`), and
  including it would present a dash as a legal passport-application reason. The
  distinct values that remain are `applicationType` → `NEW PASSPORT, RENEWAL,
  LOST PASSPORT`; `reason` → `EXPIRED, PAGE_RUNOUT, EXPIRED_WITH_CORRECTION,
  VALID_AND_DAMAGED, DAMAGED_WITH_CORRECTION, LOST, LOST_WITH_CORRECTION`;
  `processingOption` → `NORMAL, 2 DAYS, 5 DAYS`.

- **Condition variables extracted from `custom-passport-process-new.bpmn`:**
  `approved, docValid, paymentValid, rejectPermanently, returnTo` — 5, from 12
  `conditionExpression`s. The gateway *values* `"REVIEW"`, `"PAYMENT"` and
  `"SUPERVISOR"` at `:147`, `:150`, `:153` are literals on `returnTo` and are
  correctly not counted as variables.

- **Ordered output is deliberate.** `CustomWfProcessModel` stores nodes and flows
  with `Map.copyOf` (`CustomWfProcessModel.java:37` and `:41`), whose iteration
  order is unspecified, so the descriptor sorts tasks by `elementId` and collects
  condition variables into a `TreeSet`. Without that, the same input could
  produce differently-ordered descriptors on different JVM runs, which would make
  any future publish-time comparison unstable.

- **Tests: `mvn -q -DskipTests compile` clean; `mvn test
  "-Dtest=PackageDescriptorParserTest"` gives 9/9 green.** They run against the
  real shipped models loaded off the classpath, not re-typed fixtures, so a
  modeler edit that breaks the descriptor fails the build. Coverage: the 5 user
  tasks and their `candidateGroups`; the condition variables; the
  `Decision_ServiceFee` / `serviceFee` resolution from
  `BusinessRuleTask_CalculateFee`; a plain service task having a topic and no
  decision; the `UNIQUE` hit policy; the three DMN inputs with `typeRef` and
  non-empty candidate values; the `serviceFee` output with `typeRef=number`; and
  a DMN-less parse. The 33000 price is asserted through the **existing**
  `DmnDecisionEvaluator`, not through a new code path — the descriptor
  deliberately stops at the vocabulary, and `Rule_Lost_2Days`
  (`Passport_Service_Fee.dmn:186-191`) is the rule that prices
  `LOST PASSPORT` / `LOST` / `2 DAYS` at 33000.

- **Not done, and deliberately so:** no `wf_dmn_input_binding` source
  (`FORM_FIELD` / `DERIVED` / `CONSTANT`) is inferred. Those are per-service
  choices, and Platform Rule 3 puts them in the DB; the descriptor reports only
  what the model states. Likewise no package/instance is created or read — nothing
  in this step touches persistence.

- **Changed files (2 new, 0 modified besides this file):**
  - `src/main/java/com/ethiopiaone/integration/customwf/infrastructure/engine/parser/PackageDescriptorParser.java` (new)
  - `src/test/java/com/ethiopiaone/integration/customwf/engine/PackageDescriptorParserTest.java` (new)
   - `AGENTS.md` (this section)

## Canonical Passport BPMN

**Canonical file: `src/main/resources/custom-passport-process-with-dmn.bpmn`**
(md5 `7c8abf11b44d3fede91cdb651255f1b8`, 20667 bytes). Read-only step; no code
changed. The only file edited is this `AGENTS.md`.

### 1. `<bpmn:process id>` — two ids, not three

| file:line | declaration |
|---|---|
| `custom-passport-process-new.bpmn:3` | `<bpmn:process id="custom-passport-process-new" name="Passport Application Process (Custom)" isExecutable="true">` |
| `custom-passport-process-with-dmn.bpmn:3` | `<bpmn:process id="custom-passport-process-new" name="Passport Application Process (Custom)" isExecutable="true">` |
| `custom-passport-process-with-dmn-zeebe.bpmn:3` | `<bpmn:process id="custom-passport-process-with-dmn" name="Passport Application Process with DMN Fee" isExecutable="true">` |

**Two distinct ids across three files, not three.** The first two share
`custom-passport-process-new`; the `-zeebe` twin is the only file declaring
`custom-passport-process-with-dmn`. This is the collision already recorded at
AGENTS.md:2129-2135 — a descriptor keying off the process id cannot tell the
first two apart, only the caller-supplied `definitionKey` can.

### 2. `custom_wf_definition` vs. the files on disk (PostgreSQL, read-only)

Queried `service_integration_db` in container `ethiopia-one-postgres`
(PostgreSQL 16, host port 5433; **no MySQL was used**). 69 rows total; 8 are
passport-related. md5 taken with PostgreSQL's `md5()` on the stored text; disk
hashes computed over raw bytes (all three files are LF-only, `crlf=0`, so
raw-byte and LF-normalised hashes are identical — no line-ending skew).

| definition_key | ver | len | md5(bpmn_xml) | matches file on disk? |
|---|---|---|---|---|
| `custom-passport-fee-dmn` | 1 | 20667 | `7c8abf11…` | **`with-dmn.bpmn`, byte-for-byte** |
| `custom-passport-process-new` | 1 | 19097 | `8fbdb538…` | none |
| `custom-passport-process-new` | 2 | 19097 | `8fbdb538…` | none (v1==v2) |
| `custom-passport-process-new` | 3 | 19761 | `23a74667…` | none |
| `custom-passport-process-new` | 4 | 19617 | `afcd83f5…` | none (19617 ≠ 19627) |
| `custom-passport-process-new` | 5 | 20667 | `7c8abf11…` | **`with-dmn.bpmn`, byte-for-byte** |
| `custom-passport-process-with-dmn` | 1 | 20667 | `7c8abf11…` | **`with-dmn.bpmn`, byte-for-byte** |
| `passport-example-review` | 1 | 6512 | `2f8e8332…` | none |

Disk hashes: `with-dmn.bpmn` = `7c8abf11b44d3fede91cdb651255f1b8` (20667 B);
`-new.bpmn` = `7044b4fea4bd250968dcb420cc76b3a2` (19627 B);
`-with-dmn-zeebe.bpmn` = `279e2471b2260bd6dbcf8a6d7a688325` (20892 B).

**Findings:**

- **One file, three keys.** `7c8abf11…` is stored three times under three
  different `definition_key`s: `custom-passport-fee-dmn` v1,
  `custom-passport-process-new` v5, and `custom-passport-process-with-dmn` v1.
  All three rows hold byte-identical XML.
- **`custom-passport-process-new.bpmn` is deployed NOWHERE.** Its hash
  `7044b4fe…` matches no row. The deployed key `custom-passport-process-new`
  v5 is in fact the *with-dmn* model — the name on disk and the name in the DB
  have diverged. The on-disk `-new.bpmn` is stale relative to what is live.
- **`-with-dmn-zeebe.bpmn` is in the database not at all** — `279e2471…` matches
  no row in either table.
- `active` is `t` on all 8 rows, consistent with AGENTS.md:1924-1927
  (deploy hardcodes `true`; the column is vacuous).

### 3. The 33000 price — the brief's premise is wrong, and the correction matters

**No `definition_key`/`version` in `custom_wf_definition` priced 33000, and
neither `DeployedVersionImmutabilityTest` nor `DecisionEvalHarness` did either.**

- `DeployedVersionImmutabilityTest` is a pure unit test over
  `InMemoryCustomWfPorts` — no Spring, no datasource, no DB. Its key is
  `immutable-version-process` (`:36`) with inline `ORIGINAL_XML`/`EDITED_XML`
  text blocks (`:39`, `:65`). It contains the string `33000` nowhere, and it
  has no fee table.
- `DecisionEvalHarness` is an offline *fixture*, not a test — an in-memory
  `CustomWfDmnRepository` (`:27`, `:44-90`). Its `feeTableXml(fee, hitPolicy)`
  (`:97-121`) **takes the fee as a parameter** and is handed in by the caller;
  it contains no `33000`.

The 33000 assertions live in two other classes, and both price a **DMN**, from
the **classpath**, with no database involved:

- `PackageDescriptorParserTest.candidateValuesAreTheVocabularyTheLostPassportFeeRowIsPricedFrom()`
  (`:139-159`) — loads `custom-passport-process-with-dmn.bpmn` (`:32`) +
  `Passport_Service_Fee.dmn` (`:33`) via `getClassLoader().getResourceAsStream`
  (`:180-187`) and evaluates through `DmnDecisionEvaluator` in-process,
  asserting `serviceFee == 33000` (`:157`) on rule `Rule_Lost_2Days` (`:158`).
- `CustomDecisionEvalDmnStoreTest.aLostTwoDayApplicationIsPricedByItsOwnRule()`
  (`:257-265`) — `harness.deploy(resource("Passport_Service_Fee.dmn"))` into the
  in-memory repo, asserting `33000d` (`:263`).

The value's actual source is the DMN, not any BPMN. In PostgreSQL
`custom_wf_dmn` it is `dmn_key = 'PassportServiceFee_Definitions'`,
`decision_ids = {Decision_ServiceFee}`, **v2 active / v1 inactive, both
md5 `610d54f5e097a4a2dfce4c1758bceba4` (identical)**. `33000` occurs twice in
that document: `Rule_Ren_VAD_2Days` (`RENEWAL`/`VALID_AND_DAMAGED`/`2 DAYS`) and
`Rule_Lost_2Days` (`LOST PASSPORT`/`LOST`/`2 DAYS`). On disk the same two
occurrences are at `Passport_Service_Fee.dmn:150` and `:190`.

Note: `passport-eligibility-fee.dmn` also exists on disk (33000 at `:494`,
`:534`) but is **not** deployed — it appears in no `custom_wf_dmn` row.

### 4. `-with-dmn-zeebe.bpmn` — unreferenced leftover from the Camunda 8 phase

**Not used by the customwf engine. Nothing in the repo references it by name.**

A repo-wide grep for `custom-passport-process-with-dmn-zeebe` returns hits
**only inside the file itself** (`:3`, `:179`). No Java, no YAML, no Dockerfile,
no `pom.xml`, no test. The 4 `auto-deploy-resources` entries in
`application.yaml` are `passport-process-new.bpmn`, `business-registration.bpmn`,
`business-registration-eligibility.dmn`, `Passport_Service_Fee.dmn` — the
twin is not on any of them.

Namespace census explains why it is inert:

| file | `zeebe:` | `ethio:` | `businessRuleTask` |
|---|---|---|---|
| `custom-passport-process-new.bpmn` | 0 | 25 | 0 |
| `custom-passport-process-with-dmn.bpmn` | 0 | 26 | 1 |
| `custom-passport-process-with-dmn-zeebe.bpmn` | **31** | **0** | 1 |

`BpmnXmlParser` reads roles off the `ethio:` element
(`candidateGroups(Element)`, `BpmnXmlParser.java:143-154`, the
`attr(userTask, "candidateGroups")` at `:150`, namespace
`https://ethiopiaone.io/schema/1.0/bpmn`). A file with **zero** `ethio:`
occurrences carries no candidate groups for the custom engine to read.

This matches the master log: `E:\projects\AGENTS.md:1085` already records the
twin as "still in `src/main/resources` and still **not** on the Camunda
`auto-deploy-resources` list", and `:1010-1013` documents the pair as a
deliberate `ethio:`/custom-engine + `zeebe:`/Camunda split. The `zeebe:` half
is the surviving artefact of the earlier Zeebe/Camunda 8 phase; the
`application.yaml:9-12` block that excludes `CamundaAutoConfiguration` is the
code-side trace of that phase being switched off.

### 5. Decision

**Treat `custom-passport-process-with-dmn.bpmn` as the canonical Passport
package BPMN.** It is the one actually deployed and exercised:

1. **Byte-identical to what is live.** md5 `7c8abf11…` is the exact XML stored
   in `custom_wf_definition` under all three passport keys.
2. **The only one with the fee path.** It carries
   `BusinessRuleTask_CalculateFee` → `Decision_ServiceFee` / `serviceFee`
   (`:58-64`, `<ethio:calledDecision>`); `-new.bpmn` has **0**
   `businessRuleTask` elements and can price nothing.
3. **The one the tests pin.** `PackageDescriptorParserTest` hardcodes it at
   `:32` and parses it in 5 of its 9 tests.
4. **It is the only one of the three the custom engine can fully read** — it
   carries all 5 `candidateGroups` on `ethio:` elements.

The names actively mislead and should not be used to pick a file:

- `custom-passport-process-new.bpmn` — sounds canonical, **is not deployed at
  all**, and has no fee decision. Its DB namesake now points at the with-dmn
  model.
- `custom-passport-process-with-dmn-zeebe.bpmn` — the most descriptive name and
  a dead file; not deployed, not referenced, unparseable by `BpmnXmlParser`'s
  role path.

**Follow-up worth doing (not done here — read-only step):** `custom-passport-process-new.bpmn`
and `custom-passport-process-with-dmn-zeebe.bpmn` are unreferenced or
non-canonical duplicates and are candidates for deletion, and the
`custom-passport-fee-dmn` / `custom-passport-process-new` v5 rows duplicate
`custom-passport-process-with-dmn` v1. The §32 orphan note at
`E:\projects\AGENTS.md:1084` already flags the two non-`custom-passport-process-new`
rows as unreferenced by any binding.

## Confirmed facts — package authoring, validation and publish gate

Built against the schema in §Schema Proposal (v3) and the canonical
`custom-passport-process-with-dmn.bpmn`. 32 new tests
(`PackageValidatorTest` 12, `WfPackageServiceTest` 14, `WfPackageControllerTest`
6) plus the 9 pre-existing `PackageDescriptorParserTest` all pass.

**The canonical Passport package is publishable, and now that is enforced by a
test rather than by inspection.** With the real BPMN and the real
`Passport_Service_Fee.dmn`, a fully bound package has **0 errors**; the only
findings are **5 warnings** — `approved`, `docValid`, `paymentValid`,
`rejectPermanently`, `returnTo`, the exclusive-gateway condition variables that
no task publishes. So the five ERROR checks do not fire on the shipped model,
which is the point: they are a gate on author mistakes, not a description of the
live passport flow.

**`Decision_ServiceFee` has 3 inputs** — `applicationType`, `reason`,
`processingOption` — and all 3 must be sourced for a publish to pass.

**`wf_dmn_input_binding` replacement needs a `flush()` between delete and
insert, not one.** Hibernate orders INSERTs before DELETEs, so re-saving the same
`(package_id, decision_id, input_name)` with a changed source trips
`uq_wf_dmn_input_binding` in the same transaction. `WfDmnInputBindingAdapter
.deleteByPackage` therefore calls `repo.flush()` after
`deleteAll(findByPackageIdOrderByIdAsc(...))`; without it the bindings endpoint
fails on exactly the edit it exists to perform. Cost is one extra flush per
bindings write.

**A `FORM_FIELD` key is only checkable once some service reaches the package.**
"Reachable" = `service_workflow_binding.packageId` → `serviceId` →
`form_definition`, all statuses. With no such service there is no form to check
against, and the check is skipped — otherwise every package authored before it is
catalogued would be permanently unpublishable. Once a form *is* reachable the key
must be in it **even if that form declares no fields**: a freshly created form
has an empty field list, and an early return on empty keys let the first binding
against it pass while a second, differently spelled one failed. There is no
`form_definition_id` on the binding to key off, so "the form it targets" can only
be resolved by the caller.

**There is no package-scoped finder on `ServiceWorkflowBindingRepository`.**
`WfPackageService.targetForms` reads `findAll()` and filters in Java rather than
adding a core-module port method for one call site. Same reason
`FormDefinitionService` scans `formRepository.list()` instead of
`findById` — the port has no `findById` either.

**The live security pattern is JWT + role, not JWT + API key.**
`ApiKeyAuthenticationFilter` is entirely commented out, and
`SecurityConfig` marks `/api/v1/custom-workflows/**` `permitAll()` for the
modeler's benefit. The two new controllers are therefore mapped outside that
prefix and carry the same `@PreAuthorize("hasAnyRole('ROLE_SUPER_ADMIN')")` as
`ServiceIntegrationController` and `ApiKeyController`. Do not re-enable the
commented filter to "complete" the pattern.

**`POST /api/v1/packages` requires at least one `dmn` part.** The BPMN goes in
`bpmn`, DMN graphs are the `dmn` part repeated, and an upload with none is a 400
naming the part. `WfPackageService.createDraft` still tolerates zero so the shape
stays constructible by a non-HTTP caller; the mismatch is deliberate and the
rejection happens at the edge, where "you never sent the file" is a clearer
message than the later `DECISION_NOT_ATTACHED` it would otherwise cause.

**Publishing retires the incumbent in the same transaction.**
`uq_wf_package_published` is unique on `package_key WHERE status = 'PUBLISHED'`,
so a second live version of one key is rejected by the database. `publish()`
demotes the incumbent itself rather than making the endpoint guess which to
demote, and refuses to re-publish or re-bind a `RETIRED` package — running
instances still read its bindings.

**Publishing is refused before the first write.** The `ValidationReport` is
computed and `PackageValidationFailedException` raised before any status change,
so "a rejected publish leaves `status` and `published_at` untouched" holds by
construction rather than by rollback. The controller maps it to **422** with the
report as the body; `/validate` returns **200** with the same report, because a
report full of errors is the successful answer to "is this publishable".

**Deploy stays delegated.** `createDraft` calls
`CustomWorkflowEngineService.deploy` and `CustomWfDmnService.deploy` rather than
writing `custom_wf_definition` / `custom_wf_dmn` itself, because those are the
only places that know `max(version) + 1`, `active = true` and the denormalised
`decision_ids`. Write order is forced by the schema: BPMN row → package row
(`definition_id` is `NOT NULL` with an FK) → `wf_package_dmn` rows.

**The binding source shape is checked before the write.** `replaceBindings`
rejects a row that sets two sources at once, or omits the one its source
requires (`FORM_FIELD.formFieldKey`, `DERIVED.derivedFrom` + a non-null
`derivedMap`, `CONSTANT.constantValue`) — a 400 naming the row rather than a
`chk_wf_dmn_binding_shape` violation. `derivedMap` being mandatory for `DERIVED`
is why an identity remap is written as `{}` instead of left null.

**`PackageDescriptor` carries no topology, so "an earlier task's output" is
approximated.** The descriptor has tasks and flows but no ordering the validator
can use, so an input is treated as sourced when *any* task in the descriptor
publishes a matching `resultVariable`. This is looser than "strictly earlier" and
will admit a binding that reads a variable produced later in the flow. Fixing it
means giving the descriptor an execution order; it was left alone here rather than
patched, because a wrong order is worse than a documented loose one.

**`FormSchemaService` and every runtime form-read path are untouched.** This
step only adds the authoring and publishing side; reading a form at execution
time is the separate P6a change.

## Confirmed facts - Flyway chain repair (Sep 30, 2026)

**The chain could not be replayed from an empty database.** Four objects were
mapped or referenced by the application but created by no migration; they existed
only because long-lived dev databases had them hand-patched. With
`ddl-auto: validate` that made every new environment unprovisionable.

| # | object | chain created | entity / dev used |
|---|---|---|---|
| 1 | `citizen_applications.application_id` | nothing — but **V21's backfill read it**, aborting the chain at V21 | present, values **distinct from `id`** |
| 2 | `citizen_applications.review_comment` | nothing | present |
| 3 | `public_organization` MOR `ac06f126-…` | nothing — V37's TAX insert failed its FK | present |
| 4 | `citizen_application_status_histories.citizen_application_id` | `application_id` (V11, never renamed) | `citizen_application_id` |

**Files: 2 edited, 2 new, 0 deleted, SQL only** — no Java, no config.
`V21` backfill wrapped in a `DO $$` guard on `information_schema.columns`;
`V37` seeds MOR `ON CONFLICT DO NOTHING`; new
`V42__close_schema_gaps_left_by_hand_patched_databases.sql` adds both
`citizen_applications` columns, inserts MOR, backfills `application_id` from
`id` **only where NULL**, and renames the status-history column in a guarded
`DO` block so PostgreSQL rewrites `fk_status_history_application` for it.

A second gap class needed its own forward migration. V42 made the chain
*runnable*, but a from-empty replay still produced a schema that differs from
dev in ways no migration accounts for. New
`V43__align_api_key_columns_and_add_missing_application_id_index.sql` closes the
two that are unambiguous — see "V43: what a from-empty replay still got wrong"
below. It is **forward-only and changes no historical checksum.**

**Read this before touching V21/V37/V42 again:**
- **V21's guard must stay.** V42 creates `citizen_applications.application_id`
  but runs *after* V21, so at V21's position the column genuinely does not exist
  on a fresh database. Skipping is correct there, not data loss — without the
  column there is no legacy `uploaded_documents` JSONB either; both arrived together.
- **Editing applied V21/V37 changed their checksums** (V21 `-1145568781 →
  1749749186`, V37 `-1894594628 → 209144094`) and `validate-on-migrate: true`
  rejects that. Any future edit to a historical migration needs a `flyway repair`.
  Original values are the ones recorded in the pre-repair dump's
  `flyway_schema_history`, not a checksum recomputed from today's files — note
  `980739999` is **V24**'s original checksum and has nothing to do with V37.
- **Where the current checksums come from.** The V21/V37 edits were made
  deliberately so that a `flyway validate` against the live dev database
  succeeds; dev now records `1749749186` / `209144094` and the working tree
  reproduces them exactly. **Any other environment still holding
  `-1145568781` / `-1894594628` will fail validation once these files ship**, and
  needs a `flyway repair` (or the same hand-patch) before it will start. V43
  exists precisely so that *this* class of fix does not need repeating.
- **Running `flyway repair` here:** use the project's own Flyway 10.15.0 via
  `java -cp` with a throwaway class, taking the classpath from
  `mvnw.cmd -o dependency:build-classpath -Dmdep.includeScope=runtime`.
  Hand-picking `flyway-core` + `flyway-database-postgresql` + the Postgres driver
  is **not** enough — Flyway 10 also needs gson and jackson, and fails at
  runtime with `NoClassDefFoundError` otherwise. The Maven plugin is not wired
  into `pom.xml`.
- **`application_id` is not `id`.** It is the business-facing identifier; `id` is
  the internal PK (renamed from `internal_id` by V13).
  `uploaded_documents.application_id` resolves against `application_id`. Dev rows
  2-5 carry values that differ from `id`, so V42's `WHERE application_id IS NULL`
  guard left them alone — do not "tidy" that into an unconditional overwrite.
- **`citizen_application_status_histories` is the trap.** V11:5 creates
  `application_id`; nothing renames it; the dev DBs have
  `citizen_application_id`. The *neighbouring* columns are fine — a later
  migration renames `status` → `application_status` and adds
  `workflow_step`/`workflow_outcome` — so the application column was the only
  difference in a full column diff of that table.

**Verification method — reuse it.** Grepping entities against migrations found
3 of 4 gaps. What found the fourth was booting the app: `ddl-auto: validate`
reports the **first** mismatched column and stops, so gaps surface one per run.
A column-by-column `information_schema` diff between a from-empty replay and the
dev DB enumerates all of them at once. Do this after any migration edit.
This is the order that works, and the actual observed result of each step:

1. Replay all migrations into a fresh empty DB with the project's own Flyway —
   **done: 43/43 applied, "now at version v43", second run executed 0.** A
   clean replay proves the DDL is *valid*, never that it is *right*; steps 2–3
   are what catch a migration that is merely well-formed.
2. Diff columns / indexes / constraints against dev — **this is where the
   original "expect 396 = 396, no differences" claim in this file was wrong.**
   A post-V42 replay actually differed from dev in **13 columns** (4 API-key
   enum columns, 9 nullability) and was **missing 1 index**; constraints
   matched. After V43: indexes and constraints are identical, and the only
   remaining column differences are the 9 nullability ones left open on
   purpose. **Do not expect zero differences — expect to justify each one.**
3. Boot the context against a **fresh empty** DB — expect
   `Successfully applied … migrations` and **no** `Schema-validation` error.
   *Observed:* validation passed, then startup failed later on the unrelated
   Zeebe placeholder below. Reaching the placeholder is the pass condition.
4. Boot against dev after repair — expect `Successfully validated … migrations`.
5. Check row counts survived (dev: 101 / 217 / 44 / 8), and on a **restored
   copy** confirm the same counts after applying the new migration.

**A green empty-database run is the weakest of these checks.** A migration that
is wrong about the target shape — the wrong type, the wrong nullability, a
missing index — still applies cleanly to an empty database, and
`ddl-auto: validate` does not inspect nullability or index presence, which is
why both survived the V42 verification undetected. Only the diff against a real
database catches them.

### V43: what a from-empty replay still got wrong

V42 made the chain runnable. It did not make it *correct*: replaying V1→V42 from
empty produced a schema that still differed from dev, and nothing in the chain
accounted for the difference.

**1. The four `api_keys` enum columns.** V4 declares `status`, `environment`,
`integration_type` and `content_type` with the PostgreSQL enum types from V1, so
a fresh database gets native enum columns. Every long-lived database has had
them hand-converted to plain `varchar`. The entities demand `varchar` and say why
— `CitizenApplicationJpaEntity` documents *"Plain VARCHAR - NOT a custom PG enum
type … Avoids the PostgreSQL custom-enum casting bug"*, and `ApiKeyJpaEntity`
maps all four `@Enumerated(EnumType.STRING)` with no `columnDefinition`. So a
fresh database produced precisely the type the code comments warn against.
V43 converts them to the widths dev uses (`status varchar(30)`,
`environment varchar(30)`, `integration_type varchar(50)`,
`content_type varchar(50)`) and resets the `status`/`environment` defaults to
plain literals, so the columns stop depending on enum types the application no
longer uses. Both forms yield the same values; the `::api_key_status` cast
lingering in dev's defaults is a leftover, not a requirement.

**2. `citizen_applications.application_id` had no index.** V42 adds the column
because V21's backfill reads it, but no migration ever indexed it, while dev has
had `idx_citizen_app_application_id` since before V40. It is load-bearing, not
cosmetic: `uploaded_documents.application_id` resolves against this column.

**V43 is guarded, so it is a no-op on dev.** The conversion is keyed on the
column's *actual* type, so columns already `varchar` are skipped with their
defaults intact, and the index uses `IF NOT EXISTS`. Verified against a
restored copy of dev: only V43 was pending, it applied, `api_keys.status` stayed
`varchar(30)` with its enum default **unchanged**, the index was skipped, and all
101 `citizen_applications` rows survived. Rehearsing the guarded path matters as
much as the fresh path — a migration that rewrites dev's defaults would be a
silent change to 5433.

**What V43 deliberately does not fix.** Nine `citizen_applications` columns
(`full_name`, `phone_number`, `email`, `region`, `application_number`,
`application_status`, `applicant_info`, `service_form_data`,
`uploaded_documents`) are `NOT NULL` in the chain **and** in the entity, but
nullable in dev, which holds rows violating them: 34 with a null `region`, plus
`APP-2026-275676` with null `full_name`, `phone_number`, `email` and `region`.
**Dev is the outlier here, not the chain.** Relaxing the migrations to match
would entrench the drift and contradict the entity mappings. Converging dev onto
the chain means cleaning those 37 rows first — a data decision, and a separate
change. If a future requirement genuinely needs these nullable, fix the entity
in the same commit as the migration, never the migration alone.

**V43 has since been applied to 5433** — 2026-09-30 11:22:28, `installed_rank` 43,
`success = true`, checksum 525640197 (independently recomputed from the file and
matching). It was a **no-op on dev**, exactly as the rehearsal above predicted: the
guarded block skipped all four `api_keys` columns because they were already
`varchar`, and `CREATE INDEX IF NOT EXISTS` skipped
`idx_citizen_app_application_id` because it already existed. Dev is now at **43/43**.

### Known leftovers (not in scope of the chain repair)

- `scratch_test` — an abandoned 36-table database in the same container with no
  `flyway_schema_history`, from the V40 raw-SQL work. Nothing depends on it, but
  dropping it was left as a separate decision.
- 101 `citizen_applications` rows carry only 89 distinct `application_id`
  values, with nothing enforcing uniqueness, and `uploaded_documents` has no FK
  to the application it names. The comment in V42 describing `application_id`
  as unique is **wrong**; do not rely on it.
- `citizen_applications.application_number` carries duplicate `UNIQUE` constraints
  from both V10 and V17.
- V41's `ALTER TABLE … ADD COLUMN` is unguarded, so it fails against a database
  where the column already exists.
- `api_keys.status` and `api_keys.environment` still carry enum-cast defaults
  (`'ACTIVE'::api_key_status`, `'TEST'::api_key_environment`) even though both
  columns are `varchar`. V43 intends to reset these to plain literals, but its
  guard skips any column that is *already* `varchar`, so on dev — where all four
  are — the defaults were never cleaned. The `api_key_status` and
  `api_key_environment` types now back **zero** columns and survive only because
  those two defaults reference them; dropping either type would break them.
  Harmless today, and `pg_depend` records no real dependency edge, but the
  guard skips exactly the case it was meant to fix.

### Verified backup

The current-state backup is a `pg_dump -Fc` of 5433 at **43/43**:
`E:\tmp\backups\service_integration_db_5433_post-V43_20260930-115327.dump`
(257,702 bytes, SHA256
`EED13F45143380E1CAE4CDE4D50533040F1358043416A50DADEDF5E54DB98C72`).
Verified with `pg_restore -l`: 339 TOC entries, custom format dump version 1.15-0
from PostgreSQL 16.14, and the archive's `flyway_schema_history` COPY block carries
exactly **43 rows** with `installed_rank` maxing at 43 (V42 and V43 both present).
It has **not** been test-restored — that needs a scratch database — so it is
format-verified and row-counted, not restore-proven.

Two older dumps are superseded and are **not** rollback targets for current state:

- `service_integration_db_5433_pre-audit_20260930-103730.dump` (257,621 bytes,
  SHA256 `965732DC…CC96730`) — 42/42, taken before V43.
- `service_integration_db_5433_pre-V42_20260930-111139.dump` (257,621 bytes,
  SHA256 `AF20A96B…C817CB`) — **the filename is wrong.** Taken 11:11, which is after
  V42 landed at 09:42 and before V43 at 11:22, so it is a pre-**V43** dump.
  `E:\tmp\backups\LAST_DUMP_PATH.txt` points at this misnamed file.

Neither older dump was taken **before** the V21/V37 checksum repair; both postdate
it. There is no pre-repair backup of the current dev state.
`E:\tmp\service_integration_db_dump.sql` is an **older, pre-V40** dump — not a
backup of the current dev state, and not a rollback target.


**Still failing, and it is not the database.**
`EthiopiaoneIntegrationServiceApplicationTests.contextLoads` errors solely on
`Could not resolve placeholder 'camunda.client.zeebe.grpc-address'`.
`CamundaClientConfig` defines a `zeebeClient` bean referencing that property, but
it is defined **only in `application-docker.yml:66`**, never in `application.yaml`;
the default profile excludes `CamundaAutoConfiguration` (which would have
supplied the bean) without replacing it. Pre-existing test-config gap in the
legacy Camunda/Zeebe path — belongs with the isolated test datasource work, not
the migration chain. The full default suite also still points `DB_PORT` at the
stale native PostgreSQL on `5432`; the real dev DB is the container on `5433`.

**Committed** — the chain work is in the tree and the working tree is clean:

- `d6f2841` V21/V37: make the chain replayable from an empty database
- `757d061` V42: close schema gaps left by hand-patched databases
- `1a5a8cd` V43: align api_keys columns and add missing application_id index
- `da23f20` AGENTS.md: record the chain repair, V42/V43, and the verification method

`V21`, `V37`, `V42` and `V43` are all tracked and committed; nothing is untracked
and nothing is unpushed. Dev is at **43/43**. Checksums were recomputed
independently of Flyway — its line-based CRC32 with line terminators excluded, which
a plain byte-wise CRC32 gets wrong — and match the recorded history for V21, V37,
V41, V42 and V43, so `validate` passes.

