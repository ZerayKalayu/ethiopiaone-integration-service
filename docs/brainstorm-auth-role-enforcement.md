# Brainstorm: User/Role Authentication for Task Claiming & Completion

## Problem Statement
How to properly authenticate users and enforce role-based access when claiming and completing workflow tasks, preventing wrong users from accessing tasks they're not authorized for.

## Current State
- Mock auth in Angular (hardcoded users with fixed roles)
- Backend only receives `username` via query param or body
- No real auth enforcement in dev mode (`permitAll()`)
- Role enforcement already exists on backend via `WorkflowProperties.userWorkflowRoles` config

## Recommended Approach: Option B (Backend-Served Auth)

### Architecture
```
Angular Login → GET /api/v1/auth/me?username=X → Backend returns { username, displayName, role, workflowRoles }
```

### Backend Changes
1. **Extend `user-workflow-roles` config** with display names
2. **New endpoint: `GET /api/v1/auth/me?username=X`**
   - Returns user info including roles from config
   - Validates user exists in system
3. **Existing enforcement stays** — `changedBy` field on claim/complete already validates role

### Frontend Changes
1. **Replace mock auth** with real API call to `/auth/me`
2. **Store returned user object** (including roles) in localStorage
3. **Login screen**: Allow selecting username (no password needed for dev)

### Benefits
- No code changes needed to test different roles
- Single source of truth for roles (backend config)
- Stepping stone to Keycloak (swap `/auth/me` for JWT introspection later)

## Discussion Points for Next Session
1. Where should user display names be stored? (config vs database)
2. Should we add password verification even in dev mode?
3. How to handle role changes without restart?
4. Audit logging for role-based access attempts?
5. Integration with Angular route guards?
