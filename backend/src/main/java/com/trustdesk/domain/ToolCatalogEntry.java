package com.trustdesk.domain;

import java.math.BigDecimal;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "tool_catalog")
public class ToolCatalogEntry {

    @Id
    @Column(name = "tool_name")
    private String toolName;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "risk_level", nullable = false)
    private String riskLevel;

    @Column(name = "requires_human_approval", nullable = false)
    private boolean requiresHumanApproval;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "allowed_categories", nullable = false, columnDefinition = "jsonb")
    private JsonNode allowedCategories;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "required_fields", nullable = false, columnDefinition = "jsonb")
    private JsonNode requiredFields;

    @Column(name = "max_amount_inr", precision = 12, scale = 2)
    private BigDecimal maxAmountInr;

    protected ToolCatalogEntry() {
    }

    public ToolCatalogEntry(String toolName, String description, String riskLevel,
                            boolean requiresHumanApproval, JsonNode allowedCategories,
                            JsonNode requiredFields, BigDecimal maxAmountInr) {
        this.toolName = toolName;
        this.description = description;
        this.riskLevel = riskLevel;
        this.requiresHumanApproval = requiresHumanApproval;
        this.allowedCategories = allowedCategories;
        this.requiredFields = requiredFields;
        this.maxAmountInr = maxAmountInr;
    }

    public String getToolName() {
        return toolName;
    }

    public String getDescription() {
        return description;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public boolean isRequiresHumanApproval() {
        return requiresHumanApproval;
    }

    public JsonNode getAllowedCategories() {
        return allowedCategories;
    }

    public JsonNode getRequiredFields() {
        return requiredFields;
    }

    public BigDecimal getMaxAmountInr() {
        return maxAmountInr;
    }
}
