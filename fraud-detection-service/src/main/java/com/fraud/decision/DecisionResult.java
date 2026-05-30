package com.fraud.decision;

import com.fraud.dto.ScoreResponse;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DecisionResult {
    private Decision decision;
    private DecisionLayer layer;
    private Double fraudScore;
    private String blockedReason;
    private ScoreResponse mlResponse;

    public static DecisionResult ruleBlock(String reason) {
        return new DecisionResult(Decision.BLOCK, DecisionLayer.RULE, null, reason, null);
    }

    public static DecisionResult fromMl(ScoreResponse response, Decision decision, String reason) {
        return new DecisionResult(decision, DecisionLayer.ML,
                response != null ? response.fraudScore() : null, reason, response);
    }

    public static DecisionResult fallbackReview(String reason) {
        return new DecisionResult(Decision.REVIEW, DecisionLayer.COMBINED, null, reason, null);
    }
}
