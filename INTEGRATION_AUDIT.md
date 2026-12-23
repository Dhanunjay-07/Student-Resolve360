# Resolve360 — Phase 0 Integration Audit (`INTEGRATION_AUDIT.md`)

> **Audit Scope:** Strictly read-only inspection of `Frontend/`, `Backend/resolve360-backend/`, `Backend/python-backend/ai-service/`, and Supabase/PostgreSQL configuration. No application source files were modified during Phase 0.

---

## 1. Executive Summary

| Layer | Technology Stack | Current Status | Overall Classification |
| :--- | :--- | :--- | :--- |
| **Frontend SPA** | React 19, Vite 8, Tailwind CSS v4, React Router v7, Axios 1.22 | Complete 17-page UI running in **100% local mock mode** (`isRemoteEnabled: false`) | **FRONTEND REQUIRED** |
| **Main Backend** | Java 21, Spring Boot 4.2.0, Spring Security (HS256 JWT), Spring Data JPA | 13 controllers, 8 JPA entities, JWT + RBAC implemented; missing DTOs & several frontend-required endpoints | **BACKEND REQUIRED** |
| **AI Microservice** | Python 3.12, FastAPI, Pydantic v2, `google-genai` SDK | `/health`, `/ai/analyze`, `/ai/triage`, `/ai/risk-analysis` implemented and wired to Spring Boot `AIServiceImpl` | **READY** (minor env/triage tweak) |
| **Database** | PostgreSQL / Supabase via JDBC + HikariCP | JPA entities & `application.properties` configured (`${DB_URL}`), **no active `.env` or running Supabase DB in workspace** | **JOINT / INFRA BLOCKER** |

---

## 2. Existing Architecture

1. **Frontend (`Frontend/`, Port `5173`)**:
   - Single-page React application managed by `AppRoutes.jsx` and guarded by `ProtectedRoute.jsx`.
   - State is held in memory via `AuthContext.jsx` (persisting `{ userId }` in `localStorage`/`sessionStorage` under `resolve360_demo_session`) and `AppDataContext.jsx`.
   - Five service adapters (`authService.js`, `requestService.js`, `departmentService.js`, `notificationService.js`, `userService.js`) import `apiClient.js`, but all have `isRemoteEnabled: false` and return static `src/data/mock*.js` fixtures.
2. **Spring Boot Core Backend (`Backend/resolve360-backend/`, Port `6789`)**:
   - Stateless JWT authentication (`JwtService.java`, `SecurityConfig.java`) with `BCryptPasswordEncoder` and optional initial admin seeding (`AdminBootstrapRunner.java`).
   - RestTemplate client (`RestTemplateConfig.java`: 5s connect / 30s read timeout) communicates with FastAPI at `${AI_SERVICE_URL:http://localhost:8000}`.
   - Connects to PostgreSQL/Supabase via `${DB_URL}`, `${DB_USERNAME}`, `${DB_PASSWORD}` (`spring.jpa.hibernate.ddl-auto=update`).
3. **Python FastAPI AI Microservice (`Backend/python-backend/ai-service/`, Port `8000`)**:
   - Clean layered layout (`core/config.py`, `schemas/ai_schema.py`, `services/gemini_service.py`, `routes/ai_routes.py`, `main.py`).
   - Already called by Spring Boot `AIServiceImpl.java` for `/health`, `/ai/analyze`, `/ai/triage`, and `/ai/risk-analysis`, with active department names supplied from `DepartmentRepository`.

---

## 3. Existing Feature Inventory

### Frontend Features (`Frontend/src/pages/`)
- **Auth:** `LoginPage.jsx` (email/password + 3 quick demo profiles), `ForgotPasswordPage.jsx` (reset request UI).
- **Student Module (6 pages):**
  - `StudentDashboardPage.jsx` — KPI summary, recent tickets, quick links.
  - `SubmitRequestPage.jsx` — Create ticket (`title`, `description`, `category`, optional `departmentId`, `priority`, `contactEmail`, `contactPhone`, `attachments[]`).
  - `MyRequestsPage.jsx` — Filterable/sortable student ticket list.
  - `StudentRequestDetailsPage.jsx` — Ticket details, attachments, official resolution summary, public comments thread, activity timeline.
  - `NotificationsPage.jsx` — Notification feed + mark-read / mark-all-read.
  - `StudentProfilePage.jsx` — View/edit student profile (`name`, `email`, `departmentName`, `program`, `yearOfStudy`, `phone`, `location`).
