package com.trustdesk.config;

import com.trustdesk.api.dto.EvalRunResponse;
import com.trustdesk.service.EvalRunnerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "eval.run-and-exit", havingValue = "true")
public class EvalCommandLineRunner {

    private static final Logger LOGGER = LoggerFactory.getLogger(EvalCommandLineRunner.class);

    private final EvalRunnerService evalRunnerService;
    private final ApplicationContext applicationContext;

    public EvalCommandLineRunner(EvalRunnerService evalRunnerService, ApplicationContext applicationContext) {
        this.evalRunnerService = evalRunnerService;
        this.applicationContext = applicationContext;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void runEvaluationAndExit() {
        var run = evalRunnerService.createRun();
        EvalRunResponse result = evalRunnerService.runSynchronously(run.getId());
        int exitCode = "COMPLETED".equals(result.status())
                && result.summaryReport().path("passedCases").asInt() == result.totalCases() ? 0 : 1;
        LOGGER.info("Evaluation run {} completed with status {}: {}",
                result.evalRunId(), result.status(), result.summaryReport().toPrettyString());
        System.exit(SpringApplication.exit(applicationContext, () -> exitCode));
    }
}
