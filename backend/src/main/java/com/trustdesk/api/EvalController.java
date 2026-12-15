package com.trustdesk.api;

import java.util.UUID;

import com.trustdesk.api.dto.EvalRunResponse;
import com.trustdesk.domain.EvalRun;
import com.trustdesk.service.EvalRunnerService;
import org.springframework.http.ResponseEntity;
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
    public ResponseEntity<EvalRunAccepted> run() {
        EvalRun run = evalRunnerService.createRun();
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

    public record EvalRunAccepted(UUID evalRunId, String status) {
    }
}
