# Resolve360 — Analytics Accuracy Handoff Guide (Task 5)

**Branch:** `feature/resolve360-analytics-accuracy`  
**Status:** Local implementation and automated tests complete; live PostgreSQL 17 migration and Stage 4 verification pending teammate execution after production approval.

---

## 1. Completed Work

### Stage 1 — Backend Analytics Security & Aggregation
- Enforced authenticated role scoping on `GET /api/dashboard/stats` via `CurrentUserService.requireCurrentUser(authentication)` and shared `RequestScopeService` (`ADMIN`: organization-wide, `STAFF`: authorized department/assigned requests matching `RequestServiceImpl.getVisibleRequests`, `STUDENT`: `403`, unauthenticated: `401`).
- Disabled legacy 0-arg `DashboardServiceImpl.getDashboardStats()` (`UnsupportedOperationException`) so no production path can access unscoped counts.
- Added `GET /api/analytics/overview` (`AnalyticsController`, `AnalyticsServiceImpl`, `AnalyticsOverviewDTO`) backed by projection-only `COUNT`/`GROUP BY` JPQL queries covering all 8 `SupportRequest.Status` values, 4 `Task.TaskStatus` values, rolling 6-calendar-month trends (using injectable UTC `Clock`), `LEFT JOIN` department distribution with explicit `Unassigned` (`departmentId: null`), and validated `?departmentId=` / ADMIN-only `?unassigned=true` filters.

### Stage 2 — Request Lifecycle Tracking & SLA Accuracy
- **UTC Standardization:** Configured `ClockConfig.systemClock()` to `Clock.systemUTC()` and injected `Clock` across `RequestLifecycleService`, `RequestServiceImpl`, `ResolutionServiceImpl`, `RoutingServiceImpl`, and `RequestActivityService`.
- **First-Response Tracking (`support_requests.first_responded_at`):** Recorded once via `RequestLifecycleService.recordFirstResponseIfAbsent` on the first genuine public `STAFF`/`ADMIN` comment, active-work status transition (`IN_PROGRESS`, `WAITING`, `ESCALATED`, `RESOLVED`, `CLOSED`), or resolution; excludes student comments, internal notes (`isInternal = true`), and automated routing/assignment; never overwritten or cleared on reopen.
- **Resolution History (`request_lifecycle_events` + `support_requests.resolved_at`):** Added append-only `RequestLifecycleEvent` (`RESOLVED`, `REOPENED`, `CLOSED`) preserving every historical resolution cycle, preventing duplicate `RESOLVED` events on idempotent retries, clearing current-cycle `resolved_at` on reopen while keeping prior cycles, and preserving `resolved_at` on `RESOLVED -> CLOSED`.
- **SLA Snapshot & Analytics:** Captured `sla_target_hours = COALESCE(department.sla_hours, system_settings.default_sla_hours, 24)` and `sla_due_at = created_at + sla_target_hours` at request creation (immutable on later settings edits or reassignments). Extended `GET /api/analytics/overview` with `firstResponse` (`averageHours`, `sampleCount`, `unit: "HOURS"`), `sla` (`eligibleResolvedCount`, `resolvedWithinSlaCount`, `resolvedBeyondSlaCount`, `compliancePercentage`, `overdueOpenCount`, `withinSlaOpenCount`, `defaultSlaHours`), and genuine monthly `resolved` counts from `request_lifecycle_events`.
- **SQL Migration Scripts Added:**
  - `Backend/resolve360-backend/src/main/resources/db/analytics_lifecycle_sla_migration.sql` (transactional, additive Task 5 Stage 2 migration)
  - `Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql` (full idempotent schema baseline alignment)

### Stage 3 — Frontend Analytics Integration & Adjacent Defect Fixes
- Added `Frontend/src/services/analyticsService.js`, `Frontend/src/utils/mockAnalytics.js`, and `normalizeAnalyticsOverview` in `Frontend/src/services/normalizers.js`.
- Connected `AdminDashboardPage.jsx` and `ReportsAnalyticsPage.jsx` to live `/api/analytics/overview` (with `ALL`, department ID, and `UNASSIGNED` filters, loading/error/empty states, and zero mock fallback in live mode), removing `MONTHLY_TREND_BASELINE`, hardcoded `"3.4 hrs"`, and hardcoded `"Target SLA: 24 hrs"`.
- Fixed offset-less UTC timestamp parsing in `Frontend/src/utils/formatters.js` (`parseUtcTimestamp`), Staff student lookup in `StaffDashboardPage.jsx`, hardcoded student ID fallback in `StudentDashboardPage.jsx`, activity ticket codes in `AdminDashboardPage.jsx`, and silent settings error fallback in `AppDataContext.jsx`.

