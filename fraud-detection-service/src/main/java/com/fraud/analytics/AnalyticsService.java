package com.fraud.analytics;

import com.fraud.dto.AnalyticsSummaryDto;
import com.fraud.dto.MerchantFraudDto;
import com.fraud.dto.ModelPerformanceDto;
import com.fraud.dto.TimeseriesPointDto;
import com.fraud.entity.CaseStatus;
import com.fraud.repository.FraudCaseRepository;
import com.fraud.repository.TransactionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
public class AnalyticsService {

    private final TransactionRepository txRepo;
    private final FraudCaseRepository caseRepo;

    public AnalyticsService(TransactionRepository txRepo, FraudCaseRepository caseRepo) {
        this.txRepo = txRepo;
        this.caseRepo = caseRepo;
    }

    public AnalyticsSummaryDto summary() {
        Instant since = Instant.now().truncatedTo(ChronoUnit.DAYS);
        long total = txRepo.countByCreatedAtAfter(since);
        long blocked = txRepo.countByDecisionAndCreatedAtAfter("BLOCK", since);
        long review = txRepo.countByDecisionAndCreatedAtAfter("REVIEW", since);
        long allow = total - blocked - review;
        double rate = total == 0 ? 0.0 : ((double) (blocked + review) / total) * 100.0;
        BigDecimal saved = txRepo.sumBlockedAmountSince(since);
        if (saved == null) {
            saved = BigDecimal.ZERO;
        }
        return new AnalyticsSummaryDto(total, blocked, review, allow,
                Math.round(rate * 100.0) / 100.0, saved);
    }

    public List<TimeseriesPointDto> timeseries(int days) {
        Instant since = Instant.now().minus(days, ChronoUnit.DAYS);
        List<TransactionRepository.TimeseriesView> rows = txRepo.fraudRateByHour(since);
        List<TimeseriesPointDto> out = new ArrayList<>(rows.size());
        for (var r : rows) {
            double rate = r.getTotal() == 0 ? 0.0 : ((double) r.getBlocked() / r.getTotal()) * 100.0;
            out.add(new TimeseriesPointDto(r.getBucket(), r.getTotal(), r.getBlocked(),
                    Math.round(rate * 100.0) / 100.0));
        }
        return out;
    }

    public List<MerchantFraudDto> topMerchants(int limit) {
        Instant since = Instant.now().minus(7, ChronoUnit.DAYS);
        var rows = txRepo.topMerchantsByFraud(since, PageRequest.of(0, limit));
        List<MerchantFraudDto> out = new ArrayList<>(rows.size());
        for (var r : rows) {
            double rate = r.getTotal() == 0 ? 0.0 : ((double) r.getBlocked() / r.getTotal()) * 100.0;
            out.add(new MerchantFraudDto(r.getMerchantId(), r.getTotal(), r.getBlocked(),
                    Math.round(rate * 100.0) / 100.0));
        }
        return out;
    }

    public ModelPerformanceDto modelPerformance() {
        long confirmed = caseRepo.countByStatus(CaseStatus.CONFIRMED_FRAUD);
        long falsePositive = caseRepo.countByStatus(CaseStatus.FALSE_POSITIVE);
        long pending = caseRepo.countByStatus(CaseStatus.PENDING_REVIEW);

        long resolved = confirmed + falsePositive;
        double precision = resolved == 0 ? 0.0 : (double) confirmed / resolved;

        // Live recall is computed from cases since not all transactions get
        // ground-truth labels. This proxy measures recall over reviewed cases.
        double recall = (confirmed + pending) == 0
                ? 0.0
                : (double) confirmed / (confirmed + pending);

        return new ModelPerformanceDto(confirmed, falsePositive, pending,
                Math.round(precision * 10000.0) / 10000.0,
                Math.round(recall * 10000.0) / 10000.0);
    }
}
