package com.fraud.dto;

import java.time.Instant;

public record TimeseriesPointDto(Instant bucket, long total, long blocked, double fraudRate) {
}
