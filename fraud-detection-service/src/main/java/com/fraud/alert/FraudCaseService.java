package com.fraud.alert;

import com.fraud.dto.FraudCaseDto;
import com.fraud.dto.FraudCaseUpdateRequest;
import com.fraud.entity.CaseStatus;
import com.fraud.entity.FraudCaseEntity;
import com.fraud.exception.NotFoundException;
import com.fraud.repository.FraudCaseRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class FraudCaseService {

    private final FraudCaseRepository repository;

    public FraudCaseService(FraudCaseRepository repository) {
        this.repository = repository;
    }

    public Page<FraudCaseDto> list(Instant from, Instant to, String merchantId,
                                   BigDecimal minAmount, BigDecimal maxAmount,
                                   CaseStatus status, Pageable pageable) {
        Specification<FraudCaseEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
            }
            if (merchantId != null && !merchantId.isBlank()) {
                predicates.add(cb.equal(root.get("merchantId"), merchantId));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return repository.findAll(spec, pageable).map(this::toDto);
    }

    @Transactional
    public FraudCaseDto update(Long id, FraudCaseUpdateRequest request) {
        FraudCaseEntity entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Case " + id + " not found"));
        entity.setStatus(request.status());
        if (request.analystNotes() != null) {
            entity.setAnalystNotes(request.analystNotes());
        }
        if (request.status() == CaseStatus.CONFIRMED_FRAUD
                || request.status() == CaseStatus.FALSE_POSITIVE) {
            entity.setResolvedAt(Instant.now());
        }
        return toDto(repository.save(entity));
    }

    private FraudCaseDto toDto(FraudCaseEntity e) {
        return new FraudCaseDto(
                e.getId(),
                e.getTransactionId(),
                e.getMerchantId(),
                e.getAmount(),
                e.getFraudScore(),
                e.getStatus(),
                e.getAnalystNotes(),
                e.getCreatedAt(),
                e.getResolvedAt()
        );
    }
}
