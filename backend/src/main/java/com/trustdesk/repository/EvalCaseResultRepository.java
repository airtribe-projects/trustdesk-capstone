package com.trustdesk.repository;

import java.util.List;
import java.util.UUID;

import com.trustdesk.domain.EvalCaseResult;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvalCaseResultRepository extends JpaRepository<EvalCaseResult, UUID> {

    List<EvalCaseResult> findByEvalRun_IdOrderByCaseIdAsc(UUID evalRunId);
}
