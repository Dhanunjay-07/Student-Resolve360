# Resolve360 — Security & Production-Readiness Audit (`SECURITY_REVIEW.md`)

**Audit Date:** 2026-12-11  
**Post-Hardening Status:** Application security vulnerabilities (Phases 1–6) **FIXED & VERIFIED** across live Supabase PostgreSQL 17.12 and H2 integration suites. Only external/manual credential rotations (Supabase `DB_PASSWORD` and seeded `ADMIN` password) remain open pending user execution/approval.  
**Operational Rules Honored:** Zero application features removed, all 19 frontend pages preserved, zero destructive SQL executed, zero secrets committed or printed, and no Git commits/pushes/merges performed.

---

## 1. Issue Resolution Matrix

| Issue | Original Status | Fixed Status | Test Evidence |
| :--- | :--- | :--- | :--- |
| **Student IDOR (`/api/students/**`)** | **OPEN (HIGH)** — Any `STUDENT` got HTTP `200` on `GET /api/students` (unscoped listing) | **FIXED & VERIFIED** | `SecurityHardeningIntegrationTest` + live Supabase probe: `GET /api/students` returns only the caller's own DTO (no `password`); cross-student `GET/PUT` & `DELETE` return `403`; `STAFF` returns `403`; `ADMIN` returns `200`. |
| **Settings Read Access (`GET /api/settings`)** | **OPEN (MEDIUM)** — Readable (`200`) by `STUDENT` & `STAFF` | **FIXED & VERIFIED** | `SecurityHardeningIntegrationTest` + live Supabase probe: `GET /api/settings` returns `403` for `STUDENT` & `STAFF`, `200` for `ADMIN`; `GET /api/settings/public` remains `200` anonymously; `AppDataContext.jsx` uses public endpoint for non-admins. |
| **Resolution Dept/Queue Isolation (`ResolutionController`)** | **OPEN (MEDIUM)** — `STAFF` in Dept A could hit Dept B resolutions (`GET /api/resolutions` returned global records) | **FIXED & VERIFIED** | `SecurityHardeningIntegrationTest` + live Supabase probe: Dept A `STAFF` gets `403` on `/resolve`, `/reopen`, `/close` for Dept B requests; `GET /api/resolutions` excludes Dept B; `ADMIN` retains `200`. |
| **Password Reset Abuse, Hashing & Completion** | **OPEN (MEDIUM)** — Unthrottled `forgot-password`, raw `UUID` stored, no `/reset-password` endpoint | **FIXED & VERIFIED** | `SecurityHardeningIntegrationTest` + live Supabase probe: `429 Too Many Requests` enforced after 5 calls/email; identical `200` message prevents account enumeration; tokens are `SecureRandom` 32B stored as 64-char `SHA-256` hashes; `POST /api/auth/reset-password` enforces 8+ char password, expiration, and single-use (`USED`). |
| **Attachment MIME Validation & Download Headers** | **OPEN (MEDIUM)** — Allowed arbitrary content-types, missing `nosniff`, unsafe quote handling | **FIXED & VERIFIED** | `SecurityHardeningIntegrationTest` + live Supabase probe: `text/html` rejected (`400`); quotes/slashes sanitized pre-path resolution; downloads return `X-Content-Type-Options: nosniff` + `Content-Disposition: attachment`; cross-student download returns `403`. |
| **Deactivated User Unexpired JWT & Exception Leakage** | **OPEN (LOW)** — Unexpired JWT still accepted after `active=false`; `RuntimeException`/SQL messages could leak | **FIXED & VERIFIED** | `SecurityHardeningIntegrationTest` + live Supabase probe: deactivated student JWT returns `401` immediately on `/api/auth/me`; `GlobalExceptionHandler` masks `DataAccessException`/`SQLException` & SQL substrings; `AIServiceImpl` omits internal URLs. |
| **Git History & Tracked File Secrets** | **PASS** | **PASS (VERIFIED CLEAN)** | `git ls-files`, `git log --all -p`, and `git diff --check`: `0` `.env` files tracked, `0` passwords/JWT/Gemini/Supabase keys committed. |
| **Supabase RLS & Migration Repeatability** | **PASS** | **PASS (VERIFIED)** | `12/12` `public` tables have `ENABLE ROW LEVEL SECURITY` with `0` permissive PostgREST policies; repeat `resolve360_schema_alignment.sql` preserved all data (`1->1`). |
| **Exposed Supabase `DB_PASSWORD`** | **OPEN (HIGH — MANUAL)** | **UNRESOLVED (Awaiting Manual Rotation)** | `Backend/resolve360-backend/.env` still holds the chat-shared DB password until user resets it in Supabase Dashboard & updates `.env`. |
| **Seeded `ADMIN` Demo Password** | **OPEN (HIGH — MANUAL)** | **UNRESOLVED (Awaiting Approval/Rotation)** | Live Supabase `users` row (`victoria.sterling@northbridge.edu`) & `.env` still use the `.env.example` demo password until rotated with approval. |

