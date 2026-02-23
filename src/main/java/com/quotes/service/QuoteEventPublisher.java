package com.quotes.service;

import com.quotes.model.QuoteIssuedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuoteEventPublisher {

    private final KafkaTemplate<String, QuoteIssuedEvent> kafkaTemplate;

    @Value("${app.kafka.topic.quote-issued:quote-issued-events}")
    private String quoteIssuedTopic;

    @Async
    public void publishQuoteIssued(QuoteIssuedEvent event) {
        log.info("Publishing QuoteIssued event quoteId={} documentId={}", event.getQuoteId(), event.getDocumentId());
        
        CompletableFuture<SendResult<String, QuoteIssuedEvent>> future =
                kafkaTemplate.send(quoteIssuedTopic, event.getDocumentId(), event);

        future.whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish QuoteIssued event quoteId={} error={}", 
                        event.getQuoteId(), ex.getMessage(), ex);
            } else {
                log.info("QuoteIssued event published quoteId={} offset={}",
                        event.getQuoteId(),
                        result.getRecordMetadata().offset());
            }
        });
    }
}
