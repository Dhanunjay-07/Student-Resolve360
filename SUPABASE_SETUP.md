# Resolve360 — Supabase PostgreSQL Setup Guide (`SUPABASE_SETUP.md`)

This guide documents how the Resolve360 Spring Boot backend (`Backend/resolve360-backend`) connects to Supabase PostgreSQL without storing or exposing credentials in source control.

---

## 1. Architecture & Responsibility Boundaries

```text
React + Vite (http://localhost:5173)
        │
        │  HTTP / JSON + JWT Bearer Token (VITE_API_BASE_URL)
        ▼
Java Spring Boot API (http://localhost:6789)
        │
        ├──► Supabase PostgreSQL (Direct JDBC / Session Pooler over TLS, port 5432)
        │
        └──► Python FastAPI AI Microservice (http://localhost:8000) ──► Google Gemini API
```

- **Spring Boot is the trusted database owner.** All PostgreSQL queries, JPA entity mapping, transaction management, and role-based access control (`STUDENT`, `STAFF`, `ADMIN`) execute inside Spring Boot.
- **React Frontend does not access Supabase directly.** It only reads `VITE_API_BASE_URL` and `VITE_USE_MOCK` from `Frontend/.env` and never receives database credentials, `DB_PASSWORD`, `JWT_SECRET`, or Supabase Service Role keys.
- **Row Level Security (RLS) defense-in-depth.** All 12 `public` tables have `ENABLE ROW LEVEL SECURITY` enabled with no permissive `anon`/`authenticated` PostgREST policies. Direct PostgREST/Data API exposure is denied by default while Spring Boot connects via PostgreSQL role `postgres` (`rolbypassrls: true`).

---

## 2. Environment Variables

### A. Backend (`Backend/resolve360-backend/.env` — git-ignored)

