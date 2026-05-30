package com.fraud.controller;

import com.fraud.dto.TransactionDto;
import com.fraud.entity.TransactionEntity;
import com.fraud.repository.TransactionRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Paginated transaction history")
public class TransactionController {

    private final TransactionRepository repository;

    public TransactionController(TransactionRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public Page<TransactionDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        if (size > 200) size = 200;
        return repository.findAllByOrderByCreatedAtDesc(PageRequest.of(page, size))
                .map(this::toDto);
    }

    private TransactionDto toDto(TransactionEntity t) {
        return new TransactionDto(
                t.getTransactionId(),
                t.getMerchantId(),
                t.getAmount(),
                t.getCurrency(),
                t.getPaymentMethod(),
                t.getFraudScore(),
                t.getDecision(),
                t.getDecisionLayer(),
                t.getBlockedReason(),
                t.getProcessingLatencyMs(),
                t.getCreatedAt()
        );
    }
}
