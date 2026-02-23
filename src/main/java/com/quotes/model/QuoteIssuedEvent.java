package com.quotes.model;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * QuoteIssued domain event published to Kafka/messaging platform.
 * Schema version: 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuoteIssuedEvent {

    /** Event schema version for consumers */
    @Builder.Default
    private String schemaVersion = "1.0";

    /** Unique event identifier (for deduplication) */
    private UUID eventId;

    /** Event type discriminator */
    @Builder.Default
    private String eventType = "QuoteIssued";

    /** ISO-8601 timestamp when the event was produced */
    private Instant occurredAt;

    /** Quote identifier */
    private UUID quoteId;

    /** Document identifier linked to the quote */
    private String documentId;

    /** Provider that issued the quote */
    private String provider;

    /** Quoted amount */
    private BigDecimal amount;

    /** ISO 4217 currency code */
    private String currency;

    /** Coverage type */
    private String coverageType;

    /** Final quote status */
    private Quote.QuoteStatus status;

    public static QuoteIssuedEvent from(Quote quote) {
        return QuoteIssuedEvent.builder()
                .eventId(UUID.randomUUID())
                .occurredAt(Instant.now())
                .quoteId(quote.getId())
                .documentId(quote.getDocumentId())
                .provider(quote.getProvider())
                .amount(quote.getAmount())
                .currency(quote.getCurrency())
                .coverageType(quote.getCoverageType())
                .status(quote.getStatus())
                .build();
    }
}
