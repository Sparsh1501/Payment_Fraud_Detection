package com.fraud.controller;

import com.fraud.analytics.AnalyticsService;
import com.fraud.dto.AnalyticsSummaryDto;
import com.fraud.dto.MerchantFraudDto;
import com.fraud.dto.ModelPerformanceDto;
import com.fraud.dto.TimeseriesPointDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Fraud analytics and live KPIs")
public class AnalyticsController {

    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) {
        this.service = service;
    }

    @GetMapping("/summary")
    @Operation(summary = "Today's fraud summary KPIs")
    public AnalyticsSummaryDto summary() {
        return service.summary();
    }

    @GetMapping("/timeseries")
    @Operation(summary = "Hourly fraud rate over the last N days (default 7)")
    public List<TimeseriesPointDto> timeseries(@RequestParam(defaultValue = "7") int days) {
        return service.timeseries(days);
    }

    @GetMapping("/top-merchants")
    @Operation(summary = "Merchants with the highest fraud counts")
    public List<MerchantFraudDto> topMerchants(@RequestParam(defaultValue = "10") int limit) {
        return service.topMerchants(limit);
    }

    @GetMapping("/model-performance")
    @Operation(summary = "Live model precision/recall from confirmed cases")
    public ModelPerformanceDto modelPerformance() {
        return service.modelPerformance();
    }
}
