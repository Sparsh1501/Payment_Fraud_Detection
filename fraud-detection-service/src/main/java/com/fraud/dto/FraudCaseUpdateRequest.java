package com.fraud.dto;

import com.fraud.entity.CaseStatus;
import jakarta.validation.constraints.NotNull;

public record FraudCaseUpdateRequest(
        @NotNull CaseStatus status,
        String analystNotes
) {
}
