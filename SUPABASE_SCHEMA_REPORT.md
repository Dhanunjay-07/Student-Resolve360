# Resolve360 — Supabase Schema Report (`SUPABASE_SCHEMA_REPORT.md`)

**Database Engine Verified:** PostgreSQL 17.12 (`PostgreSQL 17.12 on aarch64-unknown-linux-gnu, compiled by gcc (GCC) 15.2.0, 64-bit`)  
**Target Schema:** `public` (`current_database() = postgres`, `current_user = postgres`, `rolsuper = false`, `rolbypassrls = true`)  
**Migration Applied:** [`Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql`](file:///c:/Users/PREETHAM/OneDrive/ドキュメント/Desktop/Service-Now/Backend/resolve360-backend/src/main/resources/db/resolve360_schema_alignment.sql)  
**Pre-Existing Tables Before Migration:** `0` (`TOTAL_PUBLIC_TABLES=0`)  
**Verified Tables After Migration:** `12` (`12/12` with `rowsecurity = true`)

---

## 1. Verified Table Inventory & RLS State

| # | Table | Primary Key | Row Level Security (`pg_tables.rowsecurity`) | JPA Entity |
| :---: | :--- | :--- | :---: | :--- |
| 1 | `users` | `id` (`bigserial`) | Enabled (`true`) | `User` |
| 2 | `departments` | `id` (`bigserial`) | Enabled (`true`) | `Department` |
| 3 | `students` | `id` (`bigserial`) | Enabled (`true`) | `Student` |
| 4 | `staff` | `id` (`bigserial`) | Enabled (`true`) | `Staff` |
| 5 | `support_requests` | `id` (`bigserial`) | Enabled (`true`) | `SupportRequest` |
| 6 | `tasks` | `id` (`bigserial`) | Enabled (`true`) | `Task` |
| 7 | `notifications` | `id` (`bigserial`) | Enabled (`true`) | `Notification` |
| 8 | `request_history` | `id` (`bigserial`) | Enabled (`true`) | `RequestHistory` |
| 9 | `request_comments` | `id` (`bigserial`) | Enabled (`true`) | `RequestComment` |
| 10 | `request_attachments` | `id` (`bigserial`) | Enabled (`true`) | `RequestAttachment` |
| 11 | `system_settings` | `id` (`bigint`, app-assigned singleton `1`) | Enabled (`true`) | `SystemSettings` |
| 12 | `password_reset_requests` | `id` (`bigserial`) | Enabled (`true`) | `PasswordResetRequest` |

---

## 2. Verified Columns, Constraints & Foreign Keys (`information_schema`)

### `users`
- **Columns:** `id` (`int8`, PK), `name` (`varchar(255)`), `email` (`varchar(255)`, NOT NULL), `password` (`varchar(255)`), `phone` (`varchar(255)`), `role` (`varchar(255)`), `active` (`bool`, default `true`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `users_pkey` (`PRIMARY KEY (id)`), `users_email_key` (`UNIQUE (email)`).

### `departments`
- **Columns:** `id` (`int8`, PK), `department_name` (`varchar(255)`, NOT NULL), `code` (`varchar(255)`), `description` (`text`), `contact_email` (`varchar(255)`), `contact_number` (`varchar(255)`), `location` (`varchar(255)`), `sla_hours` (`int4`, default `24`), `active` (`bool`, default `true`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `departments_pkey`, `departments_department_name_key` (`UNIQUE (department_name)`).

### `students`
- **Columns:** `id` (`int8`, PK), `user_id` (`int8`, NOT NULL), `student_id` (`varchar(255)`), `course` (`varchar(255)`), `department` (`varchar(255)`), `year` (`int4`), `year_of_study` (`varchar(255)`), `section` (`varchar(255)`), `location` (`varchar(255)`).
- **Constraints:** `students_pkey`, `students_user_id_key` (`UNIQUE (user_id)`), `students_user_id_fkey` (`FOREIGN KEY (user_id) REFERENCES users(id)`).

### `staff`
- **Columns:** `id` (`int8`, PK), `user_id` (`int8`, NOT NULL), `department_id` (`int8`), `employee_id` (`varchar(255)`), `designation` (`varchar(255)`), `office` (`varchar(255)`), `available` (`bool`, default `true`).
- **Constraints:** `staff_pkey`, `staff_user_id_key` (`UNIQUE (user_id)`), `staff_user_id_fkey` (`FOREIGN KEY (user_id) REFERENCES users(id)`), `staff_department_id_fkey` (`FOREIGN KEY (department_id) REFERENCES departments(id)`).

### `support_requests`
- **Columns:** `id` (`int8`, PK), `ticket_code` (`varchar(255)`), `student_id` (`int8`, NOT NULL), `title` (`varchar(255)`), `description` (`text`), `category` (`varchar(255)`), `urgency` (`varchar(255)`), `priority` (`varchar(255)`), `status` (`varchar(255)`, default `'SUBMITTED'`), `department_id` (`int8`), `ai_summary` (`text`), `ai_suggested_department` (`varchar(255)`), `ai_reason` (`text`), `risk_level` (`varchar(255)`), `escalation_required` (`bool`), `contact_email` (`varchar(255)`), `contact_phone` (`varchar(255)`), `resolution_note` (`text`), `staff_id` (`int8`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`), `updated_at` (`timestamp`).
- **Constraints:** `support_requests_pkey`, `support_requests_ticket_code_key` (`UNIQUE (ticket_code)`), `support_requests_student_id_fkey` (`student_id -> students(id)`), `support_requests_department_id_fkey` (`department_id -> departments(id)`), `support_requests_staff_id_fkey` (`staff_id -> staff(id)`).

### `tasks`
- **Columns:** `id` (`int8`, PK), `request_id` (`int8`, NOT NULL), `department_id` (`int8`, NOT NULL), `staff_id` (`int8`), `title` (`varchar(255)`), `description` (`text`), `status` (`varchar(255)`, default `'PENDING'`), `depends_on_task_id` (`int8`), `due_date` (`timestamp`), `completed_at` (`timestamp`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `tasks_pkey`, `tasks_request_id_fkey` (`request_id -> support_requests(id)`), `tasks_department_id_fkey` (`department_id -> departments(id)`), `tasks_staff_id_fkey` (`staff_id -> staff(id)`).

### `notifications`
- **Columns:** `id` (`int8`, PK), `user_id` (`int8`, NOT NULL), `request_id` (`int8`), `title` (`varchar(255)`), `message` (`text`), `type` (`varchar(255)`), `is_read` (`bool`, default `false`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `notifications_pkey`, `notifications_user_id_fkey` (`user_id -> users(id)`), `notifications_request_id_fkey` (`request_id -> support_requests(id)`).

### `request_history`
- **Columns:** `id` (`int8`, PK), `request_id` (`int8`, NOT NULL), `title` (`varchar(255)`), `description` (`text`), `previous_status` (`varchar(255)`), `new_status` (`varchar(255)`), `updated_by` (`varchar(255)`), `remarks` (`text`), `department_name` (`varchar(255)`), `updated_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `request_history_pkey`, `request_history_request_id_fkey` (`request_id -> support_requests(id)`).

### `request_comments`
- **Columns:** `id` (`int8`, PK), `request_id` (`int8`, NOT NULL), `author_id` (`int8`, NOT NULL), `author_name` (`varchar(255)`), `author_role` (`varchar(255)`), `text` (`text`, NOT NULL), `is_internal` (`bool`, default `false`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `request_comments_pkey`, `request_comments_request_id_fkey` (`request_id -> support_requests(id)`), `request_comments_author_id_fkey` (`author_id -> users(id)`).

### `request_attachments`
- **Columns:** `id` (`int8`, PK), `request_id` (`int8`, NOT NULL), `file_name` (`varchar(255)`, NOT NULL), `stored_file_name` (`varchar(255)`, NOT NULL), `content_type` (`varchar(255)`), `size_bytes` (`int8`), `size_label` (`varchar(255)`), `uploaded_by_id` (`int8`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `request_attachments_pkey`, `request_attachments_request_id_fkey` (`request_id -> support_requests(id)`), `request_attachments_uploaded_by_id_fkey` (`uploaded_by_id -> users(id)`).

### `system_settings`
- **Columns:** `id` (`int8`, PK), `university_name` (`varchar(255)`), `support_email` (`varchar(255)`), `default_sla_hours` (`int4`, default `24`), `auto_notify_students` (`bool`, default `true`), `escalate_critical_automatically` (`bool`, default `true`), `maintenance_banner_enabled` (`bool`, default `false`), `maintenance_banner_text` (`text`), `notify_on_new_ticket` (`bool`, default `true`), `notify_on_high_priority` (`bool`, default `true`), `notify_on_unassigned` (`bool`, default `true`), `daily_digest_enabled` (`bool`, default `false`), `updated_at` (`timestamp`, default `CURRENT_TIMESTAMP`).
- **Constraints:** `system_settings_pkey` (`PRIMARY KEY (id)`).

### `password_reset_requests`
- **Columns:** `id` (`int8`, PK), `email` (`varchar(255)`, NOT NULL), `reset_token` (`varchar(255)`, NOT NULL), `status` (`varchar(255)`, default `'PENDING'`), `created_at` (`timestamp`, default `CURRENT_TIMESTAMP`), `expires_at` (`timestamp`).
- **Constraints:** `password_reset_requests_pkey`, `password_reset_requests_reset_token_key` (`UNIQUE (reset_token)`).

---

## 3. Verified Secondary Indexes (`pg_indexes`)

All 14 custom secondary indexes were created and verified in `public`:
1. `idx_users_role` on `users(role)`
2. `idx_staff_department_id` on `staff(department_id)`
3. `idx_support_requests_student_id` on `support_requests(student_id)`
4. `idx_support_requests_department_id` on `support_requests(department_id)`
5. `idx_support_requests_staff_id` on `support_requests(staff_id)`
6. `idx_support_requests_status` on `support_requests(status)`
7. `idx_support_requests_created_at` on `support_requests(created_at DESC)`
8. `idx_tasks_request_id` on `tasks(request_id)`
9. `idx_tasks_status` on `tasks(status)`
10. `idx_notifications_user_id` on `notifications(user_id)`
11. `idx_notifications_user_unread` on `notifications(user_id, is_read)`
12. `idx_request_history_request_id` on `request_history(request_id)`
13. `idx_request_comments_request_id` on `request_comments(request_id)`
14. `idx_request_attachments_request_id` on `request_attachments(request_id)`

---

## 4. Entity Alignment & Unresolved Notes

- **Hibernate `ddl-auto=validate` Result:** **PASSED** (`Started Resolve360BackendApplication in 13.121 seconds`). Every JPA entity field, column name, nullability, and SQL type matches PostgreSQL 17.12 cleanly.
- **Data Destruction Check:** Zero `DROP`, `TRUNCATE`, or destructive alterations executed.
- **Unresolved Schema Issues:** None. (Note: Hibernate logs `HHH90000025: PostgreSQLDialect does not need to be specified explicitly`; setting is harmless and kept for explicit configuration.)
