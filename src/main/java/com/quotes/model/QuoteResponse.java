package com.quotes.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class QuoteResponse {

    private UUID id;
    private String documentId;
    private String provider;
    private BigDecimal amount;
    private String currency;
    private String coverageType;
    private Quote.QuoteStatus status;
    private Instant createdAt;
    private boolean idempotent;

    public static QuoteResponse from(Quote quote, boolean idempotent) {
        return QuoteResponse.builder()
                .id(quote.getId())
                .documentId(quote.getDocumentId())
                .provider(quote.getProvider())
                .amount(quote.getAmount())
                .currency(quote.getCurrency())
                .coverageType(quote.getCoverageType())
                .status(quote.getStatus())
                .createdAt(quote.getCreatedAt())
                .idempotent(idempotent)
                .build();
    }
}
