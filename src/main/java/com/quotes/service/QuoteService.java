package com.quotes.service;

import com.quotes.exception.QuoteNotFoundException;
import com.quotes.metrics.QuoteMetrics;
import com.quotes.model.Quote;
import com.quotes.model.QuoteIssuedEvent;
import com.quotes.model.QuoteRequest;
import com.quotes.model.QuoteResponse;
import com.quotes.repository.QuoteRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import io.github.resilience4j.retry.annotation.Retry;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final QuoteEventPublisher eventPublisher;
    private final QuoteMetrics quoteMetrics;

    @Transactional
    @CircuitBreaker(name = "quoteService", fallbackMethod = "createQuoteFallback")
    @RateLimiter(name = "quoteService")
    @Timed(value = "quotes.create", description = "Time to create a quote")
    public QuoteResponse createQuote(QuoteRequest request, String idempotencyKey) {
        log.info("Creating quote for documentId={} idempotencyKey={}", request.getDocumentId(), idempotencyKey);

        // Idempotency check
        Optional<Quote> existing = quoteRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            log.info("Idempotent request detected for key={}", idempotencyKey);
            quoteMetrics.incrementIdempotentRequests();
            return QuoteResponse.from(existing.get(), true);
        }

        Quote quote = Quote.builder()
                .documentId(request.getDocumentId())
                .idempotencyKey(idempotencyKey)
                .provider(request.getProvider())
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .coverageType(request.getCoverageType())
                .metadata(request.getMetadata())
                .status(Quote.QuoteStatus.ISSUED)
                .build();

        Quote saved = quoteRepository.save(quote);
        log.info("Quote created id={} documentId={}", saved.getId(), saved.getDocumentId());

        quoteMetrics.incrementQuotesCreated();

        // Publish event asynchronously
        eventPublisher.publishQuoteIssued(QuoteIssuedEvent.from(saved));

        return QuoteResponse.from(saved, false);
    }

    @Transactional(readOnly = true)
    @Retry(name = "quoteService")
    public QuoteResponse getQuote(UUID id) {
        return quoteRepository.findById(id)
                .map(q -> QuoteResponse.from(q, false))
                .orElseThrow(() -> new QuoteNotFoundException("Quote not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<QuoteResponse> getLastQuotesForDocuments(List<String> documentIds) {
        log.info("Fetching last quotes for {} document IDs", documentIds.size());
        return quoteRepository.findLastQuotePerDocumentId(documentIds)
                .stream()
                .map(q -> QuoteResponse.from(q, false))
                .toList();
    }

    // Fallback for circuit breaker
    public QuoteResponse createQuoteFallback(QuoteRequest request, String idempotencyKey, Throwable ex) {
        log.error("Circuit breaker fallback triggered for documentId={} error={}", request.getDocumentId(), ex.getMessage());
        quoteMetrics.incrementCircuitBreakerFallbacks();
        throw new RuntimeException("Quote service is temporarily unavailable. Please retry later.", ex);
    }
}
