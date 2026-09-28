# MVP Prompt: Multi-Service Workflow Platform Demonstration

## MVP Goal
Demonstrate that different public services can use the same Camunda 8 workflow platform with shared infrastructure while supporting service-specific variants.

## Core Services (Must Implement)
1. **Passport Application** - Already partially supported, needs full variant coverage
2. **Business License Application** - Fully supported, needs variant extensions  
3. **Birth Certificate Request** - New process to implement

## Platform Context (Existing Architecture)
- **Framework**: Spring Boot 3.3.x + Camunda 8 (Zeebe) 
- **Workflow Config**: `application.yaml` `process-definitions` section maps categories → BPMN process IDs → type-form-schemas
- **Existing Type-form-schemas**: NEW, RENEWAL, LOST, DAMAGED, EMERGENCY, DIPLOMATIC (passport types)
- **Domain Model**: `PublicService` → `PublicServiceCategory` → `PublicServiceType` (typeCode, displayName, cost, processingDays)
- **Repository**: `PublicServiceTypeJpaRepository` with `findByServiceIdAndTypeCode`
- **Workflow Infrastructure**: `workflow.yml` config, definition-sync polling Camunda REST, task-element-ids → WorkflowAction mapping
- **Existing BPMN**: `business-registration.bpmn`, `passport-process-new.bpmn`
- **REST Endpoints**: `CitizenApplicationController`, `ServiceApplicationController`

## Implementation Tasks

### 1. Update PublicServiceType Enum/Repository
- Add type codes for new service variants:
  - **Passport**: Already has NEW, RENEWAL, LOST, DAMAGED, EMERGENCY, DIPLOMATIC
  - **Business License**: ADD `SOLE_PROP`, `CORP`, `PARTNERSHIP` (if not existing)
  - **Birth Certificate**: ADD `STANDARD`, `CERTIFIED_COPY`, `LATE_REGISTRATION`
  - **Driving License** (optional): `NEW`, `RENEWAL`, `DUPLICATE`
  - **Tax Registration** (optional): `NEW_REG`, `TAX_CLEARANCE`, `VAT_REG`

### 2. Create/Update BPMN Process Definitions
**Passport Variants** (update existing `passport-process-new.bpmn` or create new):
- Must support exclusive gateway routing by type at start
- Type-specific task assignees and service-tasks
- Type-specific form validation
- Email templates per variant

**Business License** (if extending):
- Similar structure to `business-registration.bpmn` but for license issuance
- Parallel checks (tax, background) per business type

**Birth Certificate** (new):
- `birth-certificate-standard.bpmn` - Basic request process
- `birth-certificate-certified.bpmn` - Certified copy process
- `birth-certificate-late.bpmn` - Late registration process
- Key stages: Application receipt → Validation → Verification → Approval → Certificate generation

### 3. Update application.yaml Workflow Config
Under `process-definitions`, add entries for each service:

```yaml
process-definitions:
  # Passport (already has Immigration → process-passport-application)
  - service-category: Immigration
    bpmn-process-id: process-passport-application
    resource: passport-process-new.bpmn
    type-form-schemas:
      # Already has: NEW, RENEWAL, LOST, DAMAGED, EMERGENCY, DIPLOMATIC
      # Add any missing variants
      
  # Business License (new entry)
  - service-category: Business
    bpmn-process-id: process-business-license
    resource: business-license.bpmn
    type-form-schemas:
      SOLE_PROP:
        title: Sole Proprietorship License
        fields: [...]
      CORP:
        title: Corporation License  
        fields: [...]
      PARTNERSHIP:
        title: Partnership License
        fields: [...]
  
  # Birth Certificate (new entry)
  - service-category: VitalRecords
    bpmn-process-id: process-birth-certificate
    resource: birth-certificate.bpmn
    type-form-schemas:
      STANDARD:
        title: Standard Birth Certificate
        fields: [...]
      CERTIFIED_COPY:
        title: Certified Copy
        fields: [...]
      LATE_REGISTRATION:
        title: Late Birth Registration
        fields: [...]
```

### 4. Create Type-Form-Schemas per Service Variant
Each schema defines the form fields shown in the UI for application submission. Based on existing passport schemas, structure should include:

**Passport Variants** (detail from user requirement):
- **NEW**: Application form with national ID, birth certificate, photos, etc.
- **RENEWAL**: Previous passport number, expiry date, renewal reason
- **DAMAGED**: Previous passport number, damage description, damage type
- **LOST/STOLEN**: Previous passport number, police letter, loss documentation
- **PAGE_RUNOUT**: Passport details, new photos, supporting documents
- **NEW_EOID**: Valid passport, entry stamp/visa, Ethiopian passport copy, birth certificates, death certificates if applicable

**Business License Variants**:
- SOLE_PROP: Business name, owner details, capital amount, business address
- CORP: Company registration number, share capital, director details
- PARTNERSHIP: Partner details, capital contribution, partnership agreement

**Birth Certificate Variants**:
- STANDARD: Applicant details, parents' information, registration location
- CERTIFIED_COPY: Requester details, relationship to applicant, purpose
- LATE_REGISTRATION: Late registration reason, late declaration, supporting affidavits

### 5. Update/CitizenApplication REST Endpoints
Extend existing controllers to handle service-type-specific logic:

**CitizenApplicationController** - Enhance:
- `POST /` - accept `serviceCategory` and `serviceType` in payload
- Validate payload against matching type-form-schema
- Start workflow with correct BPMN process based on category+type
- `GET /status/{applicationNumber}` - display service-specific processing time/fee
- `GET /{applicationNumber}/workflow` - show service-specific workflow state
- Document upload with service-type-specific requirements

**New endpoints if needed**:
- `GET /catalog` - list all available services, categories, types with variants
- `GET /{serviceCategory}/{serviceType}/schema` - retrieve form schema for a type

### 6. Document Management Updates
- Update `UploadedDocument` entity with `serviceType` and `documentCategory` fields
- Service-specific document requirement validation
- MinIO folder organization: `{serviceCategory}/{serviceType}/{applicationNumber}/`

### 7. Camunda Process Definition Updates
For each BPMN process:
- Start event with type selection gateway
- User tasks with service-type-specific assignees
- Service tasks with appropriate job workers (cert-generator, doc-generator, etc.)
- Exclusive gateways for approval/rejection per variant
- Email notifications with service-specific templates

### 8. Database Migration (Flyway)
- Add new typeCode entries to `public_service_type` table
- May need to update `public_service` table if new columns needed
- Create migration script `V{NNN}_add_service_variants.sql`

### 9. Testing Strategy
- Unit tests: PublicServiceType creation, schema validation
- Integration tests: Workflow start per service type, document validation
- BPMN model validation: Each process deploys correctly to Camunda 8
- End-to-end: Submit application per service type, complete workflow

## Success Criteria for MVP
- [ ] Three core services (Passport, Business License, Birth Certificate) demonstrable
- [ ] Each service has 2-3 variants fully functional
- [ ] REST API accepts service-type-specific payloads and validates against schemas
- [ ] Each service triggers its Camunda BPMN workflow
- [ ] Workflow completion produces service-specific outcomes
- [ ] Document requirements validated per service type/variant
- [ ] Processing times and fees displayed correctly per variant
- [ ] Same workflow platform handles all three service types seamlessly

## Priority Order
1. **Critical**: Add type codes to PublicServiceType, update application.yaml configs
2. **High**: Create BPMN processes for 3 core services with 2 variants each
3. **High**: Extend REST endpoints for service-type handling
4. **Medium**: Form schemas and document validation per variant
5. **Low**: Additional variants (Driving License, Tax Registration) if time permits