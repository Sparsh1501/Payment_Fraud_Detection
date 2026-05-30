package com.fraud.decision;

import com.fraud.dto.FraudDecisionEvent;
import com.fraud.dto.PaymentEvent;
import com.fraud.entity.CaseStatus;
import com.fraud.entity.FraudCaseEntity;
import com.fraud.entity.TransactionEntity;
import com.fraud.feature.IdempotencyService;
import com.fraud.producer.DecisionProducer;
import com.fraud.repository.FraudCaseRepository;
import com.fraud.repository.TransactionRepository;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * End-to-end orchestrator: applies the {@link DecisionEngine}, persists the
 * transaction + case rows, publishes the decision (+ alert) to Kafka, and
 * enforces idempotency so duplicate events don't double-decision.
 */
@Slf4j
@Service
public class DecisionOrchestrator {

    private final DecisionEngine engine;
    private final TransactionRepository transactionRepository;
    private final FraudCaseRepository caseRepository;
    private final DecisionProducer producer;
    private final IdempotencyService idempotency;

    public DecisionOrchestrator(DecisionEngine engine,
                                TransactionRepository transactionRepository,
                                FraudCaseRepository caseRepository,
                                DecisionProducer producer,
                                IdempotencyService idempotency) {
        this.engine = engine;
        this.transactionRepository = transactionRepository;
        this.caseRepository = caseRepository;
        this.producer = producer;
        this.idempotency = idempotency;
    }

    @Transactional
    public FraudDecisionEvent process(PaymentEvent event) {
        MDC.put("transactionId", event.transactionId());
        long start = System.nanoTime();
        try {
            // Idempotency: skip if we already decisioned this transaction.
            if (transactionRepository.existsByTransactionId(event.transactionId())
                    || !idempotency.claim(event.transactionId())) {
                log.info("Skipping duplicate transaction {}", event.transactionId());
                return loadExistingDecision(event);
            }

            DecisionEngine.DecisionContext ctx = engine.decide(event);
            DecisionResult result = ctx.result();
            long latencyMs = (System.nanoTime() - start) / 1_000_000L;

            persist(event, result, latencyMs);

            FraudDecisionEvent outbound = new FraudDecisionEvent(
                    event.transactionId(),
                    event.merchantId(),
                    event.amount(),
                    event.currency(),
                    event.paymentMethod(),
                    result.getDecision().name(),
                    result.getFraudScore(),
                    result.getLayer().name(),
                    result.getBlockedReason(),
                    latencyMs,
                    Instant.now()
            );
            producer.publishDecision(outbound);
            if (result.getDecision() == Decision.BLOCK || result.getDecision() == Decision.REVIEW) {
                producer.publishAlert(outbound);
            }
            MDC.put("decision", result.getDecision().name());
            log.info("Decision: {} layer={} score={} latencyMs={}",
                    result.getDecision(), result.getLayer(), result.getFraudScore(), latencyMs);
            return outbound;
        } finally {
            MDC.remove("transactionId");
            MDC.remove("decision");
        }
    }

    private FraudDecisionEvent loadExistingDecision(PaymentEvent event) {
        return transactionRepository.findByTransactionId(event.transactionId())
                .map(t -> new FraudDecisionEvent(
                        t.getTransactionId(),
                        t.getMerchantId(),
                        t.getAmount(),
                        t.getCurrency(),
                        t.getPaymentMethod(),
                        t.getDecision(),
                        t.getFraudScore(),
                        t.getDecisionLayer(),
                        t.getBlockedReason(),
                        t.getProcessingLatencyMs() == null ? 0 : t.getProcessingLatencyMs(),
                        t.getCreatedAt()))
                .orElseGet(() -> new FraudDecisionEvent(
                        event.transactionId(), event.merchantId(),
                        event.amount(), event.currency(), event.paymentMethod(),
                        "ALLOW", null, "COMBINED",
                        "duplicate-noop", 0, Instant.now()));
    }

    private void persist(PaymentEvent event, DecisionResult result, long latencyMs) {
        BigDecimal amount = event.amount() != null ? event.amount() : BigDecimal.ZERO;

        TransactionEntity tx = TransactionEntity.builder()
                .transactionId(event.transactionId())
                .merchantId(event.merchantId() == null ? "unknown" : event.merchantId())
                .amount(amount)
                .currency(event.currency() == null ? "INR" : event.currency())
                .paymentMethod(event.paymentMethod() == null ? "CARD" : event.paymentMethod())
                .fraudScore(result.getFraudScore())
                .decision(result.getDecision().name())
                .decisionLayer(result.getLayer().name())
                .blockedReason(result.getBlockedReason())
                .processingLatencyMs(latencyMs)
                .createdAt(Instant.now())
                .build();
        transactionRepository.save(tx);

        if (result.getDecision() == Decision.REVIEW) {
            FraudCaseEntity fraudCase = FraudCaseEntity.builder()
                    .transactionId(event.transactionId())
                    .merchantId(tx.getMerchantId())
                    .amount(amount)
                    .fraudScore(result.getFraudScore())
                    .status(CaseStatus.PENDING_REVIEW)
                    .createdAt(Instant.now())
                    .build();
            caseRepository.save(fraudCase);
        }
    }
}
