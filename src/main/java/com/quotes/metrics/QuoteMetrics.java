package com.quotes.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;

@Component
public class QuoteMetrics {

    private final Counter quotesCreated;
    private final Counter idempotentRequests;
    private final Counter circuitBreakerFallbacks;

    public QuoteMetrics(MeterRegistry registry) {
        this.quotesCreated = Counter.builder("quotes.created.total")
                .description("Total number of quotes created")
                .register(registry);

        this.idempotentRequests = Counter.builder("quotes.idempotent.total")
                .description("Total number of idempotent (duplicate) requests")
                .register(registry);

        this.circuitBreakerFallbacks = Counter.builder("quotes.circuit_breaker.fallbacks.total")
                .description("Total circuit breaker fallback activations")
                .register(registry);
    }

    public void incrementQuotesCreated() {
        quotesCreated.increment();
    }

    public void incrementIdempotentRequests() {
        idempotentRequests.increment();
    }

    public void incrementCircuitBreakerFallbacks() {
        circuitBreakerFallbacks.increment();
    }
}