Reference template: [`Backend/resolve360-backend/.env.example`](file:///c:/Users/PREETHAM/OneDrive/ドキュメント/Desktop/Service-Now/Backend/resolve360-backend/.env.example)

| Variable | Description | Notes |
| :--- | :--- | :--- |
| `DB_URL` | PostgreSQL JDBC URL (alias supported: `SPRING_DATASOURCE_URL`) | Use `?sslmode=require` (port `5432`) |
| `DB_USERNAME` | PostgreSQL user (alias: `SPRING_DATASOURCE_USERNAME`) | `postgres` for direct connection; `postgres.<project-ref>` for pooler |
| `DB_PASSWORD` | PostgreSQL database password (alias: `SPRING_DATASOURCE_PASSWORD`) | Never commit or print in logs |
| `SPRING_JPA_HIBERNATE_DDL_AUTO` | Hibernate schema handling mode (alias: `DB_DDL_AUTO`) | Set to `validate` (never `create` or `create-drop` against Supabase) |
| `JWT_SECRET` | HS256 JWT signing key (>= 32 bytes) | Generate a strong random secret per environment |
| `JWT_EXPIRATION_SECONDS` | Access token TTL in seconds | Default: `900` |
| `BOOTSTRAP_ADMIN_NAME` | Initial bootstrapped `ADMIN` full name | Used only when no `ADMIN` user exists yet |
| `BOOTSTRAP_ADMIN_EMAIL` | Initial bootstrapped `ADMIN` email | Used on first empty-DB startup |
| `BOOTSTRAP_ADMIN_PASSWORD` | Initial bootstrapped `ADMIN` password | Change after first login in production |
| `BOOTSTRAP_ADMIN_PHONE` | Initial bootstrapped `ADMIN` phone | Optional |
| `CORS_ALLOWED_ORIGINS` | Comma-separated allowed browser origins | Default: `http://localhost:5173,http://127.0.0.1:5173` |
| `AI_SERVICE_URL` | FastAPI base URL | Default: `http://localhost:8000` |
| `ATTACHMENTS_DIR` | Local disk directory for uploaded ticket attachments | Default: `./uploads/attachments` |

### B. Frontend (`Frontend/.env` — git-ignored)

Reference template: [`Frontend/.env.example`](file:///c:/Users/PREETHAM/OneDrive/ドキュメント/Desktop/Service-Now/Frontend/.env.example)

```env
VITE_API_BASE_URL=http://localhost:6789
VITE_USE_MOCK=false
```

### C. Python AI Service (`Backend/python-backend/ai-service/.env` — git-ignored)

Reference template: [`Backend/python-backend/ai-service/.env.example`](file:///c:/Users/PREETHAM/OneDrive/ドキュメント/Desktop/Service-Now/Backend/python-backend/ai-service/.env.example)

```env
GEMINI_API_KEY=<your-gemini-api-key>
GEMINI_MODEL=gemini-2.5-flash
```

---

## 3. Supabase Connection Modes (Direct vs. Session Pooler)

`application.properties` supports both `SPRING_DATASOURCE_*` (container/cloud deployments) and `DB_*` (local `.env` files):

```properties
spring.datasource.url=${SPRING_DATASOURCE_URL:${DB_URL:}}
spring.datasource.username=${SPRING_DATASOURCE_USERNAME:${DB_USERNAME:}}
spring.datasource.password=${SPRING_DATASOURCE_PASSWORD:${DB_PASSWORD:}}
spring.jpa.hibernate.ddl-auto=${SPRING_JPA_HIBERNATE_DDL_AUTO:${DB_DDL_AUTO:validate}}
spring.datasource.hikari.maximum-pool-size=4
spring.datasource.hikari.minimum-idle=1
```

### Option 1: Direct Connection (Active on this host — IPv6 enabled)
- Host: `db.<project-ref>.supabase.co`
- Port: `5432`
- Username: `postgres`
- JDBC URL:
  ```text
  jdbc:postgresql://db.<project-ref>.supabase.co:5432/postgres?sslmode=require
  ```
- **Note:** Supabase direct database hostnames publish `AAAA` (IPv6) DNS records. Direct JDBC works when the host/network supports IPv6.

### Option 2: Session Pooler (Recommended for IPv4-only Hosts / CI / PaaS)
- Regional Host (e.g., `ap-south-1`): `aws-0-ap-south-1.pooler.supabase.com` (or `aws-1-ap-south-1.pooler.supabase.com`)
- Port: `5432` (Session mode; preserves prepared statements required by Hibernate)
- Username: `postgres.<project-ref>`
- JDBC URL:
  ```text
  jdbc:postgresql://aws-0-ap-south-1.pooler.supabase.com:5432/postgres?sslmode=require
  ```
- **Avoid Transaction Pooler (port `6543`)** unless `prepareThreshold=0` is explicitly configured and verified, because Hibernate/Hikari session semantics rely on session-level connection state.

---

## 4. Database Schema Setup & Migrations

The additive, idempotent schema script is located at:
- [`Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql`](file:///c:/Users/PREETHAM/OneDrive/ドキュメント/Desktop/Service-Now/Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql)

It performs only non-destructive operations (`CREATE TABLE IF NOT EXISTS`, `ALTER TABLE ... ADD COLUMN IF NOT EXISTS`, `CREATE INDEX IF NOT EXISTS`, and `ALTER TABLE ... ENABLE ROW LEVEL SECURITY`).

To apply it to a Supabase project:
1. Run the contents of `resolve360_schema_alignment.sql` once in the **Supabase SQL Editor** or over JDBC/psql.
2. Start Spring Boot with `SPRING_JPA_HIBERNATE_DDL_AUTO=validate`. Hibernate validates all 12 mapped JPA entities against PostgreSQL before opening HTTP traffic.

---

## 5. Local Development Startup

Start services in three terminals from the repository root:

```powershell
# 1. AI Microservice (port 8000)
cd Backend\python-backend\ai-service
.\venv\Scripts\python.exe -m uvicorn app.main:app --host 127.0.0.1 --port 8000

# 2. Spring Boot API (port 6789, connects to Supabase via Backend/resolve360-backend/.env)
cd Backend\resolve360-backend
java -jar target\resolve360-backend-0.0.1-SNAPSHOT.jar
# (or run with Maven plugin using C:\Users\PREETHAM\.m2\wrapper\dists\apache-maven-3.9.6-bin\3311e1d4\apache-maven-3.9.6\bin\mvn.cmd spring-boot:run)

# 3. React + Vite Frontend (port 5173)
cd Frontend
npm run dev
```

Verify:
- AI Service Health: `http://localhost:8000/health`
- Spring Boot OpenAPI Swagger UI: `http://localhost:6789/swagger-ui.html`
- React UI: `http://localhost:5173`

---

## 6. Troubleshooting

| Symptom | Likely Cause | Resolution |
| :--- | :--- | :--- |
| `UnknownHostException` or IPv6 timeout on `db.<ref>.supabase.co` | Host/network lacks IPv6 routing | Switch `DB_URL` to Supabase Session Pooler (`aws-0-<region>.pooler.supabase.com:5432`) and `DB_USERNAME=postgres.<ref>` |
| Hibernate `SchemaManagementException` on boot | Missing column or mismatched type vs `ddl-auto=validate` | Re-run additive `resolve360_schema_alignment.sql` and inspect `SUPABASE_SCHEMA_REPORT.md` |
| Hikari pool exhaustion on free/nano Supabase tier | Too many concurrent idle connections | Keep `spring.datasource.hikari.maximum-pool-size=4` and `minimum-idle=1` |
| `503 AI_SERVICE_UNAVAILABLE` on `/api/ai/analyze` | Gemini upstream high-demand spike or missing `GEMINI_API_KEY` | Verify `http://localhost:8000/health` reports `gemini_configured: true`; Spring Boot safely saves student tickets even when AI triage is unavailable |
| Frontend `ERR_CONNECTION_REFUSED` or CORS failure | Spring Boot stopped or `CORS_ALLOWED_ORIGINS` missing UI URL | Ensure Spring Boot is running on port `6789` and `CORS_ALLOWED_ORIGINS` matches the exact Vite origin (`http://localhost:5173`) |
