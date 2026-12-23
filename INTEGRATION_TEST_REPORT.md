# Resolve360 — Integration Test Report (`INTEGRATION_TEST_REPORT.md`)

All tests listed below were executed after the final code edits. No failing tests were skipped or suppressed.

---

## 1. Summary Matrix

| Suite | Command | Passed | Failed | Skipped | Status |
| :--- | :--- | :---: | :---: | :---: | :---: |
| **Spring Boot Backend (`mvn clean test`)** | `mvn.cmd -f Backend\resolve360-backend\pom.xml clean test` | 17 | 0 | 0 | **PASS** |
| **Python AI Microservice (`pytest`)** | `.\venv\Scripts\python.exe -m pytest -v` | 18 | 0 | 0 | **PASS** |
| **Live FastAPI + Gemini Probe** | `uvicorn app.main:app --port 8000` + HTTP calls | 2 | 0 | 0 | **PASS** |
| **Frontend Service Unit Tests (`npm test`)** | `npm test` (`node --test tests/*.test.mjs`) | 4 | 0 | 0 | **PASS** |
| **Frontend Production Build (`npm run build`)** | `npm run build` (`vite build`) | 1 | 0 | 0 | **PASS** |

---

## 2. Detailed Test Results

### A. Spring Boot Backend (`Backend/resolve360-backend/`, 17 / 17 Passed)
Executed via Apache Maven `3.9.6` (`mvnw.cmd` in the repository failed to initialize `apache-maven-3.10.2` due to a pre-existing wrapper logging NPE in this environment). All tests ran against H2 `2.5.252` in PostgreSQL compatibility mode (`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=YEAR,USER,VALUE`).

- **`AdminBootstrapRunnerTest` (3/3 passed):**
  - Provisions initial `ADMIN` when configured and none exists.
  - Skips when an `ADMIN` already exists.
  - Skips when bootstrap credentials are blank.
- **`Resolve360BackendApplicationTests` (1/1 passed):**
  - Full Spring Boot context loads cleanly with JPA, Security, OpenAPI, and controllers.
- **`Resolve360WorkflowIntegrationTest` (2/2 passed):**
  - `fullEndToEndStudentRoutingStaffResolutionWorkflow`: Verifies Admin user & department creation, `PUT /api/settings`, student registration + automatic `Student` profile persistence + JWT issuance, `/api/auth/me` update, student reading `/api/departments`, request creation with AI triage metadata, multipart attachment upload & download, cross-student `403 Forbidden` isolation, admin department+staff routing via `User.id`, staff internal vs. public comments (internal hidden from student), resolution with `resolutionNote` persistence, student notifications (`my`, `read`, `read-all`), chronological `RequestHistory`, and `/api/auth/forgot-password` persistence.
  - `requestCreationSucceedsGracefullyWhenAiServiceFails`: Verifies ticket creation still returns `201 Created` when `AIService` throws an exception.
- **`AuthSecurityIntegrationTest` (7/7 passed):**
  - Public registration forces `STUDENT` role and BCrypt-hashes password.
  - Login validates credentials and rejects bad passwords (`401`).
  - Admin accesses `/api/users` and creates `ADMIN`/`STAFF` accounts.
  - Student accesses `/api/students` and receives `403 Forbidden` on `/api/users` and `/api/dashboard/stats`.
  - Staff accesses `/api/dashboard/stats` and receives `403 Forbidden` on `/api/users`.
  - Missing, invalid, or forged JWT tokens return `401 Unauthorized`.
  - OpenAPI `/v3/api-docs` and `/swagger-ui/index.html` security definitions remain valid.
- **`JwtServiceTest` (1/1 passed):**
  - Token generation and claim validation.
- **`AIServiceImplTest` (3/3 passed):**
  - Verifies `RestTemplate` contract against `/health`, `/ai/analyze`, `/ai/triage`, `/ai/risk-analysis`, department injection, and error translation.

### B. Python FastAPI AI Microservice (`Backend/python-backend/ai-service/`, 18 / 18 Passed)
- `test_ai_service.py` (18/18 passed): Covers `/health` secret safety, `/ai/analyze` Spring Boot contract, enum normalization, strict department enforcement & rejection of unlisted departments, `/ai/triage`, `/ai/risk-analysis`, `422` validation rejections, `503` unconfigured key / invalid key, `502` unsupported model / malformed JSON / invalid enum, `429` rate limit, `503` upstream unavailable, `504` timeout, and log/response secret redaction.
- **Live Server & Gemini Probe:** Booted `uvicorn app.main:app --host 127.0.0.1 --port 8000` with environment `GEMINI_API_KEY`:
  - `GET /health` → `200 OK` (`{"status": "ok", "gemini_configured": true}`)
  - `POST /ai/analyze` (`"I cannot access my examination hall ticket."`) → `200 OK` (`category: "EXAMINATION"`, `priority: "HIGH"`, `urgency: "HIGH"`, `risk_level: "HIGH"`, `escalation_required: true`).

### C. Frontend (`Frontend/`, 4 / 4 Unit Tests + Production Build Passed)
- `npm test` (`tests/services.test.mjs`, 4/4 passed): Verifies `normalizeUser`, `normalizeDepartment`, `normalizeRequest`, and `normalizeNotification` conversions between Spring Boot DTOs and React state/router expectations.
- `npm run build`: Vite `8.4.2` compiled 2,334 modules cleanly into `Frontend/dist/` in `2.31s`.

---

## 3. Unverified Areas & Blockers

1. **Live Supabase PostgreSQL Database Connection:** Not executed because no active Resolve360 Supabase project or `.env` database credentials exist in the local environment (`Hackathon-Test` and `NECN-DEMO` in the connected Supabase workspace are both `INACTIVE`). Persistence and schema generation were verified against H2 in PostgreSQL compatibility mode, and a safe non-destructive SQL script ([resolve360_schema_alignment.sql](file:///c:/Users/PREETHAM/OneDrive/ドキュメント/Desktop/Service-Now/Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql)) was prepared.
2. **Live Interactive Browser E2E Click-Through (React `5173` → Spring Boot `6789` → Supabase):** Not executed because no live Supabase PostgreSQL instance is provisioned locally. All React API/context adapters were verified by unit tests + production build, and all Spring Boot API endpoints were verified by full MockMvc + Spring Security integration tests.
3. **Maven Wrapper `mvnw.cmd` (`3.10.2`):** The repository's Maven wrapper distribution (`apache-maven-3.10.2`) failed with an internal `MavenCli` SLF4J NPE in this machine's `~/.m2/wrapper/dists` cache; Maven `3.9.6` ran the build and tests cleanly.
