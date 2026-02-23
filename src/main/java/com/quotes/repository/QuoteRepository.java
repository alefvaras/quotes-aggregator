package com.quotes.repository;

import com.quotes.model.Quote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface QuoteRepository extends JpaRepository<Quote, UUID> {

    Optional<Quote> findByIdempotencyKey(String idempotencyKey);

    /**
     * Returns the last (most recent) quote per documentId
     * for a given list of document IDs.
     *
     * Uses a window function (ROW_NUMBER) to efficiently pick
     * the latest quote per document without N+1 queries.
     *
     * Indexing guidance:
     *   CREATE INDEX idx_quotes_document_created
     *       ON quotes (document_id, created_at DESC);
     *
     * This covers both the partition (document_id) and ordering (created_at).
     */
    @Query(value = """
            SELECT q.*
            FROM (
                SELECT *,
                       ROW_NUMBER() OVER (
                           PARTITION BY document_id
                           ORDER BY created_at DESC
                       ) AS rn
                FROM quotes
                WHERE document_id IN :documentIds
            ) q
            WHERE q.rn = 1
            """, nativeQuery = true)
    List<Quote> findLastQuotePerDocumentId(@Param("documentIds") List<String> documentIds);

    boolean existsByIdempotencyKey(String idempotencyKey);
}
