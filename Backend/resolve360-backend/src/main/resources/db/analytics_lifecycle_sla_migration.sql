-- Resolve360 Task 5 Stage 2: Additive Lifecycle & SLA Schema Migration
-- Target: PostgreSQL 17.12 / Supabase
-- Safety: Strictly additive, repeatable (idempotent), non-destructive, ddl-auto=validate compatible.
-- Do NOT apply to live Supabase without explicit approval.

BEGIN;

-- 1. Support Request lifecycle & SLA snapshot columns
ALTER TABLE public.support_requests
    ADD COLUMN IF NOT EXISTS first_responded_at TIMESTAMP NULL,
    ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMP NULL,
    ADD COLUMN IF NOT EXISTS sla_target_hours INTEGER NULL,
    ADD COLUMN IF NOT EXISTS sla_due_at TIMESTAMP NULL;

-- 2. Append-only resolution / reopen / close lifecycle event history table
CREATE TABLE IF NOT EXISTS public.request_lifecycle_events (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES public.support_requests(id) ON DELETE CASCADE,
    event_type VARCHAR(32) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32) NOT NULL,
    actor_id BIGINT REFERENCES public.users(id),
    cycle_number INTEGER NOT NULL DEFAULT 1,
    occurred_at TIMESTAMP NOT NULL,
    sla_met BOOLEAN
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'public.request_lifecycle_events'::regclass
          AND conname = 'chk_request_lifecycle_event_type'
    ) THEN
        ALTER TABLE public.request_lifecycle_events
            ADD CONSTRAINT chk_request_lifecycle_event_type
            CHECK (event_type IN ('RESOLVED', 'REOPENED', 'CLOSED'));
    END IF;
END $$;

-- 3. Analytics query indexes
CREATE INDEX IF NOT EXISTS idx_support_requests_first_responded_at
    ON public.support_requests(first_responded_at);

CREATE INDEX IF NOT EXISTS idx_support_requests_resolved_at
    ON public.support_requests(resolved_at);

CREATE INDEX IF NOT EXISTS idx_support_requests_sla_due_at
    ON public.support_requests(sla_due_at);

CREATE INDEX IF NOT EXISTS idx_request_lifecycle_events_request_occurred
    ON public.request_lifecycle_events(request_id, occurred_at);

CREATE INDEX IF NOT EXISTS idx_request_lifecycle_events_type_occurred
    ON public.request_lifecycle_events(event_type, occurred_at);

-- 4. Lock down PostgREST / Data API access cleanly (Spring Boot uses privileged JDBC role)
ALTER TABLE public.request_lifecycle_events ENABLE ROW LEVEL SECURITY;

REVOKE ALL ON TABLE public.request_lifecycle_events FROM anon, authenticated;
REVOKE ALL ON SEQUENCE public.request_lifecycle_events_id_seq FROM anon, authenticated;

COMMIT;
