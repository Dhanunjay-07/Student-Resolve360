# Resolve360 — Supabase Connection & Verification Report (`SUPABASE_CONNECTION_REPORT.md`)

**Project Reference:** `dunlezftaelmngrqpgpx`  
**Project URL:** `https://dunlezftaelmngrqpgpx.supabase.co`  
**Verification Verdict:** **FULLY CONNECTED AND VERIFIED**

---

## 1. Live Database Connectivity & Hibernate Validation

| Check | Observed Live Output | Status |
| :--- | :--- | :---: |
| Direct Host DNS & TCP (`db.dunlezftaelmngrqpgpx.supabase.co:5432`) | IPv6 `AAAA` resolved and `TcpTestSucceeded=True` | PASS |
| Session Pooler TCP (`aws-0/aws-1-ap-south-1.pooler.supabase.com:5432`) | IPv4 resolved and `TcpTestSucceeded=True` | PASS |
| Direct JDBC Probe (`postgresql-42.7.14.jar`, `sslmode=require`) | `PostgreSQL 17.12 on aarch64-unknown-linux-gnu`, `postgres` DB, `public` schema, `rolbypassrls: true` | PASS |
| Schema Migration (`resolve360_schema_alignment.sql`) | `SCHEMA_APPLY_STATUS=SUCCESS`; 12 tables, all FKs/PKs/uniques, 14 indexes, RLS enabled | PASS |
| HikariCP Live Pool Initialization | `HikariPool-1 - Added connection org.postgresql.jdbc.PgConnection` | PASS |
| Hibernate `ddl-auto=validate` on Startup | `Started Resolve360BackendApplication in 13.121 seconds` (0 validation errors) | PASS |
| Bootstrapped Initial Data | `AdminBootstrapRunner` provisioned `victoria.sterling@northbridge.edu` (`ADMIN`); `SystemSettingsService` initialized singleton row (`id=1`) | PASS |
| OpenAPI Contract Verification (`GET /v3/api-docs`) | HTTP `200`, 52 mapped REST endpoint paths loaded | PASS |
| CORS Bridge (`Origin: http://localhost:5173` -> `:6789`) | HTTP `200`, `Access-Control-Allow-Origin: http://localhost:5173` | PASS |

---

## 2. Live End-to-End Persistence & Workflow Results (Supabase + Live Gemini)

Executed against live Spring Boot (`http://127.0.0.1:6789`) connected to Supabase PostgreSQL 17.12 and live FastAPI (`http://127.0.0.1:8000`) connected to Google Gemini:

| Workflow Tested | Verification Result | Persistence Confirmed in Supabase |
| :--- | :--- | :---: |
| Security Gate (Unauthenticated & Invalid JWT) | `GET /api/requests` rejected with HTTP `401` in both cases | N/A (Auth filter) |
| Public Settings Endpoint | `GET /api/settings/public` returned HTTP `200` (`Northbridge University`) | `system_settings` (`1` row) |
| Admin Login & Dashboard | `ADMIN` login returned JWT; `GET /api/dashboard/stats` returned HTTP `200` | `users` (`ADMIN` bootstrapped) |
| Admin Settings Round-Trip | `PUT /api/settings` updated `defaultSlaHours` (`24` -> `36`) and restored `24` cleanly | `system_settings` persisted |
| Department & Staff Provisioning | Created test Department (`id=3`) & Staff (`userId=6`, `staffProfileId=3`) via `POST /api/departments` and `POST /api/users` | `departments=1`, `staff=1` |
| Staff RBAC Enforcement | Staff login succeeded (`role=STAFF`); `GET /api/users` denied with HTTP `403` | N/A (Security rule) |
| Student Registration & Re-Login | Registered Student 1 & Student 2 via `POST /api/auth/register`; re-logged in and checked `GET /api/auth/me` | `users`, `students=2` |
| Live FastAPI + Gemini Triage (`POST /api/ai/analyze`, `/api/triage`) | Direct `/health` (`gemini_configured: true`); Spring `/api/ai/analyze` returned `category=EXAMINATION`, `priority=CRITICAL`, `risk=HIGH`; `/api/triage` returned HTTP `200` | Live Gemini API |
| Ticket Creation + AI Enrichment | `POST /api/requests` (`runAiTriage=true`) persisted `id=1`, `ticketCode=REQ-2026-0001`, `status=OPEN`, `riskLevel=CRITICAL`, `aiSummary` populated | `support_requests=1` |
| Persistence Across Logout/Login | Fresh `POST /api/auth/login` + `GET /api/requests/1` returned persisted ticket | Confirmed from DB |
| Cross-Student Isolation | Student 2 `GET /api/requests/1` denied with HTTP `403` | Confirmed |
| Admin Routing (`PUT /api/routing/requests/1/assign`) | Assigned Department & Staff to ticket `id=1` | `support_requests` updated |
| Staff Lifecycle (`IN_PROGRESS`, Comments, Attachment, `RESOLVED`) | Status update (`PATCH`), public + internal comments (`POST`), multipart upload & download (`57` bytes), and `POST /api/resolutions/requests/1/resolve` all succeeded | `request_comments=2`, `request_attachments=1` |
| Student Post-Resolution Visibility | Student saw `RESOLVED`, `resolutionNote`, and public comment; internal staff note was stripped | Verified on `GET /api/requests/1` |
| Request History Timeline & Notifications | `GET /api/requests/1/history` returned `6` entries; `GET /api/notifications/my` returned `4` items (`6` total DB rows); `PATCH /api/notifications/read-all` succeeded | `request_history=6`, `notifications=6` |
| Forgot-Password Workflow | `POST /api/auth/forgot-password` returned HTTP `200` | `password_reset_requests=1` |
| Post-Test Clean Teardown | Removed only isolated `@resolve360-e2e.test` / `E2E Verification Dept` test records (`24` DB rows + `1` test upload file); left schema, `1` Admin user, and `1` `system_settings` row clean | Clean final DB state |

