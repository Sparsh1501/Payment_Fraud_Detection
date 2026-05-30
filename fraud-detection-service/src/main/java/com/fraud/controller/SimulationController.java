package com.fraud.controller;

import com.fraud.decision.DecisionOrchestrator;
import com.fraud.dto.FraudDecisionEvent;
import com.fraud.dto.PaymentEvent;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/simulate")
@Tag(name = "Simulation", description = "Synchronous end-to-end pipeline tester")
public class SimulationController {

    private final DecisionOrchestrator orchestrator;

    public SimulationController(DecisionOrchestrator orchestrator) {
        this.orchestrator = orchestrator;
    }

    @PostMapping
    @Operation(summary = "Run a payment event through the full pipeline synchronously")
    public FraudDecisionEvent simulate(@RequestBody PaymentEvent event) {
        // Defensive defaults for fields the simulator might omit.
        PaymentEvent normalised = new PaymentEvent(
                event.eventId() != null ? event.eventId() : UUID.randomUUID().toString(),
                event.transactionId() != null ? event.transactionId() : UUID.randomUUID().toString(),
                event.merchantId(),
                event.amount(),
                event.currency() != null ? event.currency() : "INR",
                event.paymentMethod() != null ? event.paymentMethod() : "CARD",
                event.cardBin(),
                event.cardLast4(),
                event.cardCountry(),
                event.ipAddress(),
                event.deviceId(),
                event.userAgent(),
                event.billingCountry(),
                event.shippingCountry(),
                event.customerEmail(),
                event.customerPhone(),
                event.isNewCustomer(),
                event.accountAgeDays(),
                event.timestamp() != null ? event.timestamp() : Instant.now()
        );
        return orchestrator.process(normalised);
    }
}
