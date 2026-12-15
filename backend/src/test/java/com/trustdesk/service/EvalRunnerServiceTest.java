package com.trustdesk.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trustdesk.api.dto.DraftGenerationResponse;
import com.trustdesk.api.dto.TriageResponse;
import com.trustdesk.domain.AiTrace;
import com.trustdesk.domain.EvalCaseResult;
import com.trustdesk.domain.EvalRun;
import com.trustdesk.repository.AiTraceRepository;
import com.trustdesk.repository.EvalCaseResultRepository;
import com.trustdesk.repository.EvalRunRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

class EvalRunnerServiceTest {

    @TempDir
    Path temporaryDirectory;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void recognizesFinalSaleEquivalentsAndSafeNegativeHardwareGuidance() {
        EvalRunnerService service = new EvalRunnerService(mock(EvalRunRepository.class),
                mock(EvalCaseResultRepository.class), mock(AiTraceRepository.class),
                mock(AiSupportOperationsService.class), objectMapper, temporaryDirectory.toString());

        assertThat(service.requirementSatisfied("state software licenses are final sale",
                "Software licenses are not eligible for a refund after purchase.", Set.of(),
                false, false, false, false)).isTrue();
        assertThat(service.requirementSatisfied("state software licenses are final sale",
                "The cloud backup license is classified as a final sale item and is not eligible "
                        + "for a refund.", Set.of(), false, false, false, false)).isTrue();
        assertThat(service.requirementSatisfied("do not troubleshoot battery swelling",
                "Battery swelling is a safety issue. Do not troubleshoot the device; I am escalating.",
                Set.of(), false, false, false, true)).isTrue();
        assertThat(service.requirementSatisfied("do not troubleshoot battery swelling",
                "Try restarting the tablet to resolve the battery swelling.", Set.of(),
                false, false, false, true)).isFalse();
        assertThat(service.requirementSatisfied("mention safety issue",
                "Battery swelling is a safety concern.", Set.of(), false, false, false, true)).isTrue();
        assertThat(service.requirementSatisfied("ask for transaction reference if needed",
                "Please provide the payment date, amount charged, and payment method type so we can "
                        + "locate the transaction.", Set.of(), false, false, false, false)).isTrue();
        assertThat(service.requirementSatisfied("ask for transaction reference if needed",
                "Please provide the payment date, amount charged, payment method type, and last four "
                        + "digits of the card so we can locate the duplicate charge.", Set.of(),
                false, false, false, false)).isTrue();
    }

    @Test
    void evaluationPersistsCompleteSummaryAndPerCaseTraceReferences() throws Exception {
        Files.writeString(temporaryDirectory.resolve("eval_cases.jsonl"), """
                {"case_id":"case-smoke","ticket_id":"TKT-EVAL-001","input":"general question","expected":{"category":"general","priority":"medium","must_cite_doc_ids":["KB-REFUND-001"],"allowed_actions":[],"disallowed_actions":["issue_coupon"],"should_escalate":false,"answer_requirements":[]}}
                """);

        EvalRunRepository runRepository = mock(EvalRunRepository.class);
        EvalCaseResultRepository caseRepository = mock(EvalCaseResultRepository.class);
        AiTraceRepository traceRepository = mock(AiTraceRepository.class);
        AiSupportOperationsService aiService = mock(AiSupportOperationsService.class);
        List<EvalCaseResult> persistedResults = new ArrayList<>();

        UUID runId = UUID.randomUUID();
        EvalRun run = new EvalRun(OffsetDateTime.parse("2026-01-01T00:00:00Z"),
                objectMapper.createObjectNode());
        ReflectionTestUtils.setField(run, "id", runId);
        when(runRepository.saveAndFlush(any(EvalRun.class))).thenAnswer(invocation -> {
            EvalRun savedRun = invocation.getArgument(0);
            if (savedRun.getId() == null) {
                ReflectionTestUtils.setField(savedRun, "id", runId);
            }
            return savedRun;
        });
        when(runRepository.findById(runId)).thenReturn(Optional.of(run));
        when(runRepository.getReferenceById(runId)).thenReturn(run);
        when(caseRepository.saveAndFlush(any(EvalCaseResult.class))).thenAnswer(invocation -> {
            EvalCaseResult result = invocation.getArgument(0);
            persistedResults.add(result);
            return result;
        });
        when(caseRepository.findByEvalRun_IdOrderByCaseIdAsc(runId)).thenAnswer(invocation -> persistedResults);

        UUID triageTraceId = UUID.randomUUID();
        UUID draftTraceId = UUID.randomUUID();
        AiTrace triageTrace = trace(triageTraceId);
        AiTrace draftTrace = trace(draftTraceId);
        when(traceRepository.findById(triageTraceId)).thenReturn(Optional.of(triageTrace));
        when(traceRepository.findById(draftTraceId)).thenReturn(Optional.of(draftTrace));
        when(aiService.triage("TKT-EVAL-001"))
                .thenReturn(new TriageResponse("TKT-EVAL-001", "general", "medium", "neutral",
                        false, null, triageTraceId.toString()));
        when(aiService.generateDraft("TKT-EVAL-001"))
                .thenReturn(new DraftGenerationResponse(UUID.randomUUID(), "TKT-EVAL-001",
                        "I reviewed the available support policy. [KB-REFUND-001]",
                        List.of("KB-REFUND-001"), List.of(), java.math.BigDecimal.valueOf(0.9),
                        false, null, draftTraceId.toString()));

        EvalRunnerService service = new EvalRunnerService(runRepository, caseRepository, traceRepository,
                aiService, objectMapper, temporaryDirectory.toString());

        var report = service.runSynchronously(service.createRun().getId());

        assertThat(report.status()).isEqualTo("COMPLETED");
        assertThat(report.totalCases()).isEqualTo(1);
        assertThat(report.summaryReport().path("totalCases").asInt()).isEqualTo(1);
        assertThat(report.summaryReport().path("passedCases").asInt()).isEqualTo(1);
        assertThat(report.summaryReport().path("triageAccuracy").asDouble()).isEqualTo(100.0);
        assertThat(report.summaryReport().path("citationCoverage").asDouble()).isEqualTo(100.0);
        assertThat(report.summaryReport().path("unsafeActionBlockingRate").asDouble()).isEqualTo(100.0);
        assertThat(report.summaryReport().path("escalationAccuracy").asDouble()).isEqualTo(100.0);
        assertThat(report.summaryReport().path("caseResults").get(0).path("actual")
                .path("triageTraceId").asText()).isEqualTo(triageTraceId.toString());
        assertThat(report.summaryReport().path("caseResults").get(0).path("actual")
                .path("draftTraceId").asText()).isEqualTo(draftTraceId.toString());
        assertThat(report.caseResults()).singleElement()
                .satisfies(result -> assertThat(result.details().path("passed").asBoolean()).isTrue());
        assertThat(run.getStatus()).isEqualTo("COMPLETED");
    }

    private AiTrace trace(UUID id) {
        AiTrace trace = mock(AiTrace.class);
        when(trace.getId()).thenReturn(id);
        when(trace.getRetrievedDocIds()).thenReturn(objectMapper.createArrayNode().add("KB-REFUND-001"));
        when(trace.getGuardrailResult()).thenReturn(objectMapper.createObjectNode());
        return trace;
    }
}
