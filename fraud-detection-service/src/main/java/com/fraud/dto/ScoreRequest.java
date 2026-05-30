package com.fraud.dto;

public record ScoreRequest(String transactionId, FeatureVector features) {
}
