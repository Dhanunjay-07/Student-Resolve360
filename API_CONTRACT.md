# Resolve360 — Shared API Contract (`API_CONTRACT.md`)

This document defines the unified contract between the **React Frontend (`http://localhost:5173`)**, the **Spring Boot Backend (`http://localhost:6789`)**, and the **Python FastAPI AI Microservice (`http://localhost:8000`)**.

---

## 1. Base URLs & Service Ports

| Service | Local URL | Purpose |
| :--- | :--- | :--- |
| React + Vite Frontend | `http://localhost:5173` | SPA for Student, Staff, and Admin |
| Spring Boot Core API | `http://localhost:6789` | Primary REST API, Auth/JWT, RBAC, Persistence, AI Gateway |
| Python FastAPI AI Service | `http://localhost:8000` | Independent Gemini AI analysis, triage, and risk assessment |
| Swagger UI (Spring Boot) | `http://localhost:6789/swagger-ui.html` | Interactive Spring Boot API docs |
| Swagger UI (FastAPI) | `http://localhost:8000/docs` | Interactive AI Microservice API docs |

---

## 2. Authentication & Security Conventions

- **Scheme:** Stateless HS256 JWT Bearer Token (`Authorization: Bearer <accessToken>`).
- **Token Claims:** `sub` (email), `userId` (Long), `role` (`STUDENT` | `STAFF` | `ADMIN`), `iss: "resolve360"`, `iat`, `exp` (default `900s`).
- **Public Endpoints:**
  - `POST /api/auth/login`
  - `POST /api/auth/register`
  - `POST /api/auth/forgot-password`
  - `GET /api/settings/public` (optional maintenance banner / university name)
  - `/swagger-ui/**`, `/swagger-ui.html`, `/v3/api-docs/**`
- **Timestamps:** ISO-8601 strings (`LocalDateTime` serialized without numeric arrays, e.g., `2026-12-11T15:00:00`).
- **Standard Error Payload:**
  Spring Boot returns standard JSON error fields (`status`, `error`, `message`, `path`, `timestamp`) via `ResponseStatusException` / `@RestControllerAdvice`.

---

## 3. Canonical Enums & Status Compatibility

### Roles
- `STUDENT`
- `STAFF`
- `ADMIN`

### Priority / Urgency / Risk Severity
- `LOW`, `MEDIUM`, `HIGH`, `CRITICAL`

### Support Request Status Mapping
Spring Boot persists `SupportRequest.Status`:
- `SUBMITTED`, `ANALYZING`, `ASSIGNED`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`, `ESCALATED`

Compatibility rules:
- Requests created via `POST /api/requests` start as `SUBMITTED` (displayed in the Frontend UI as `OPEN` via status normalization, or if `ANALYZING`/`ASSIGNED` also grouped as `OPEN` unless assigned/started).
- Backend status update endpoints accept **both** backend enum names (`SUBMITTED`, `ASSIGNED`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`, `ESCALATED`) and Frontend UI aliases (`OPEN` → `SUBMITTED`, `PENDING` → `WAITING`).

---

## 4. Spring Boot Core API Endpoints

### A. Authentication & Profile (`/api/auth`)

