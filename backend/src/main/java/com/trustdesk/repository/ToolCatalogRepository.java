package com.trustdesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.trustdesk.domain.ToolCatalogEntry;

public interface ToolCatalogRepository extends JpaRepository<ToolCatalogEntry, String> {
}
