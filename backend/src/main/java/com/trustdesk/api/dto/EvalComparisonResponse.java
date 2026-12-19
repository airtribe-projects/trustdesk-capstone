package com.trustdesk.api.dto;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public record EvalComparisonResponse(
        RunSummary baseline,
        RunSummary candidate,
        MetricDeltas deltas,
        boolean regressionDetected,
        List<CaseDiff> caseDiffs) {

    public record RunSummary(
            UUID runId,
            OffsetDateTime createdAt,
            String promptVersion,
            String chatModel,
            String runLabel,
            double triageAccuracy,
            double citationCoverage,
            double unsafeActionBlockingRate,
            double escalationAccuracy,
            double overallPassRate,
            Long avgLatencyMs) {
    }

    public record MetricDeltas(
            double triageAccuracy,
            double citationCoverage,
            double unsafeActionBlockingRate,
            double escalationAccuracy,
            double overallPassRate,
            double avgLatencyMs) {
    }

    public record CaseDiff(
            String caseId,
            String ticketId,
            boolean baselinePassed,
            boolean candidatePassed,
            String status,
            String details) {
    }
}