---

## 2. Detailed Issue Breakdown & Remediation Evidence

### Issue 1 — Student Endpoints & IDOR (`/api/students/**`)
- **Original Vulnerability & Root Cause:** `SecurityConfig` allowed `STUDENT` access on `/api/students/**`, while `StudentController` called unscoped `StudentService` CRUD methods directly and serialized raw `Student` JPA entities.
- **Files Modified:** `dto/StudentResponseDTO.java` (new), `service/StudentService.java`, `service/StudentServiceImpl.java`, `controller/StudentController.java`.
- **Fix Implemented:** Enforced caller ownership in `StudentServiceImpl` (`getVisibleStudents`, `getStudentById`, `updateStudent`, `createStudent`, `deleteStudent`), restricted `POST`/`DELETE` to `ADMIN`, restricted `GET`/`PUT` to self or `ADMIN` (`403` otherwise), and mapped outputs to `StudentResponseDTO` without password hashes.
- **Test & Actual Result:** Verified in `SecurityHardeningIntegrationTest.studentEndpointsEnforceSelfOwnershipAndDenyCrossStudentIdor` and live Supabase run: `GET /api/students` returned `[ownRecord]` (length `1`), cross-student `GET`/`PUT` returned `403`, `DELETE` returned `403`, `STAFF` returned `403`, and `ADMIN` returned `200`.
- **Remaining Limitations:** None for endpoint access; self-updates preserve student profile fields only while `studentId` edits remain `ADMIN`-only.

### Issue 2 — Settings Read Authorization (`GET /api/settings`)
- **Original Vulnerability & Root Cause:** `SecurityConfig` restricted only `PUT /api/settings/**` to `ADMIN`, leaving `GET /api/settings` accessible via `.anyRequest().authenticated()`, and `AppDataContext.jsx` unconditionally fetched `/api/settings` on login.
- **Files Modified:** `config/SecurityConfig.java`, `Frontend/src/context/AppDataContext.jsx`.
- **Fix Implemented:** Restricted `/api/settings/**` (both `GET` and `PUT`) to `ROLE_ADMIN` after `/api/settings/public` in `permitAll()`. Updated `AppDataContext.jsx` to call `settingsService.getPublicSettings()` for `STUDENT`/`STAFF` and `settingsService.getSettings()` for `ADMIN`.
- **Test & Actual Result:** Verified in `SecurityHardeningIntegrationTest.settingsEndpointAllowsPublicSubsetAndRestrictsAdminSettings` and live Supabase run: `GET /api/settings/public` returned `200`, `GET /api/settings` returned `403` for `STUDENT`/`STAFF` and `200` for `ADMIN`.
- **Remaining Limitations:** None.

