# Resolve360 — Integration Changelog (`INTEGRATION_CHANGELOG.md`)

Complete record of all files added or modified during the Frontend–Backend–AI–Database integration. No existing pages, components, business rules, or controllers were deleted.

---

## 1. Documentation Deliverables (Added)

| File | Purpose |
| :--- | :--- |
| `INTEGRATION_AUDIT.md` | Phase 0 read-only discovery and classified gap analysis across Frontend, Spring Boot, FastAPI, and Supabase/PostgreSQL. |
| `API_CONTRACT.md` | Phase 1 unified REST, JWT, enum, and DTO contract across ports `5173`, `6789`, and `8000`. |
| `INTEGRATION_CHANGELOG.md` | Complete inventory of added and modified files with rationale. |
| `INTEGRATION_TEST_REPORT.md` | Verified test execution matrix, actual outputs, and environment limitations. |
| `MERGE_READINESS_REPORT.md` | Final assessment across all subsystems and explicit merge verdict. |

---

## 2. Spring Boot Backend (`Backend/resolve360-backend/`)

### Added Files

| File | Reason |
| :--- | :--- |
| `Backend/resolve360-backend/.env.example` | Documents required `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `BOOTSTRAP_ADMIN_*`, `CORS_ALLOWED_ORIGINS`, `AI_SERVICE_URL`, and `ATTACHMENTS_DIR` without committing secrets. |
| `Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql` | Non-destructive (`CREATE TABLE IF NOT EXISTS` / `ADD COLUMN IF NOT EXISTS`) PostgreSQL/Supabase migration script. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/config/GlobalExceptionHandler.java` | Maps `ResponseStatusException`, `IllegalArgumentException`, and `RuntimeException` into consistent JSON error payloads (`400`/`404`/`409`). |
| `Backend/resolve360-backend/src/main/java/com/resolve360/security/CurrentUserService.java` | Resolves the authenticated `User` from JWT claims (`userId`/`sub`) for ownership enforcement. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/RequestComment.java` | Persists public replies and `isInternal` staff notes per support request. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/RequestAttachment.java` | Persists attachment metadata (`fileName`, `storedFileName`, `contentType`, `sizeBytes`, `sizeLabel`). |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/SystemSettings.java` | Persists singleton platform configuration (`universityName`, `supportEmail`, `defaultSlaHours`, alert toggles, maintenance banner). |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/PasswordResetRequest.java` | Persists forgot-password reset request tokens in `password_reset_requests`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/RequestCommentRepository.java` | JPA repository for chronologically ordered request comments. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/RequestAttachmentRepository.java` | JPA repository for request attachment metadata and scoped download lookup. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/SystemSettingsRepository.java` | JPA repository for singleton `SystemSettings`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/PasswordResetRequestRepository.java` | JPA repository for password reset request records. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/RequestCommentDTO.java` | Response DTO for request comments. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/RequestCommentCreateDTO.java` | Request DTO for adding comments/internal notes. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/RequestHistoryDTO.java` | Response DTO for request audit timeline entries. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/RequestAttachmentDTO.java` | Response DTO for request attachments. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/RequestPriorityUpdateDTO.java` | Request DTO for updating ticket priority. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/SystemSettingsDTO.java` | DTO for reading and updating admin platform settings. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/ForgotPasswordRequestDTO.java` | Request DTO for `/api/auth/forgot-password`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/SupportRequestMapper.java` | Maps `SupportRequest` entities to flat, frontend-compatible `SupportRequestResponseDTO` (including status mapping and student internal-note filtering). |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/RequestActivityService.java` | Shared helper recording `RequestHistory` entries and `Notification` alerts across ticket lifecycle actions. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/SystemSettingsService.java` | Manages default initialization and updates for `SystemSettings`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/controller/SystemSettingsController.java` | Exposes `GET /api/settings`, `GET /api/settings/public`, and `PUT /api/settings`. |
| `Backend/resolve360-backend/src/test/resources/application.properties` | Configures H2 PostgreSQL compatibility mode and test JWT secret so `@SpringBootTest` suites run deterministically offline. |
| `Backend/resolve360-backend/src/test/java/com/resolve360/Resolve360WorkflowIntegrationTest.java` | End-to-end MockMvc + JPA integration test covering registration, profiles, departments, requests, AI fallback, attachments, comments, routing, resolution, notifications, and settings. |

### Modified Files

| File | Reason |
| :--- | :--- |
| `Backend/resolve360-backend/pom.xml` | Added `com.h2database:h2` in `<scope>test</scope>` for offline `@SpringBootTest` integration testing. |
| `Backend/resolve360-backend/src/main/resources/application.properties` | Added `app.attachments.storage-dir=${ATTACHMENTS_DIR:./uploads/attachments}`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/config/SecurityConfig.java` | Allowed `GET /api/departments/**` for `STUDENT/STAFF/ADMIN`, `GET /api/staff/**` for `STAFF/ADMIN`, `PUT /api/settings/**` for `ADMIN`, and public `/api/auth/login`, `/api/auth/register`, `/api/auth/forgot-password`, `/api/settings/public`, while keeping `/api/users/**` `ADMIN`-only. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/User.java` | Added `active` status flag with `@PrePersist` default `true`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/Student.java` | Added `yearOfStudy` and `location` profile fields. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/Staff.java` | Added `office` field. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/Department.java` | Added `code`, `location`, and `slaHours` (default `24`). |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/SupportRequest.java` | Added `ticketCode`, `aiSuggestedDepartment`, `aiReason`, `riskLevel`, `escalationRequired`, `contactEmail`, `contactPhone`, and `resolutionNote`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/model/RequestHistory.java` | Added `title` and `description` columns for timeline rendering. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/UserRepository.java` | Added `findByRole(User.Role)`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/SupportRequestRepository.java` | Added `findByTicketCode`, `findByStudentUserIdOrderByCreatedAtDesc`, `findByStaffId`, `findByDepartmentIdOrStaffIdOrderByCreatedAtDesc`, `findAllByOrderByCreatedAtDesc`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/NotificationRepository.java` | Added `findByUserIdOrderByCreatedAtDesc`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/RequestHistoryRepository.java` | Added `findBySupportRequestIdOrderByUpdatedAtAsc`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/*.java` (`UserRequestDTO`, `UserResponseDTO`, `RegisterRequestDTO`, `DepartmentRequestDTO`, `DepartmentResponseDTO`, `NotificationResponseDTO`, `SupportRequestDTO`, `SupportRequestResponseDTO`, `RequestStatusUpdateDTO`) | Extended DTOs with compatibility aliases (`name`/`departmentName`, `email`/`contactEmail`, `read`/`isRead`, `assignedStaffId`, `ticketCode`, `resolutionNote`, profile fields) while preserving existing constructors. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/AuthService.java` & `AuthServiceImpl.java` & `controller/AuthController.java` | Auto-creates `Student` profile on registration, enforces `active` check on login, added `/api/auth/me` (`GET`/`PUT`) and `/api/auth/forgot-password`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/UserService.java` & `UserServiceImpl.java` & `controller/UserController.java` | Transactional `User` + `Student`/`Staff` profile management, `PATCH /api/users/{id}/status`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/DepartmentService.java` & `DepartmentServiceImpl.java` & `controller/DepartmentController.java` | DTO mapping for `Department` CRUD. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/RequestService.java` & `RequestServiceImpl.java` & `controller/RequestController.java` | Role-scoped visibility, safe AI enrichment on creation, status/priority updates, comments, history, and path-validated attachment upload/download. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/RoutingService.java` & `RoutingServiceImpl.java` & `controller/RoutingController.java` | Added `PUT /api/routing/requests/{requestId}/assign`, resolves `Staff.id` or `User.id`, logs history and sends notifications. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/ResolutionServiceImpl.java` & `controller/ResolutionController.java` | Persists `resolutionNote` on resolve, records history, notifies student, returns `SupportRequestResponseDTO`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/NotificationService.java` & `NotificationServiceImpl.java` & `controller/NotificationController.java` | Added `/api/notifications/my`, `/api/notifications/read-all`, and ownership enforcement. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/controller/StaffController.java` | Added `GET /api/staff/directory` returning `StaffResponseDTO[]`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/controller/DashboardController.java` | Added ownership verification on `/api/dashboard/users/{userId}`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/TriageServiceImpl.java` | Fixed `triageRequest` to call `aiService.triageRequest(...)` instead of `analyzeRequest(...)`. |

---

## 3. Frontend (`Frontend/`)

### Added Files

| File | Reason |
| :--- | :--- |
| `Frontend/src/services/normalizers.js` | Pure payload normalizers (`normalizeUser`, `normalizeDepartment`, `normalizeRequest`, `normalizeNotification`) aligning Spring Boot DTOs with Frontend IDs and status conventions. |
| `Frontend/src/services/aiService.js` | Axios adapter for `/api/ai/analyze`, `/api/ai/triage`, `/api/ai/risk-analysis`. |
| `Frontend/src/services/settingsService.js` | Axios adapter for `/api/settings` and `/api/settings/public`. |
| `Frontend/tests/services.test.mjs` | Node built-in unit tests verifying service payload normalizers. |

### Modified Files

| File | Reason |
| :--- | :--- |
| `Frontend/.env.example` | Updated `VITE_API_BASE_URL=http://localhost:6789` and added `VITE_USE_MOCK=false`. |
| `Frontend/package.json` & `Frontend/package-lock.json` | Installed `node_modules` dependencies and added `"test": "node --test tests/*.test.mjs"` script. |
| `Frontend/src/api/apiClient.js` | Configured port `6789` default, `35000ms` timeout, JWT `Authorization: Bearer` request interceptor, `401` session clearing event, and `extractApiError`. |
| `Frontend/src/services/authService.js`, `requestService.js`, `departmentService.js`, `notificationService.js`, `userService.js` | Wired live REST API calls via `apiClient` while preserving explicit `VITE_USE_MOCK=true` fallback. |
| `Frontend/src/context/AppDataContext.jsx` & `AuthContext.jsx` | Replaced mock-only state mutations with backend-persisted async calls, JWT session hydration/validation, and real-data synchronization on login. |
| `Frontend/src/pages/auth/LoginPage.jsx` & `ForgotPasswordPage.jsx` | Wired `loginWithForm`, added optional student account registration mode (`POST /api/auth/register`), wired `/api/auth/forgot-password`, and hid demo-only cards when `isMockMode === false`. |
| `Frontend/src/pages/student/SubmitRequestPage.jsx` & `StudentRequestDetailsPage.jsx` & `StudentProfilePage.jsx` | Wired async submission with multipart attachment uploads, optional **AI Suggest** button (`/api/ai/analyze`), attachment downloads, comments, and profile persistence. |
| `Frontend/src/pages/staff/StaffRequestDetailsPage.jsx` & `StaffProfilePage.jsx` | Wired async status/resolution/comment persistence, attachment downloads, student metadata fallback, and profile updates. |
| `Frontend/src/pages/admin/RequestRoutingPage.jsx`, `AdminRequestOverviewPage.jsx`, `UserManagementPage.jsx`, `DepartmentManagementPage.jsx`, `AdminSettingsPage.jsx` | Wired async mutations with `try/catch` error toast reporting instead of optimistic fake success. |

---

## 4. Supabase PostgreSQL Setup & Live Connection Alignment

### Updated Tracked Files

| File | Reason |
| :--- | :--- |
| `Backend/resolve360-backend/src/main/resources/application.properties` | Added `${SPRING_DATASOURCE_URL:${DB_URL:}}`, `${SPRING_DATASOURCE_USERNAME:${DB_USERNAME:}}`, `${SPRING_DATASOURCE_PASSWORD:${DB_PASSWORD:}}`, and `spring.jpa.hibernate.ddl-auto=${SPRING_JPA_HIBERNATE_DDL_AUTO:${DB_DDL_AUTO:validate}}` support while preserving Hikari pool caps (`maximum-pool-size=4`, `minimum-idle=1`) and Supabase-friendly defaults. |
| `Backend/resolve360-backend/.env.example` | Updated template placeholders with `SPRING_JPA_HIBERNATE_DDL_AUTO=validate` and direct vs. Session Pooler documentation comments (no real credentials). |
| `Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql` | Expanded into a complete idempotent PostgreSQL DDL script creating all 12 tables (`users`, `departments`, `students`, `staff`, `support_requests`, `tasks`, `notifications`, `request_history`, `request_comments`, `request_attachments`, `system_settings`, `password_reset_requests`), additive `ALTER TABLE` guards, 14 indexes, and `ENABLE ROW LEVEL SECURITY` on all 12 tables. |

### Added Supabase Documentation Deliverables

| File | Purpose |
| :--- | :--- |
| `SUPABASE_SETUP.md` | Environment setup, Direct IPv6 vs. Session Pooler IPv4 JDBC configuration, schema instructions, local startup, and troubleshooting without secrets. |
| `SUPABASE_SCHEMA_REPORT.md` | Live `information_schema` and `pg_indexes` inventory of all 12 Supabase PostgreSQL 17.12 tables, constraints, indexes, and RLS verification. |
| `SUPABASE_CONNECTION_REPORT.md` | Live JDBC, Hibernate `ddl-auto=validate`, CORS, Spring Boot + FastAPI + Gemini + Supabase E2E verification evidence, explicit H2 vs. live test breakdown, and final verdict. |

### Local Untracked `.env` Files Created (Git-Ignored)
- `Backend/resolve360-backend/.env` — Supabase JDBC credentials, generated JWT secret, bootstrap admin credentials, CORS origins, and local AI/attachment paths (verified ignored via `git status --ignored`).
- `Frontend/.env` — `VITE_API_BASE_URL=http://localhost:6789` and `VITE_USE_MOCK=false` (verified ignored via `git status --ignored`).

---

## 5. Security Hardening Phase (Post-Supabase Audit Fixes)

### Added Backend Security Files

| File | Reason |
| :--- | :--- |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/StudentResponseDTO.java` | Non-entity response DTO for `/api/students/**` excluding password hashes. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/dto/ResetPasswordRequestDTO.java` | Request DTO (`token`, `newPassword`) for `POST /api/auth/reset-password`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/security/PasswordResetRateLimiter.java` | Sliding-window per-email and per-IP rate limiter for password reset endpoints (`429 Too Many Requests`). |
| `Backend/resolve360-backend/src/test/java/com/resolve360/security/SecurityHardeningIntegrationTest.java` | Comprehensive security integration suite verifying Student IDOR protection, Admin-only `/api/settings`, Resolution cross-department isolation, password reset rate limits + SHA-256 hashing + single-use tokens, attachment MIME/`nosniff`, and inactive JWT lockout. |
| `SECURITY_REVIEW.md` | Complete security audit report with before/after issue resolution matrix, verified evidence, Supabase Storage evaluation, and manual credential rotation checklist. |

### Modified Files (Security Hardening)

| File | Reason |
| :--- | :--- |
| `Backend/resolve360-backend/src/main/java/com/resolve360/config/SecurityConfig.java` | Restricted `/api/settings/**` (`GET` & `PUT`) to `ADMIN` (keeping `/api/settings/public` `permitAll()`) and permitted `POST /api/auth/reset-password`. |
| `Frontend/src/context/AppDataContext.jsx` | Switched non-admin roles (`STUDENT` / `STAFF`) from `/api/settings` to `/api/settings/public` during workspace sync. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/StudentService.java`, `StudentServiceImpl.java`, `controller/StudentController.java` | Enforced service-layer self-ownership & `ADMIN`-only create/delete across `/api/students/**`, returning `StudentResponseDTO`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/RequestService.java`, `ResolutionService.java`, `ResolutionServiceImpl.java`, `controller/ResolutionController.java` | Enforced queue/department ownership via `RequestService.assertCanAccessRequest` across resolve, reopen, close, and `GET /api/resolutions`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/repository/PasswordResetRequestRepository.java`, `service/AuthService.java`, `AuthServiceImpl.java`, `controller/AuthController.java` | Enforced rate-limiting, `SecureRandom` tokens stored as 64-char SHA-256 hashes, single-use & expiry validation, and `POST /api/auth/reset-password` using `HttpServletRequest.getRemoteAddr()`. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/service/RequestServiceImpl.java` & `controller/RequestController.java` | Enforced strict attachment MIME & file-extension allowlist, safe basename sanitization prior to `Path` resolution, `X-Content-Type-Options: nosniff`, and safe `ContentDisposition` headers. |
| `Backend/resolve360-backend/src/main/java/com/resolve360/security/CurrentUserService.java`, `config/GlobalExceptionHandler.java`, `service/AIServiceImpl.java` | Rejected deactivated users (`active=false`) on existing JWTs (`401`), added SQL/DataAccess/generic exception masking, and removed internal AI URL from client error messages. |
| `Backend/resolve360-backend/src/test/java/com/resolve360/security/AuthSecurityIntegrationTest.java` | Updated mocked `UserRepository` / `StudentService` setup to supply persisted `active=true` user and `getVisibleStudents` stub for `CurrentUserService`. |
| `PRE_MERGE_REVIEW.md` | Updated verdict, security hardening status, live Supabase metrics, and test summary (`22/22` Maven tests). |
