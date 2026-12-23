-- Resolve360 Complete Idempotent PostgreSQL / Supabase Schema
-- Safe to execute on a fresh database or an existing database without data loss.

-- 1. Core tables (matching Spring Boot JPA entity model)
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255),
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255),
    phone VARCHAR(255),
    role VARCHAR(255),
    active BOOLEAN DEFAULT TRUE,
    token_version INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS departments (
    id BIGSERIAL PRIMARY KEY,
    department_name VARCHAR(255) NOT NULL UNIQUE,
    code VARCHAR(255),
    description TEXT,
    contact_email VARCHAR(255),
    contact_number VARCHAR(255),
    location VARCHAR(255),
    sla_hours INTEGER DEFAULT 24,
    active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS students (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id),
    student_id VARCHAR(255),
    course VARCHAR(255),
    department VARCHAR(255),
    year INTEGER,
    year_of_study VARCHAR(255),
    section VARCHAR(255),
    location VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS staff (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id),
    department_id BIGINT REFERENCES departments(id),
    employee_id VARCHAR(255),
    designation VARCHAR(255),
    office VARCHAR(255),
    available BOOLEAN DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS support_requests (
    id BIGSERIAL PRIMARY KEY,
    ticket_code VARCHAR(255) UNIQUE,
    student_id BIGINT NOT NULL REFERENCES students(id),
    title VARCHAR(255),
    description TEXT,
    category VARCHAR(255),
    urgency VARCHAR(255),
    priority VARCHAR(255),
    status VARCHAR(255) DEFAULT 'SUBMITTED',
    department_id BIGINT REFERENCES departments(id),
    ai_summary TEXT,
    ai_suggested_department VARCHAR(255),
    ai_reason TEXT,
    risk_level VARCHAR(255),
    escalation_required BOOLEAN,
    contact_email VARCHAR(255),
    contact_phone VARCHAR(255),
    resolution_note TEXT,
    staff_id BIGINT REFERENCES staff(id),
    first_responded_at TIMESTAMP,
    resolved_at TIMESTAMP,
    sla_target_hours INTEGER,
    sla_due_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS tasks (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES support_requests(id),
    department_id BIGINT NOT NULL REFERENCES departments(id),
    staff_id BIGINT REFERENCES staff(id),
    title VARCHAR(255),
    description TEXT,
    status VARCHAR(255) DEFAULT 'PENDING',
    depends_on_task_id BIGINT,
    due_date TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    request_id BIGINT REFERENCES support_requests(id),
    title VARCHAR(255),
    message TEXT,
    type VARCHAR(255),
    is_read BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS request_history (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES support_requests(id),
    title VARCHAR(255),
    description TEXT,
    previous_status VARCHAR(255),
    new_status VARCHAR(255),
    updated_by VARCHAR(255),
    remarks TEXT,
    department_name VARCHAR(255),
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS request_comments (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES support_requests(id) ON DELETE CASCADE,
    author_id BIGINT NOT NULL REFERENCES users(id),
    author_name VARCHAR(255),
    author_role VARCHAR(255),
    text TEXT NOT NULL,
    is_internal BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS request_attachments (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES support_requests(id) ON DELETE CASCADE,
    file_name VARCHAR(255) NOT NULL,
    stored_file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(255),
    size_bytes BIGINT,
    size_label VARCHAR(255),
    uploaded_by_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS request_lifecycle_events (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES support_requests(id) ON DELETE CASCADE,
    event_type VARCHAR(32) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    actor_id BIGINT REFERENCES users(id),
    cycle_number INTEGER NOT NULL DEFAULT 1,
    occurred_at TIMESTAMP NOT NULL,
    sla_met BOOLEAN
);

CREATE TABLE IF NOT EXISTS system_settings (
    id BIGINT PRIMARY KEY,
    university_name VARCHAR(255),
    support_email VARCHAR(255),
    default_sla_hours INTEGER DEFAULT 24,
    auto_notify_students BOOLEAN DEFAULT TRUE,
    escalate_critical_automatically BOOLEAN DEFAULT TRUE,
    maintenance_banner_enabled BOOLEAN DEFAULT FALSE,
    maintenance_banner_text TEXT,
    notify_on_new_ticket BOOLEAN DEFAULT TRUE,
    notify_on_high_priority BOOLEAN DEFAULT TRUE,
    notify_on_unassigned BOOLEAN DEFAULT TRUE,
    daily_digest_enabled BOOLEAN DEFAULT FALSE,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS password_reset_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id),
    email VARCHAR(255) NOT NULL,
    reset_token VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP,
    used_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS account_activation_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMP NOT NULL,
    used_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS email_outbox (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    activation_token_id BIGINT REFERENCES account_activation_tokens(id),
    event_type VARCHAR(64) NOT NULL DEFAULT 'STAFF_ACTIVATION',
    recipient_email VARCHAR(255) NOT NULL,
    recipient_name VARCHAR(255),
    encrypted_payload TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    locked_by VARCHAR(128),
    locked_at TIMESTAMP,
    last_error VARCHAR(500),
    sent_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Additive column guards for pre-existing databases
ALTER TABLE users ADD COLUMN IF NOT EXISTS active BOOLEAN DEFAULT TRUE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS token_version INTEGER NOT NULL DEFAULT 0;
ALTER TABLE password_reset_requests ADD COLUMN IF NOT EXISTS user_id BIGINT REFERENCES users(id);
ALTER TABLE password_reset_requests ADD COLUMN IF NOT EXISTS used_at TIMESTAMP;
ALTER TABLE students ADD COLUMN IF NOT EXISTS year_of_study VARCHAR(255);
ALTER TABLE students ADD COLUMN IF NOT EXISTS location VARCHAR(255);
ALTER TABLE staff ADD COLUMN IF NOT EXISTS office VARCHAR(255);
ALTER TABLE departments ADD COLUMN IF NOT EXISTS code VARCHAR(255);
ALTER TABLE departments ADD COLUMN IF NOT EXISTS location VARCHAR(255);
ALTER TABLE departments ADD COLUMN IF NOT EXISTS sla_hours INTEGER DEFAULT 24;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS ticket_code VARCHAR(255);
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS ai_suggested_department VARCHAR(255);
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS ai_reason TEXT;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS risk_level VARCHAR(255);
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS escalation_required BOOLEAN;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS contact_email VARCHAR(255);
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS contact_phone VARCHAR(255);
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS resolution_note TEXT;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS first_responded_at TIMESTAMP;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMP;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS sla_target_hours INTEGER;
ALTER TABLE support_requests ADD COLUMN IF NOT EXISTS sla_due_at TIMESTAMP;
ALTER TABLE request_history ADD COLUMN IF NOT EXISTS title VARCHAR(255);
ALTER TABLE request_history ADD COLUMN IF NOT EXISTS description TEXT;

-- 3. Indexes for frequently queried foreign keys and filters
CREATE INDEX IF NOT EXISTS idx_users_role ON users(role);
CREATE INDEX IF NOT EXISTS idx_staff_department_id ON staff(department_id);
CREATE INDEX IF NOT EXISTS idx_support_requests_student_id ON support_requests(student_id);
CREATE INDEX IF NOT EXISTS idx_support_requests_department_id ON support_requests(department_id);
CREATE INDEX IF NOT EXISTS idx_support_requests_staff_id ON support_requests(staff_id);
CREATE INDEX IF NOT EXISTS idx_support_requests_status ON support_requests(status);
CREATE INDEX IF NOT EXISTS idx_support_requests_created_at ON support_requests(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_support_requests_first_responded_at ON support_requests(first_responded_at);
CREATE INDEX IF NOT EXISTS idx_support_requests_resolved_at ON support_requests(resolved_at);
CREATE INDEX IF NOT EXISTS idx_support_requests_sla_due_at ON support_requests(sla_due_at);
CREATE INDEX IF NOT EXISTS idx_request_lifecycle_events_request_occurred ON request_lifecycle_events(request_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_request_lifecycle_events_type_occurred ON request_lifecycle_events(event_type, occurred_at);
CREATE INDEX IF NOT EXISTS idx_tasks_request_id ON tasks(request_id);
CREATE INDEX IF NOT EXISTS idx_tasks_status ON tasks(status);
CREATE INDEX IF NOT EXISTS idx_notifications_user_id ON notifications(user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications(user_id, is_read);
CREATE INDEX IF NOT EXISTS idx_request_history_request_id ON request_history(request_id);
CREATE INDEX IF NOT EXISTS idx_request_comments_request_id ON request_comments(request_id);
CREATE INDEX IF NOT EXISTS idx_request_attachments_request_id ON request_attachments(request_id);
CREATE INDEX IF NOT EXISTS idx_account_activation_user_id ON account_activation_tokens(user_id);
CREATE INDEX IF NOT EXISTS idx_password_reset_email ON password_reset_requests(email);
CREATE INDEX IF NOT EXISTS idx_password_reset_user_id ON password_reset_requests(user_id);
CREATE INDEX IF NOT EXISTS idx_email_outbox_status_next_attempt ON email_outbox(status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_email_outbox_user_id ON email_outbox(user_id);

-- 3b. Additive integrity constraints & partial unique indexes for activation & reset security
UPDATE account_activation_tokens SET status = 'PENDING' WHERE status IS NULL;
ALTER TABLE account_activation_tokens ALTER COLUMN status SET NOT NULL;

UPDATE password_reset_requests SET status = 'PENDING' WHERE status IS NULL;
ALTER TABLE password_reset_requests ALTER COLUMN status SET NOT NULL;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.account_activation_tokens'::regclass
          AND conname = 'chk_account_activation_status'
    ) THEN
        ALTER TABLE public.account_activation_tokens
            ADD CONSTRAINT chk_account_activation_status
            CHECK (status IN ('PENDING', 'USED', 'EXPIRED', 'REVOKED'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.password_reset_requests'::regclass
          AND conname = 'chk_password_reset_status'
    ) THEN
        ALTER TABLE public.password_reset_requests
            ADD CONSTRAINT chk_password_reset_status
            CHECK (status IN ('PENDING', 'USED', 'EXPIRED', 'REVOKED'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.email_outbox'::regclass
          AND conname = 'chk_email_outbox_status'
    ) THEN
        ALTER TABLE public.email_outbox
            ADD CONSTRAINT chk_email_outbox_status
            CHECK (status IN ('PENDING', 'PROCESSING', 'RETRYING', 'SENT', 'FAILED', 'CANCELLED'));
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conrelid = 'public.request_lifecycle_events'::regclass
          AND conname = 'chk_request_lifecycle_event_type'
    ) THEN
        ALTER TABLE public.request_lifecycle_events
            ADD CONSTRAINT chk_request_lifecycle_event_type
            CHECK (event_type IN ('RESOLVED', 'REOPENED', 'CLOSED'));
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.account_activation_tokens
        WHERE status = 'PENDING'
        GROUP BY user_id
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot create uq_account_activation_pending_user: duplicate PENDING tokens exist';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.password_reset_requests
        WHERE status = 'PENDING'
        GROUP BY email
        HAVING COUNT(*) > 1
    ) THEN
        RAISE EXCEPTION 'Cannot create uq_password_reset_pending_email: duplicate PENDING reset tokens exist';
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_account_activation_pending_user
    ON account_activation_tokens(user_id)
    WHERE status = 'PENDING';

CREATE UNIQUE INDEX IF NOT EXISTS uq_password_reset_pending_email
    ON password_reset_requests(email)
    WHERE status = 'PENDING';

-- 4. Lock down PostgREST / public Data API access (Spring Boot connects via privileged JDBC role)
ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE departments ENABLE ROW LEVEL SECURITY;
ALTER TABLE students ENABLE ROW LEVEL SECURITY;
ALTER TABLE staff ENABLE ROW LEVEL SECURITY;
ALTER TABLE support_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE tasks ENABLE ROW LEVEL SECURITY;
ALTER TABLE notifications ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_comments ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_attachments ENABLE ROW LEVEL SECURITY;
ALTER TABLE request_lifecycle_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE system_settings ENABLE ROW LEVEL SECURITY;
ALTER TABLE password_reset_requests ENABLE ROW LEVEL SECURITY;
ALTER TABLE account_activation_tokens ENABLE ROW LEVEL SECURITY;
ALTER TABLE email_outbox ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.account_activation_tokens FROM anon, authenticated;
REVOKE ALL ON TABLE public.password_reset_requests FROM anon, authenticated;
REVOKE ALL ON TABLE public.email_outbox FROM anon, authenticated;
REVOKE ALL ON TABLE public.request_lifecycle_events FROM anon, authenticated;
REVOKE ALL ON SEQUENCE public.account_activation_tokens_id_seq FROM anon, authenticated;
REVOKE ALL ON SEQUENCE public.password_reset_requests_id_seq FROM anon, authenticated;
REVOKE ALL ON SEQUENCE public.email_outbox_id_seq FROM anon, authenticated;
REVOKE ALL ON SEQUENCE public.request_lifecycle_events_id_seq FROM anon, authenticated;