- **Staff Module (4 pages):**
  - `StaffDashboardPage.jsx` — Assigned/department workload & priority queues.
  - `StaffRequestManagementPage.jsx` — `MINE` vs. department queue tabs with filters.
  - `StaffRequestDetailsPage.jsx` — Status updates (`OPEN`, `IN_PROGRESS`, `PENDING`, `RESOLVED`), resolution summary enforcement, public replies vs. internal staff notes (`isInternal`), timeline.
  - `StaffProfilePage.jsx` — View/edit staff contact info & resolved metrics.
- **Admin Module (7 pages):**
  - `AdminDashboardPage.jsx` — System KPIs & charts (`AreaTrendChart`, `DonutChart`, `BarChart`).
  - `AdminRequestOverviewPage.jsx` — All requests, status/priority updates, detail modal.
  - `RequestRoutingPage.jsx` — `UNASSIGNED` vs. `ASSIGNED` tabs, assign department + staff.
  - `UserManagementPage.jsx` — Filter/search users, add/edit Student/Staff/Admin, activate/deactivate user.
  - `DepartmentManagementPage.jsx` — Create/edit departments (`code`, `name`, `description`, `email`, `location`, `slaHours`, `active`).
  - `ReportsAnalyticsPage.jsx` — Department/priority/status analytics + CSV export.
  - `AdminSettingsPage.jsx` — Admin profile + persistent system preferences (`universityName`, `supportEmail`, `defaultSlaHours`, alert toggles, maintenance banner).

### Backend Capabilities (`Backend/resolve360-backend/src/main/java/com/resolve360/`)
- **Auth (`AuthController`, `AuthServiceImpl`, `JwtService`):** Register (`ROLE_STUDENT` forced), Login, HS256 JWT (`userId`, `role`, `sub=email`, `exp=900s`).
- **Requests (`RequestController`, `RequestServiceImpl`):** CRUD `/api/requests`.
- **Routing (`RoutingController`, `RoutingServiceImpl`):** Assign department, assign staff (requires `staff.available == true` and matching department), auto-assign first available staff.
- **Tasks & Workflow (`TaskController`, `WorkflowController`):** Sub-task CRUD and dependency-checked transitions (`start`, `complete`, `block`, `can-proceed`).
- **Resolutions (`ResolutionController`, `ResolutionServiceImpl`):** `resolve`, `reopen`, `close`, list resolved requests.
- **Notifications (`NotificationController`, `NotificationServiceImpl`):** CRUD, `/users/{userId}`, `PATCH /{id}/read`.
- **Directories (`UserController`, `DepartmentController`, `StaffController`, `StudentController`):** Full CRUD.
- **Dashboards (`DashboardController`, `DashboardServiceImpl`):** Global stats & per-user notification dashboard.
- **AI & Triage (`AIController`, `TriageController`, `AIServiceImpl`):** Proxies to FastAPI `/health`, `/ai/analyze`, `/ai/triage`, `/ai/risk-analysis`.

---

## 4. Detailed Findings & Classification

### A. Infrastructure & Configuration