| Method | Path | Access | Request Body | Response (`2xx`) |
| :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/login` | Public | `{ "email", "password" }` | `200`: `AuthResponseDTO` (`message`, `user`, `accessToken`, `tokenType`) |
| `POST` | `/api/auth/register` | Public | `{ "name", "email", "password", "phone", "studentId?", "program?", "departmentName?", "year?", "section?" }` | `201`: `AuthResponseDTO` (creates `User` + `Student`) |
| `GET` | `/api/auth/me` | Authenticated | — | `200`: `UserProfileDTO` |
| `PUT` | `/api/auth/me` | Authenticated | `{ "name", "email?", "phone?", "departmentName?", "program?", "yearOfStudy?", "location?", "jobTitle?", "office?" }` | `200`: `UserProfileDTO` |
| `POST` | `/api/auth/forgot-password` | Public | `{ "email" }` | `200`: `{ "message": "If an account exists for that email, recovery instructions have been recorded." }` |

### B. Users & Directories (`/api/users`, `/api/departments`, `/api/staff`, `/api/students`)

| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/users` | `STAFF`, `ADMIN` | List directory profiles (`UserProfileDTO[]`, password omitted). |
| `POST` | `/api/users` | `ADMIN` | Create User + Student/Staff profile (`UserProfileUpsertDTO`). |
| `PUT` | `/api/users/{id}` | `ADMIN` | Update User + Student/Staff profile (`active`, role, department, IDs). |
| `PATCH` | `/api/users/{id}/status` | `ADMIN` | Toggle/update `active` status (`{ "active": true|false }`). |
| `DELETE` | `/api/users/{id}` | `ADMIN` | Delete user (`204`). |
| `GET` | `/api/departments` | `STUDENT`, `STAFF`, `ADMIN` | List departments (`DepartmentDTO[]`: `id`, `code`, `name`, `departmentName`, `description`, `email`, `contactEmail`, `contactNumber`, `location`, `slaHours`, `active`, `createdAt`). |
| `POST` | `/api/departments` | `ADMIN` | Create department (`DepartmentDTO`). |
| `PUT` | `/api/departments/{id}` | `ADMIN` | Update department (`DepartmentDTO`). |
| `DELETE` | `/api/departments/{id}` | `ADMIN` | Delete department (`204`). |

### C. Support Requests, Comments, History & Attachments (`/api/requests`)

