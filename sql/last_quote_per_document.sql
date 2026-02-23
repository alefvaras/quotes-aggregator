-- ═══════════════════════════════════════════════════════════════════════════
-- SQL Task: Last quote per documentId for a list of 500 IDs
-- ═══════════════════════════════════════════════════════════════════════════

-- ─────────────────────────────────────────────────────────────────────────────
-- OPTION A: Using ROW_NUMBER() window function (recommended for PostgreSQL)
-- Reads the index once and picks rn=1 per partition.
-- ─────────────────────────────────────────────────────────────────────────────
SELECT
    id,
    document_id,
    provider,
    amount,
    currency,
    coverage_type,
    status,
    created_at
FROM (
    SELECT
        *,
        ROW_NUMBER() OVER (
            PARTITION BY document_id
            ORDER BY created_at DESC
        ) AS rn
    FROM quotes
    WHERE document_id = ANY(:document_ids)   -- pass array of up to 500 IDs
) ranked
WHERE rn = 1;


-- ─────────────────────────────────────────────────────────────────────────────
-- OPTION B: Using DISTINCT ON (PostgreSQL-specific, often faster than ROW_NUMBER)
-- ─────────────────────────────────────────────────────────────────────────────
SELECT DISTINCT ON (document_id)
    id,
    document_id,
    provider,
    amount,
    currency,
    coverage_type,
    status,
    created_at
FROM quotes
WHERE document_id = ANY(:document_ids)
ORDER BY document_id, created_at DESC;


-- ─────────────────────────────────────────────────────────────────────────────
-- OPTION C: Correlated subquery (ANSI SQL, portable)
-- Less efficient than A/B for large tables without the covering index.
-- ─────────────────────────────────────────────────────────────────────────────
SELECT q.*
FROM quotes q
WHERE q.document_id IN (/* 500 ids */)
  AND q.created_at = (
      SELECT MAX(q2.created_at)
      FROM quotes q2
      WHERE q2.document_id = q.document_id
  );


-- ═══════════════════════════════════════════════════════════════════════════
-- INDEX STRATEGY
-- ═══════════════════════════════════════════════════════════════════════════

-- Covering index for OPTION A & B:
--   - document_id → satisfies the WHERE IN filter
--   - created_at DESC → satisfies the ORDER BY without extra sort
--   - Including id, provider... → avoids heap fetch (index-only scan)
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_quotes_document_created
    ON quotes (document_id, created_at DESC)
    INCLUDE (id, provider, amount, currency, coverage_type, status);

-- Separate index for fast idempotency lookups (already UNIQUE in schema)
CREATE UNIQUE INDEX CONCURRENTLY IF NOT EXISTS idx_quotes_idempotency_key
    ON quotes (idempotency_key);

-- ─────────────────────────────────────────────────────────────────────────────
-- EXPLAIN ANALYZE (run this to verify index is used):
-- ─────────────────────────────────────────────────────────────────────────────
EXPLAIN (ANALYZE, BUFFERS, FORMAT TEXT)
SELECT DISTINCT ON (document_id)
    id, document_id, provider, amount, currency, coverage_type, status, created_at
FROM quotes
WHERE document_id = ANY(ARRAY['DOC-001','DOC-002','DOC-003'])
ORDER BY document_id, created_at DESC;

-- Expected plan: Index Only Scan using idx_quotes_document_created
-- Rows Removed by Filter: 0 (all rows are in the index)
-- Buffers: shared hit=N (data served from cache)
