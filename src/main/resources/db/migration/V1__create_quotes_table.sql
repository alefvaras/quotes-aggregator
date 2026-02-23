-- V1__create_quotes_table.sql
CREATE TABLE IF NOT EXISTS quotes (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id      VARCHAR(50)  NOT NULL,
    idempotency_key  VARCHAR(100) NOT NULL UNIQUE,
    provider         VARCHAR(100) NOT NULL,
    amount           NUMERIC(15,2) NOT NULL,
    currency         CHAR(3)      NOT NULL,
    coverage_type    VARCHAR(50)  NOT NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'PENDING',
    metadata         TEXT,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

-- Index for idempotency lookups (already UNIQUE but explicit for clarity)
CREATE UNIQUE INDEX IF NOT EXISTS idx_quotes_idempotency_key
    ON quotes (idempotency_key);

-- Index for last-quote-per-document query (covers PARTITION BY + ORDER BY)
CREATE INDEX IF NOT EXISTS idx_quotes_document_created
    ON quotes (document_id, created_at DESC);

-- General document_id lookup
CREATE INDEX IF NOT EXISTS idx_quotes_document_id
    ON quotes (document_id);
