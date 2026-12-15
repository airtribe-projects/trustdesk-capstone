package com.trustdesk.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trustdesk.domain.AiJob;

public interface AiJobRepository extends JpaRepository<AiJob, UUID> {
}