---

## 3. Clear Distinction of Test Environments & Scopes

To ensure transparent verification, automated and live test runs are separated strictly by environment:

| Suite / Command | Database Used | AI Service / Mock State | Result |
| :--- | :--- | :--- | :--- |
| `mvn.cmd clean package` (`Backend/resolve360-backend`) | **H2 in-memory PostgreSQL-compatibility mode** (`src/test/resources/application.properties`) | Mocked `AIService` / MockMvc unit & integration suite | **17 / 17 PASSED** (0 failures, 0 errors, 0 skipped) |
| `pytest Backend/python-backend/ai-service -v` | N/A | Mocked `google-genai` client validating schemas & error codes | **18 / 18 PASSED** (0 failures, 0 skipped) |
| `npm --prefix Frontend test` | N/A | Unit tests for frontend DTO normalizers (`services.test.mjs`) | **4 / 4 PASSED** (0 failures, 0 skipped) |
| `npm --prefix Frontend run build` & Vite `:5173` bridge | Connected target configured to `:6789` via `Frontend/.env` | Live Vite `2335` modules built (`2.45s`), dev server `200`, live Spring CORS `200` | **PASSED** |
| `StartVerifyStartup.ps1` + `RunFullLiveE2E.ps1` | **Live Supabase PostgreSQL 17.12** (`db.dunlezftaelmngrqpgpx.supabase.co:5432`) | **Live FastAPI + Live Google Gemini API** (`gemini_configured=true`) | **ALL LIVE CHECKS PASSED** (`ddl-auto=validate` + 24 DB row E2E lifecycle) |

---

## 4. Documented Limitations & Operational Notes

1. **Upstream Gemini Demand Spikes (`503 UNAVAILABLE`):** During initial testing, `gemini-3.5-flash-lite` transiently returned upstream `503 UNAVAILABLE` due to temporary model capacity spikes before succeeding on subsequent runs. FastAPI maps this cleanly to structured `503 AI_SERVICE_UNAVAILABLE` without exposing keys or stack traces, and Spring Boot preserves ticket creation if AI triage fails.
2. **Direct Supabase IPv6 Requirement:** `db.dunlezftaelmngrqpgpx.supabase.co` resolves to IPv6 only. This local workstation has working IPv6 connectivity; IPv4-only environments should use the Session Pooler JDBC URL (`aws-0-ap-south-1.pooler.supabase.com:5432`, user `postgres.dunlezftaelmngrqpgpx`).
3. **Host Maven Wrapper (`mvnw.cmd` 3.10.2) Bug:** Local `mvnw.cmd` throws an SLF4J NPE in `MavenCli`; using cached Maven `3.9.6` (`mvn.cmd`) outside the sandbox avoids this and resolves all dependencies cleanly.
4. **Local Attachment Storage:** `request_attachments` metadata is stored in Supabase PostgreSQL while binary files are stored under `ATTACHMENTS_DIR` (`./uploads/attachments`) on the Spring Boot host filesystem. Single-instance/local deployment works directly; multi-instance horizontal scaling would require migrating binary blobs to shared object storage (e.g., Supabase Storage / S3).