| Method | Path | Access | Request / Behavior | Response |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/requests` | Authenticated | Scoped by role: `STUDENT` sees own; `STAFF` sees assigned or own department; `ADMIN` sees all. | `200`: `SupportRequestDTO[]` |
| `GET` | `/api/requests/{id}` | Authenticated (Owner / Dept Staff / Admin) | Single request with comments (internal notes stripped for `STUDENT`), history, and attachments. | `200`: `SupportRequestDTO` |
| `POST` | `/api/requests` | `STUDENT`, `ADMIN` | `{ "title", "description", "category?", "departmentId?", "priority?", "contactEmail?", "contactPhone?", "runAiTriage?" }`. Links student, runs AI safely if requested/configured, writes `RequestHistory`, notifies `ADMIN`. | `201`: `SupportRequestDTO` |
| `PUT` | `/api/requests/{id}` | `STAFF`, `ADMIN` | Update request details (`title`, `description`, `category`, `priority`, `status`, `departmentId`). | `200`: `SupportRequestDTO` |
| `PATCH` | `/api/requests/{id}/status` | `STAFF`, `ADMIN` | `{ "status", "resolutionNote?" }`. Logs `RequestHistory` and notifies student. | `200`: `SupportRequestDTO` |
| `PATCH` | `/api/requests/{id}/priority` | `STAFF`, `ADMIN` | `{ "priority" }`. Logs `RequestHistory`. | `200`: `SupportRequestDTO` |
| `DELETE` | `/api/requests/{id}` | `ADMIN` | Deletes request (`204`). | `204` |
| `POST` | `/api/requests/{id}/comments` | Authenticated (Owner / Staff / Admin) | `{ "text", "isInternal": false }` (`isInternal` forced `false` for `STUDENT`). Logs `RequestHistory`; notifies student if public staff/admin reply. | `201`: `RequestCommentDTO` |
| `GET` | `/api/requests/{id}/history` | Authenticated (Owner / Staff / Admin) | Activity timeline entries ordered chronologically. | `200`: `RequestHistoryDTO[]` |
| `POST` | `/api/requests/{id}/attachments` | Authenticated (Owner / Staff / Admin) | `multipart/form-data` (`file`). Validates filename/size, stores safely on disk, saves metadata. | `201`: `RequestAttachmentDTO` |
| `GET` | `/api/requests/{id}/attachments/{attachmentId}` | Authenticated (Owner / Staff / Admin) | Streams attachment file securely. | `200`: Binary stream |

**`SupportRequestDTO` Shape:**
```json
{
  "id": 1,
  "ticketCode": "REQ-2026-0001",
  "title": "Unable to download Hall Ticket",
  "description": "...",
  "category": "Examination & Transcripts",
  "priority": "CRITICAL",
  "urgency": "HIGH",
  "status": "IN_PROGRESS",
  "backendStatus": "IN_PROGRESS",
  "studentId": 3,
  "studentName": "Aarav Sharma",
  "studentNumber": "NB-2024-1042",
  "departmentId": 2,
  "departmentName": "Examination & Records",
  "assignedStaffId": 5,
  "assignedStaffName": "Dr. Marcus Vance",
  "contactEmail": "aarav.sharma@northbridge.edu",
  "contactPhone": "+1 (555) 234-8910",
  "aiSummary": "Student cannot access examination hall ticket.",
  "riskLevel": "HIGH",
  "escalationRequired": true,
  "resolutionNote": "",
  "attachments": [],
  "comments": [],
  "history": [],
  "createdAt": "2026-12-11T10:00:00",
  "updatedAt": "2026-12-11T10:05:00"
}
```

### D. Routing, Workflow & Resolutions

| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `PUT` | `/api/routing/requests/{requestId}/department` | `STAFF`, `ADMIN` | Assign department (`{ "departmentId" }`). |
| `PUT` | `/api/routing/requests/{requestId}/staff` | `STAFF`, `ADMIN` | Assign staff (`{ "staffId" }`, accepts `User.id` or `Staff.id`). |
| `PUT` | `/api/routing/requests/{requestId}/assign` | `STAFF`, `ADMIN` | Atomic routing (`{ "departmentId", "staffId?" }`), logs history & notifies staff + student. |
| `POST` | `/api/routing/requests/{requestId}/auto-assign` | `STAFF`, `ADMIN` | Assign first available staff in department. |
| `POST` | `/api/resolutions/requests/{requestId}/resolve` | `STAFF`, `ADMIN` | `{ "remarks" }` — persists `resolutionNote`, sets `RESOLVED`, logs history, notifies student. |
| `POST` | `/api/resolutions/requests/{requestId}/reopen` | `STAFF`, `ADMIN` | Reopens resolved request (`IN_PROGRESS`). |
| `POST` | `/api/resolutions/requests/{requestId}/close` | `STAFF`, `ADMIN` | Closes resolved request (`CLOSED`). |
| `GET` | `/api/resolutions` | `STAFF`, `ADMIN` | Lists resolved requests. |
| `GET/POST/PUT/DELETE` | `/api/tasks/**`, `/api/workflow/tasks/**` | `STAFF`, `ADMIN` | Existing task and workflow endpoints preserved. |

### E. Notifications, Dashboards & Admin Settings

| Method | Path | Access | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/notifications/my` | Authenticated | Notifications belonging to the signed-in user (`NotificationDTO[]`). |
| `PATCH` | `/api/notifications/{id}/read` | Authenticated (Owner / Admin) | Marks a notification read (`read: true`, `isRead: true`). |
| `PATCH` | `/api/notifications/read-all` | Authenticated | Marks all notifications for signed-in user read. |
| `GET` | `/api/dashboard/stats` | `STAFF`, `ADMIN` | Aggregate request & task statistics. |
| `GET` | `/api/dashboard/users/{userId}` | Authenticated (Self / Admin) | Per-user notification summary. |
| `GET` | `/api/settings` | Authenticated | Returns persisted `SystemSettingsDTO`. |
| `PUT` | `/api/settings` | `ADMIN` | Updates `SystemSettingsDTO` (`universityName`, `supportEmail`, `defaultSlaHours`, notification toggles, maintenance banner). |

### F. AI Integration Endpoints (`/api/ai` on Spring Boot → FastAPI `:8000`)

| Spring Boot Endpoint | FastAPI Endpoint | Access | Request Body |
| :--- | :--- | :--- | :--- |
| `GET /api/ai/health` | `GET /health` | Authenticated | — |
| `POST /api/ai/analyze` | `POST /ai/analyze` | Authenticated | `{ "requestText", "title?", "departments?" }` |
| `POST /api/ai/triage` | `POST /ai/triage` | Authenticated | `{ "requestText", "title?", "departments?" }` |
| `POST /api/ai/risk-analysis` | `POST /ai/risk-analysis` | Authenticated | `{ "requestText", "title?", "category?", "priority?" }` |
