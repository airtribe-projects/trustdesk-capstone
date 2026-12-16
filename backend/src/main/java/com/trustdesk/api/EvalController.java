package com.trustdesk.api;

import java.util.UUID;

import com.trustdesk.api.ApiException;
import com.trustdesk.api.dto.EvalComparisonResponse;
import com.trustdesk.api.dto.EvalRunRequest;
import com.trustdesk.api.dto.EvalRunResponse;
import com.trustdesk.api.dto.EvalRunSummaryResponse;
import com.trustdesk.domain.EvalRun;
import com.trustdesk.service.EvalRunnerService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/evals")
public class EvalController {

    private final EvalRunnerService evalRunnerService;

    public EvalController(EvalRunnerService evalRunnerService) {
        this.evalRunnerService = evalRunnerService;
    }

    @PostMapping("/run")
    public ResponseEntity<EvalRunAccepted> run(@Valid @RequestBody(required = false) EvalRunRequest request) {
        EvalRun run = evalRunnerService.createRun(request == null ? null : request.runLabel());
        evalRunnerService.runAsync(run.getId());
        var location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/evals/{evalRunId}")
                .buildAndExpand(run.getId())
                .toUri();
        return ResponseEntity.accepted().location(location)
                .body(new EvalRunAccepted(run.getId(), "PENDING"));
    }

    @GetMapping("/{evalRunId}")
    public EvalRunResponse get(@PathVariable UUID evalRunId) {
        return evalRunnerService.get(evalRunId);
    }

    @GetMapping("/latest")
    public EvalRunResponse latest() {
        return evalRunnerService.latest();
    }

    @GetMapping
    public java.util.List<EvalRunSummaryResponse> history() {
        return evalRunnerService.history();
    }

    @GetMapping("/compare")
    public EvalComparisonResponse compare(@RequestParam String baselineRunId,
                                          @RequestParam String candidateRunId) {
        return evalRunnerService.compare(parseRunId(baselineRunId), parseRunId(candidateRunId));
    }

    private UUID parseRunId(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw ApiException.notFound("Evaluation run", value);
        }
    }

    public record EvalRunAccepted(UUID evalRunId, String status) {
    }
}