| ID | Finding | Classification | Details & Affected Files |
| :--- | :--- | :--- | :--- |
| INF-01 | **Port mismatch (`8080` vs `6789`)** | **FRONTEND REQUIRED** | `Frontend/.env.example` & `Frontend/src/api/apiClient.js` default to `http://localhost:8080`, while Spring Boot runs on `server.port=6789` (`application.properties`). |
| INF-02 | **Axios timeout too short for AI** | **FRONTEND REQUIRED** | `apiClient.js` has `timeout: 15000` (15s); `RestTemplateConfig.java` uses 30s (`gemini_timeout_seconds=20` in FastAPI). |
| INF-03 | **Missing `.env` files & active Supabase DB** | **JOINT CHANGE** | No `.env` exists in `Backend/resolve360-backend/`, `Backend/python-backend/ai-service/`, or `Frontend/`. Connected Supabase MCP projects (`Hackathon-Test`, `NECN-DEMO`) are `INACTIVE`. |
| INF-04 | **`Frontend/node_modules` not installed** | **FRONTEND REQUIRED** | `Frontend/node_modules` does not exist locally yet; `npm install` needed before Vite build/dev verification. |
| INF-05 | **Python AI Service dependencies & tests** | **READY** | `Backend/python-backend/ai-service/venv` is installed and 13 unit tests pass. `.env` needed for runtime unless OS env vars are set. |
| INF-06 | **CORS Configuration** | **READY** | `CorsConfig.java` allows `http://localhost:5173`, `Authorization`, `Content-Type`, and `GET, POST, PUT, PATCH, DELETE, OPTIONS`. `ai-service` `config.py` includes `http://localhost:6789` and `5173`. |

### B. Authentication & Security Compatibility

| ID | Finding | Classification | Details & Affected Files |
| :--- | :--- | :--- | :--- |
| SEC-01 | **Frontend lacks JWT bearer interceptor & 401 handling** | **FRONTEND REQUIRED** | `apiClient.js` interceptors are empty pass-throughs. `AuthContext.jsx` only stores `{ userId }` and never stores `accessToken` from `AuthResponseDTO` or handles `401` expiry (`900s`). |
| SEC-02 | **`/api/departments/**` is `ADMIN`-only** | **BACKEND REQUIRED** | `SecurityConfig.java` restricts `/api/departments/**` to `hasRole("ADMIN")`. Students (`SubmitRequestPage`) and Staff (`StaffRequestDetailsPage`) need `GET /api/departments` (active departments). |
| SEC-03 | **`/api/users/**` is `ADMIN`-only** | **BACKEND REQUIRED** | `SecurityConfig.java` restricts `/api/users/**` to `ADMIN`. Staff views display student contact info (`StaffRequestDetailsPage`), and users need a `/api/auth/me` or profile endpoint to read/update their own profile. |
| SEC-04 | **`/api/requests/**` & `/api/notifications/**` lack ownership checks** | **BACKEND REQUIRED** | `SecurityConfig.java` only requires `.authenticated()` for requests and notifications. `RequestController.getAllRequests()` returns all students' tickets; `NotificationController` allows any user to read/mark another user's notifications. |
| SEC-05 | **Registration does not create `Student` profile** | **BACKEND REQUIRED** | `AuthController.register()` saves `User` (`ROLE_STUDENT`), but never creates a linked `Student` row in `students`. `SupportRequest.student` is `nullable = false`, blocking newly registered students from submitting requests. |
| SEC-06 | **`JWT_SECRET` startup guard** | **READY** | `SecurityConfig.java` enforces valid URL-safe Base64 >= 32 bytes. Must be provided in `.env` / test config. |

### C. DTO, Schema & Enum Mismatches