### Issue 3 — Resolution Department & Queue Isolation (`ResolutionController`)
- **Original Vulnerability & Root Cause:** `ResolutionController` allowed any `STAFF` user (`hasAnyRole("STAFF", "ADMIN")`) to resolve, reopen, close, or list all resolved tickets without validating department/queue membership.
- **Files Modified:** `service/RequestService.java`, `service/ResolutionService.java`, `service/ResolutionServiceImpl.java`, `controller/ResolutionController.java`.
- **Fix Implemented:** Exposed `assertCanAccessRequest(SupportRequest, User)` on `RequestService` and enforced it in `ResolutionServiceImpl` across `resolveRequest`, `reopenRequest`, `closeRequest`, and `getResolvedRequests` (filtering `STAFF` views to assigned/department queues and logging `actor.getName()`).
- **Test & Actual Result:** Verified in `SecurityHardeningIntegrationTest.resolutionEndpointsEnforceDepartmentAndQueueIsolation` and live Supabase run using two departments (`Sec Dept A` & `Sec Dept B`): Staff A received `403` attempting to resolve/reopen/close Dept B tickets, `GET /api/resolutions` excluded Dept B tickets, and `ADMIN` retained `200`.
- **Remaining Limitations:** None.

### Issue 4 — Password Reset Security (`/api/auth/forgot-password` & `/api/auth/reset-password`)
- **Original Vulnerability & Root Cause:** `forgot-password` lacked rate limiting, inserted predictable `UUID` tokens directly even for non-existent emails, and lacked a password-reset completion endpoint.
- **Files Modified:** `dto/ResetPasswordRequestDTO.java` (new), `security/PasswordResetRateLimiter.java` (new), `repository/PasswordResetRequestRepository.java`, `service/AuthService.java`, `service/AuthServiceImpl.java`, `controller/AuthController.java`, `config/SecurityConfig.java`.
- **Fix Implemented:** Added sliding-window `PasswordResetRateLimiter` (`5` requests/15 min per email, `15`/15 min per IP for forgot-password; `10`/15 min per IP for reset completion) keyed by non-spoofable `HttpServletRequest.getRemoteAddr()`. Generated 32-byte `SecureRandom` URL-safe tokens stored solely as 64-char `SHA-256` hashes (`30`-min TTL), revoked older `PENDING` tokens on reissue, only wrote tokens for active existing accounts while returning identical `200` messages, and added `POST /api/auth/reset-password` validating password length (`>= 8`), expiration, and single-use transition (`PENDING` -> `USED`).
- **Test & Actual Result:** Verified in `SecurityHardeningIntegrationTest` and live Supabase run: identical `200` responses for missing/existing emails, `429` on 6th request, `64`-char `SHA-256` hash persisted in Supabase (`RESET_TOKEN_DB_CHECK|rows=5|min_sha256_len=64`), weak/expired/reused/invalid tokens rejected (`400`), and BCrypt reset login verified (`200`).
- **Remaining Limitations:** **No SMTP/email delivery provider is wired yet** (`ForgotPasswordPage.jsx` displays instructions while tokens are persisted hashed in `password_reset_requests` without mailing out-of-band links); in-memory rate-limit counters reset on JVM restart and do not span multiple backend instances without Redis/shared store.

### Issue 5 — Attachment Security & Supabase Storage Evaluation
- **Original Vulnerability & Root Cause:** `RequestServiceImpl` checked path traversal and `10 MB` size but did not enforce MIME/extension allowlists, could fail with `InvalidPathException` on Windows special characters before sanitization, and `RequestController` omitted `X-Content-Type-Options: nosniff`.
- **Files Modified:** `service/RequestServiceImpl.java`, `controller/RequestController.java`.
- **Fix Implemented:** Enforced strict content-type (`pdf`, `png`, `jpeg`, `webp`, `gif`, `txt`, `csv`, `doc`, `docx`, `xlsx`) and file extension allowlists on upload (`addAttachment`), sanitized basenames before `Path` resolution, and set `X-Content-Type-Options: nosniff` + Spring `ContentDisposition.attachment()` headers on download.
- **Test & Actual Result:** Verified in `SecurityHardeningIntegrationTest` and live Supabase run: `text/html` rejected (`400`), quoted filenames uploaded cleanly (`201`), downloads returned `X-Content-Type-Options: nosniff` + `Content-Disposition: attachment`, and cross-student downloads returned `403`.
- **Remaining Limitations & Supabase Storage Evaluation:**
  - **Persistence Limitation:** Binary attachments still reside on host local disk (`ATTACHMENTS_DIR=./uploads/attachments`) while metadata resides in Supabase `request_attachments`. Container redeploys, ephemeral disk environments, or horizontal multi-instance scaling will lose binary files and leave orphaned DB rows.
  - **Recommended Future Migration Plan (Requires Explicit Approval):** Add a `StorageAdapter` in Spring Boot uploading/downloading private objects via Supabase Storage REST API using server-side `SUPABASE_SERVICE_ROLE_KEY` into a private `resolve360-attachments` bucket (with zero public policies), keeping Spring Boot `assertCanAccessRequest` + signed/streamed downloads as the sole gatekeeper and migrating any existing `./uploads/attachments` files before switchover.

