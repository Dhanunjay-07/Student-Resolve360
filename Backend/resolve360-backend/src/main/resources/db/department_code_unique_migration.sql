-- Safe idempotent migration to enforce unique department short codes on public.departments
-- Preserves all existing records and handles NULL / blank / duplicate codes before applying the constraint.

-- 1. Ensure code column exists (already present on Resolve360 schema)
ALTER TABLE public.departments
    ADD COLUMN IF NOT EXISTS code VARCHAR(255);

-- 2. Normalize whitespace and convert blank codes to NULL so legacy NULL records remain allowed
UPDATE public.departments
SET code = CASE
    WHEN code IS NULL OR BTRIM(code) = '' THEN NULL
    ELSE UPPER(BTRIM(code))
END;

-- 3. Resolve any pre-existing duplicate non-null codes safely without deleting rows
WITH ranked AS (
    SELECT
        id,
        code,
        ROW_NUMBER() OVER (PARTITION BY UPPER(code) ORDER BY id ASC) AS rn
    FROM public.departments
    WHERE code IS NOT NULL
)
UPDATE public.departments d
SET code = d.code || '_' || d.id
FROM ranked r
WHERE d.id = r.id
  AND r.rn > 1;

-- 4. Add unique constraint / case-insensitive unique index on non-null department codes
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'uk_departments_code'
          AND conrelid = 'public.departments'::regclass
    ) THEN
        ALTER TABLE public.departments
            ADD CONSTRAINT uk_departments_code UNIQUE (code);
    END IF;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS uq_departments_code_upper
    ON public.departments (UPPER(code))
    WHERE code IS NOT NULL;