| ID | Finding | Classification | Details & Affected Files |
| :--- | :--- | :--- | :--- |
| DTO-01 | **Raw JPA entities exposed on controllers** | **BACKEND REQUIRED** | `RequestController`, `DepartmentController`, `NotificationController`, `StaffController`, `StudentController`, `RoutingController`, `ResolutionController` serialize raw JPA entities (`SupportRequest` nests `Student -> User -> Staff -> Department`). |
| DTO-02 | **ID format & field-name mismatches** | **JOINT CHANGE** | Frontend expects string/display IDs (`REQ-2026-1048`), flat `studentId`, `departmentId`, `assignedStaffId`, `department.name`, `department.code`, `department.slaHours`, `department.location`, `department.email`, `notification.read`, `notification.requestId`, `user.active`, `user.jobTitle`. Backend uses numeric `Long id`, `departmentName`, `contactEmail`, `isRead`, `Staff.designation`, `Staff.available`, and has no `User.active` field or `Department.code`/`slaHours`/`location`. |
| DTO-03 | **SupportRequest status enum mismatch** | **JOINT CHANGE** | Frontend `constants.js`: `OPEN`, `IN_PROGRESS`, `PENDING`, `RESOLVED`. Backend `SupportRequest.Status`: `SUBMITTED`, `ANALYZING`, `ASSIGNED`, `IN_PROGRESS`, `WAITING`, `RESOLVED`, `CLOSED`, `ESCALATED`. Needs canonical mapping/compatibility layer so all existing UI filters, badges, and backend transitions work seamlessly. |
| DTO-04 | **AI response contract (`Spring Boot ↔ FastAPI`)** | **READY** | `AIServiceImpl.java` matches `ai-service` `/health`, `/ai/analyze`, `/ai/triage`, `/ai/risk-analysis` JSON schemas. |
| DTO-05 | **`TriageServiceImpl` calls `analyzeRequest` instead of `triageRequest`** | **MINOR CHANGE** | `TriageServiceImpl.java` delegates to `aiService.analyzeRequest(requestText)` instead of `aiService.triageRequest(...)`. |
| DTO-06 | **User creation DTO vs Admin User Management** | **JOINT CHANGE** | `UserRequestDTO` requires password/name/email/role, while Frontend `UserManagementPage` creates/edits users with `studentId`/`staffId`/`departmentId`/`jobTitle`/`active` without forcing admin to type a password on edit. |

### D. Missing Backend Functionality Required by Existing Frontend Features

| ID | Feature | Classification | Details |
| :--- | :--- | :--- | :--- |
| MIS-01 | **Request Comments (Public & Internal Notes)** | **BACKEND REQUIRED** | `StudentRequestDetailsPage` and `StaffRequestDetailsPage` support full comment threads with `isInternal` staff-only visibility. Backend has no `Comment` entity, repository, or `/api/requests/{id}/comments` endpoint. |
| MIS-02 | **Resolution Remarks Persistence** | **BACKEND REQUIRED** | `ResolutionServiceImpl.resolveRequest(requestId, remarks)` accepts `remarks` and ignores it; `SupportRequest` has no `resolutionNote`/`remarks` field. |
| MIS-03 | **Request History API & Automatic Audit Logging** | **BACKEND REQUIRED** | `RequestHistory` entity & repository exist, but no service writes history entries on create/route/status-change and no controller exposes `GET /api/requests/{id}/history`. |
| MIS-04 | **Attachments Storage & Metadata** | **BACKEND REQUIRED** | `SubmitRequestPage` and detail pages support file attachments (`name`, `size`, upload). Backend has no attachment entity/upload/download endpoint. |
| MIS-05 | **Admin Settings Persistence** | **BACKEND REQUIRED** | `AdminSettingsPage` manages `universityName`, `supportEmail`, `defaultSlaHours`, notification toggles, and `maintenanceBannerEnabled`/`Text`. No backend entity/controller exists. |
| MIS-06 | **Forgot Password Workflow** | **BACKEND REQUIRED** | `ForgotPasswordPage.jsx` submits an email reset request. No `/api/auth/forgot-password` (or reset) endpoint exists in `AuthController`. |
| MIS-07 | **Self-Service Profile Update & Sign Up** | **JOINT CHANGE** | `StudentProfilePage`, `StaffProfilePage`, and `AdminSettingsPage` allow updating the signed-in user's profile; backend needs `GET/PUT /api/auth/me` (or `/api/profile`). Frontend `LoginPage` does not yet expose a Register link to `/api/auth/register` (optional compatibility addition without altering existing layout). |
| MIS-08 | **Automatic Notifications on Request Lifecycle** | **BACKEND REQUIRED** | `RequestServiceImpl`, `RoutingServiceImpl`, and `ResolutionServiceImpl` do not create `Notification` rows when tickets are submitted, assigned, commented on, or resolved. |
| MIS-09 | **AI Triage Integration in Request Workflow & UI** | **JOINT CHANGE** | Spring Boot exposes `/api/ai/*` and `SupportRequest` has `aiSummary`, but `RequestServiceImpl` never invokes `AIService` and Frontend `SubmitRequestPage` / `RequestRoutingPage` do not call `/api/ai/analyze` or `/api/ai/risk-analysis`. |