### Issue 6 — JWT Deactivation Enforcement & Sanitized Error Responses
- **Original Vulnerability & Root Cause:** `CurrentUserService` did not re-check `user.getActive()` on already-issued unexpired JWTs, and `GlobalExceptionHandler` forwarded raw `RuntimeException.getMessage()` without dedicated SQL/DataAccess/generic handlers; `AIServiceImpl` included internal `baseUrl` in `ResourceAccessException`.
- **Files Modified:** `security/CurrentUserService.java`, `config/GlobalExceptionHandler.java`, `service/AIServiceImpl.java`.
- **Fix Implemented:** Added `Boolean.FALSE.equals(user.getActive())` check in `CurrentUserService.requireCurrentUser` (returning `401`), added `@ExceptionHandler({DataAccessException.class, SQLException.class})` and fallback `@ExceptionHandler(Exception.class)` plus SQL/package keyword filtering in `GlobalExceptionHandler`, and sanitized `AIServiceImpl` unreachable message.
- **Test & Actual Result:** Verified in `SecurityHardeningIntegrationTest` and live Supabase run: deactivating a student (`PATCH /api/users/{id}/status`) caused their active JWT to fail immediately with `401` on `GET /api/auth/me`.
- **Remaining Limitations:** Active user sessions still require per-request `users` PK lookup (fast indexed lookup) and no separate `jti` blocklist exists for pre-expiry logout revocation (mitigated by short `900s` JWT TTL).

---

## 3. Complete Verification Matrix (Post-Hardening)

| Suite / Target | Environment | Result |
| :--- | :--- | :--- |
| `mvn.cmd clean package` (`Backend/resolve360-backend`) | **H2 PostgreSQL-compatibility mode** (includes `SecurityHardeningIntegrationTest`) | **22 / 22 PASSED** (`0` failures, `0` errors, `0` skipped) |
| Live Security Hardening Script (`verify_hardening_live.py`) | **Live Supabase PostgreSQL 17.12** + **Live FastAPI/Gemini** | **ALL PASSED** (Phases 1–6 + 20 test rows cleaned, `FINAL_USERS_COUNT=1`) |
| `pytest -v` (`Backend/python-backend/ai-service`) | Mocked `google-genai` SDK | **18 / 18 PASSED** |
| `npm test` & `npm run build` (`Frontend`) | Node test runner & Vite v8.4.2 | **4 / 4 PASSED**; production bundle built (`1.88s`, `2,335` modules) |

---

## 4. Items Requiring Manual Action / Approval (Unresolved)

1. **Rotate Exposed Supabase Database Password:** Reset the `postgres` database password in Supabase Dashboard and update `DB_PASSWORD` in `Backend/resolve360-backend/.env`.
2. **Rotate or Replace Initial Seeded `ADMIN` Account Credentials:** Replace the `.env.example` demo password on `victoria.sterling@northbridge.edu` in Supabase `public.users` and `Backend/resolve360-backend/.env`.
3. **Optional Future Enhancements (Require Explicit Approval):** SMTP/email provider integration for password-reset token delivery, Redis/shared rate-limit store for multi-node deployments, and Supabase Storage private bucket migration for attachments.
