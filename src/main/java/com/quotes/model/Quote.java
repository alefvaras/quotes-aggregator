package com.quotes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "quotes",
    indexes = {
        @Index(name = "idx_quotes_document_id", columnList = "document_id"),
        @Index(name = "idx_quotes_idempotency_key", columnList = "idempotency_key", unique = true),
        @Index(name = "idx_quotes_document_created", columnList = "document_id, created_at DESC")
    }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Quote {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "document_id", nullable = false, length = 50)
    @NotBlank
    private String documentId;

    @Column(name = "idempotency_key", nullable = false, length = 100, unique = true)
    @NotBlank
    private String idempotencyKey;

    @Column(name = "provider", nullable = false, length = 100)
    @NotBlank
    private String provider;

    @Column(name = "amount", nullable = false, precision = 15, scale = 2)
    @NotNull
    @DecimalMin("0.01")
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    @NotBlank
    @Size(min = 3, max = 3)
    private String currency;

    @Column(name = "coverage_type", nullable = false, length = 50)
    @NotBlank
    private String coverageType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private QuoteStatus status = QuoteStatus.PENDING;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum QuoteStatus {
        PENDING, ISSUED, REJECTED, EXPIRED
    }
}
