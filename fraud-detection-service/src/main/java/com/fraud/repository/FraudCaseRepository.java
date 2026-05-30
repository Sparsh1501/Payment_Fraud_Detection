package com.fraud.repository;

import com.fraud.entity.CaseStatus;
import com.fraud.entity.FraudCaseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface FraudCaseRepository
        extends JpaRepository<FraudCaseEntity, Long>, JpaSpecificationExecutor<FraudCaseEntity> {

    long countByStatus(CaseStatus status);
}
