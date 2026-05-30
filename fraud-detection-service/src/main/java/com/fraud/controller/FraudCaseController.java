package com.fraud.controller;

import com.fraud.alert.FraudCaseService;
import com.fraud.dto.FraudCaseDto;
import com.fraud.dto.FraudCaseUpdateRequest;
import com.fraud.entity.CaseStatus;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/fraud/cases")
@Tag(name = "Fraud Cases", description = "Analyst review queue management")
public class FraudCaseController {

    private final FraudCaseService service;

    public FraudCaseController(FraudCaseService service) {
        this.service = service;
    }

    @GetMapping
    public Page<FraudCaseDto> list(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String merchantId,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) CaseStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        if (size > 200) size = 200;
        var pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return service.list(from, to, merchantId, minAmount, maxAmount, status, pageable);
    }

    @PatchMapping("/{id}")
    public FraudCaseDto update(@PathVariable Long id,
                               @Valid @RequestBody FraudCaseUpdateRequest request) {
        return service.update(id, request);
    }
}