---

## 5. Integration Risks

1. **Database Reachability & Schema Migration Risk:** Currently using `hibernate.ddl-auto=update` without Flyway migrations and without a live Supabase connection string verified locally. Any schema changes must remain non-destructive (`CREATE TABLE IF NOT EXISTS` / nullable or defaulted columns).
2. **Breaking Existing Backend Tests:** `AuthSecurityIntegrationTest`, `AdminBootstrapRunnerTest`, and `AIServiceImplTest` must stay green. `Resolve360BackendApplicationTests` uses `@SpringBootTest` without mocking repositories/datasource, so Maven test runs require either a valid test datasource (H2 in test scope or active PostgreSQL) and `JWT_SECRET`.
3. **Preserving Frontend Visuals & Demo Fallback:** Removing `mock*.js` or changing UI components risks breaking the existing design. Backend DTOs and Frontend service adapters should normalize payloads cleanly while leaving UI components intact.
4. **Data Privacy & RBAC Leaks:** Exposing `User` or `SupportRequest` list endpoints directly to `STUDENT` role without server-side filtering would violate ownership boundaries.

---

## 6. File-Level Ownership & Required Changes Map

### Backend (`Backend/resolve360-backend/`)
- **Config & Security:** `SecurityConfig.java`, `application.properties` (and `application-test.properties` / test datasource config if needed), `.env.example` (new).
- **Entities (Additions/Extensions):** `User.java` (`active` flag), `Department.java` (`code`, `slaHours`, `location`), `SupportRequest.java` (`ticketCode`, `resolutionNote`, `contactEmail`, `contactPhone`, `riskLevel`, `escalationRequired`), new `RequestComment.java`, `RequestAttachment.java`, `SystemSettings.java`, `PasswordResetRequest.java` (or token).
- **DTOs & Mappers:** `SupportRequestCreateDTO`, `SupportRequestResponseDTO`, `DepartmentRequestDTO`/`ResponseDTO`, `NotificationResponseDTO`, `RequestCommentDTO`, `RequestHistoryDTO`, `UserProfileDTO`, `AdminSettingsDTO`, `StaffCreateDTO`, etc.
- **Controllers & Services:** Align `AuthController`/`AuthServiceImpl`, `UserController`/`UserServiceImpl`, `DepartmentController`, `RequestController`/`RequestServiceImpl`, `RoutingController`/`RoutingServiceImpl`, `ResolutionController`/`ResolutionServiceImpl`, `NotificationController`, `TriageServiceImpl`, plus new `SystemSettingsController` & comment/history/attachment endpoints.

### Python AI Service (`Backend/python-backend/ai-service/`)
- **Status:** Core endpoints and tests complete; add `.env` configuration template alignment if needed and verify live Spring Boot ↔ FastAPI calls.

### Frontend (`Frontend/`)
- **API & Services:** `src/api/apiClient.js`, `src/services/authService.js`, `src/services/requestService.js`, `src/services/departmentService.js`, `src/services/notificationService.js`, `src/services/userService.js`, plus new `src/services/aiService.js` / `settingsService.js`.
- **Contexts:** `src/context/AuthContext.jsx`, `src/context/AppDataContext.jsx`.
- **Pages (Minimal integration wiring only — zero UI redesign):** `LoginPage.jsx`, `ForgotPasswordPage.jsx`, `SubmitRequestPage.jsx`, `StudentRequestDetailsPage.jsx`, `StaffRequestDetailsPage.jsx`, `RequestRoutingPage.jsx`, `AdminRequestOverviewPage.jsx`, `UserManagementPage.jsx`, `DepartmentManagementPage.jsx`, `AdminSettingsPage.jsx`, `StudentProfilePage.jsx`, `StaffProfilePage.jsx`.
