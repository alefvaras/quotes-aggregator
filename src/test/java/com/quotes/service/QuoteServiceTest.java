package com.quotes.service;

import com.quotes.exception.QuoteNotFoundException;
import com.quotes.metrics.QuoteMetrics;
import com.quotes.model.Quote;
import com.quotes.model.QuoteRequest;
import com.quotes.model.QuoteResponse;
import com.quotes.repository.QuoteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuoteServiceTest {

    @Mock private QuoteRepository quoteRepository;
    @Mock private QuoteEventPublisher eventPublisher;
    @Mock private QuoteMetrics quoteMetrics;

    @InjectMocks
    private QuoteService quoteService;

    private QuoteRequest validRequest;
    private Quote savedQuote;

    @BeforeEach
    void setUp() {
        validRequest = QuoteRequest.builder()
                .documentId("DOC-001")
                .provider("Acme Insurance")
                .amount(new BigDecimal("1250.00"))
                .currency("USD")
                .coverageType("FULL")
                .build();

        savedQuote = Quote.builder()
                .id(UUID.randomUUID())
                .documentId("DOC-001")
                .idempotencyKey("key-123")
                .provider("Acme Insurance")
                .amount(new BigDecimal("1250.00"))
                .currency("USD")
                .coverageType("FULL")
                .status(Quote.QuoteStatus.ISSUED)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    @Test
    @DisplayName("createQuote - should create new quote when idempotency key is new")
    void createQuote_newKey_createsQuote() {
        when(quoteRepository.findByIdempotencyKey("key-new")).thenReturn(Optional.empty());
        when(quoteRepository.save(any(Quote.class))).thenReturn(savedQuote);
        doNothing().when(eventPublisher).publishQuoteIssued(any());

        QuoteResponse result = quoteService.createQuote(validRequest, "key-new");

        assertThat(result).isNotNull();
        assertThat(result.getDocumentId()).isEqualTo("DOC-001");
        assertThat(result.isIdempotent()).isFalse();
        verify(quoteRepository).save(any(Quote.class));
        verify(quoteMetrics).incrementQuotesCreated();
    }

    @Test
    @DisplayName("createQuote - should return existing quote when idempotency key exists")
    void createQuote_duplicateKey_returnsIdempotentResponse() {
        when(quoteRepository.findByIdempotencyKey("key-123")).thenReturn(Optional.of(savedQuote));

        QuoteResponse result = quoteService.createQuote(validRequest, "key-123");

        assertThat(result.isIdempotent()).isTrue();
        assertThat(result.getId()).isEqualTo(savedQuote.getId());
        verify(quoteRepository, never()).save(any());
        verify(quoteMetrics).incrementIdempotentRequests();
    }

    @Test
    @DisplayName("getQuote - should return quote when exists")
    void getQuote_exists_returnsQuote() {
        when(quoteRepository.findById(savedQuote.getId())).thenReturn(Optional.of(savedQuote));

        QuoteResponse result = quoteService.getQuote(savedQuote.getId());

        assertThat(result.getId()).isEqualTo(savedQuote.getId());
    }

    @Test
    @DisplayName("getQuote - should throw QuoteNotFoundException when not found")
    void getQuote_notFound_throwsException() {
        UUID randomId = UUID.randomUUID();
        when(quoteRepository.findById(randomId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> quoteService.getQuote(randomId))
                .isInstanceOf(QuoteNotFoundException.class)
                .hasMessageContaining(randomId.toString());
    }

    @Test
    @DisplayName("getLastQuotesForDocuments - should return mapped responses")
    void getLastQuotesForDocuments_returnsResults() {
        List<String> docIds = List.of("DOC-001", "DOC-002");
        when(quoteRepository.findLastQuotePerDocumentId(docIds)).thenReturn(List.of(savedQuote));

        List<QuoteResponse> results = quoteService.getLastQuotesForDocuments(docIds);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getDocumentId()).isEqualTo("DOC-001");
    }

    @Test
    @DisplayName("createQuoteFallback - should throw runtime exception")
    void createQuoteFallback_throwsRuntimeException() {
        RuntimeException cause = new RuntimeException("DB down");

        assertThatThrownBy(() ->
                quoteService.createQuoteFallback(validRequest, "key-1", cause))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("temporarily unavailable");

        verify(quoteMetrics).incrementCircuitBreakerFallbacks();
    }
}
