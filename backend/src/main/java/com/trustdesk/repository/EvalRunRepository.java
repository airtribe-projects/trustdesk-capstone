package com.trustdesk.repository;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import com.trustdesk.domain.EvalRun;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EvalRunRepository extends JpaRepository<EvalRun, UUID> {

    Optional<EvalRun> findTopByOrderByCreatedAtDesc();

    List<EvalRun> findTop20ByOrderByCreatedAtDesc();
}