### Local Automated Verification Results (H2 / Node / Vite)
- **Backend (`mvn.cmd -f Backend\resolve360-backend\pom.xml clean package`):** `40/40` tests passing (`DashboardAndAnalyticsIntegrationTest`, `LifecycleAndSlaIntegrationTest`, plus all existing security and workflow integration tests), `BUILD SUCCESS`.
- **Frontend (`npm --prefix Frontend test`):** `19/19` tests passing (`analytics.test.mjs`, `services.test.mjs`, `demoRoleSwitcher.test.mjs`, `passwordReset.test.mjs`).
- **Frontend Build (`npm --prefix Frontend run build`):** `vite build` succeeded cleanly.
- **Note on Prerequisite Foundation:** Because `main` had uncommitted integration, Supabase alignment, security hardening, and Tasks 1–4 work that Task 5 builds upon, the feature branch includes those verified prerequisite changes cleanly alongside the Task 5 commit so the branch builds and passes all tests out of the box without modifying `main`.

---

## 2. Pending Teammate Responsibilities

The following verification and deployment steps were **intentionally not executed** and remain owned by the deploying teammate:

1. **Disposable PostgreSQL 17 Migration Validation:** Run `analytics_lifecycle_sla_migration.sql` (twice to confirm repeatability) and verify RLS/`REVOKE` grants and Hibernate `ddl-auto=validate` against a disposable PostgreSQL 17 instance (no local Docker daemon / Postgres 17 instance was available during local handoff).
2. **Live Supabase Migration (Requires Explicit Production Approval):** After confirming backups/PITR readiness, execute `Backend/resolve360-backend/src/main/resources/db/analytics_lifecycle_sla_migration.sql` against live Supabase (`PostgreSQL 17.12`).
3. **Updated Stage 2 Startup Verification:** Start the rebuilt Spring Boot JAR (`ddl-auto=validate`) against the migrated Supabase database and verify startup health.
4. **Live Staff & Student Authorization Probes:** Live Supabase currently holds only `users=1` (`ADMIN`) and `system_settings=1` (`default_sla_hours=24`), with `0` Staff, Student, or Department accounts. Once isolated test accounts exist, verify `STAFF` scoping, cross-department `403`, `?unassigned=true` `403` for `STAFF`, and `STUDENT` `403`.
5. **Stage 4 Synthetic E2E Verification:** Verify multi-department SLA targets, public vs internal/student comments, first-response exclusion of routing, resolve/reopen/close cycles, SLA met/breached/overdue calculations, and UI rendering in live mode (`VITE_USE_MOCK=false`).
6. **Cleanup & Baseline Reconciliation:** Delete only explicitly tracked synthetic test records in dependency order (`notifications` -> `request_lifecycle_events` -> `request_comments` -> `request_history` -> `request_attachments` -> `tasks` -> `support_requests` -> `staff` -> `students` -> `departments` -> targeted `users`) and confirm row counts match the pre-test baseline.

---

## 3. Important Deployment Restrictions

- **Live Supabase has NOT been migrated** (`request_lifecycle_events` table and new `support_requests` columns do not exist in live Supabase yet; starting the Stage 2 backend with `ddl-auto=validate` before running the migration will intentionally fail schema validation).
- **No synthetic production data has been created** in live Supabase.
- **SMTP remains unconfigured and deferred** (`MAIL_HOST` and `MAIL_FROM` are not set in `.env.example`; real email delivery is not enabled).
- **Do not execute production migrations without explicit approval.**
- **Do not treat H2 tests (`40/40`) or Stage 1 empty-database probes as proof of live PostgreSQL 17 lifecycle/SLA behavior** until the migration and Stage 4 verification above are completed.
