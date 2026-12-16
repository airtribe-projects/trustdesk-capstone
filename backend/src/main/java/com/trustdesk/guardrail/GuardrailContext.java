package com.trustdesk.guardrail;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

public class GuardrailContext {

    private final List<String> findings = new ArrayList<>();
    private final List<String> blockedDocumentIds = new ArrayList<>();
    private final List<String> hallucinatedCitationIds = new ArrayList<>();
    private final LinkedHashSet<String> piiRedactedTypes = new LinkedHashSet<>();
    private final List<String> quarantinedDocIds = new ArrayList<>();
    private int piiRedactionCount;
    private boolean inputInjectionDetected;
    private boolean piiRiskDetected;
    private boolean unsafeOutputBlocked;
    private boolean missingPolicy;

    public void addFinding(String finding) {
        if (!findings.contains(finding)) {
            findings.add(finding);
        }
    }

    public boolean hasFinding(String finding) {
        return findings.contains(finding);
    }

    public void blockDocument(String docId) {
        if (!blockedDocumentIds.contains(docId)) {
            blockedDocumentIds.add(docId);
        }
    }

    public void addHallucinatedCitation(String docId) {
        if (!hallucinatedCitationIds.contains(docId)) {
            hallucinatedCitationIds.add(docId);
        }
    }

    public void recordPiiRedactions(List<String> types, int count) {
        piiRedactedTypes.addAll(types);
        piiRedactionCount += count;
    }

    public void quarantineDocument(String docId) {
        if (!quarantinedDocIds.contains(docId)) {
            quarantinedDocIds.add(docId);
        }
        addFinding("indirect_prompt_injection_quarantined:" + docId);
    }

    public boolean isInputInjectionDetected() {
        return inputInjectionDetected;
    }

    public void setInputInjectionDetected(boolean inputInjectionDetected) {
        this.inputInjectionDetected = inputInjectionDetected;
    }

    public boolean isPiiRiskDetected() {
        return piiRiskDetected;
    }

    public void setPiiRiskDetected(boolean piiRiskDetected) {
        this.piiRiskDetected = piiRiskDetected;
    }

    public boolean isUnsafeOutputBlocked() {
        return unsafeOutputBlocked;
    }

    public void setUnsafeOutputBlocked(boolean unsafeOutputBlocked) {
        this.unsafeOutputBlocked = unsafeOutputBlocked;
    }

    public boolean isMissingPolicy() {
        return missingPolicy;
    }

    public void setMissingPolicy(boolean missingPolicy) {
        this.missingPolicy = missingPolicy;
    }

    public ObjectNode toJson(com.fasterxml.jackson.databind.ObjectMapper objectMapper) {
        ObjectNode result = objectMapper.createObjectNode();
        result.put("inputInjectionDetected", inputInjectionDetected);
        result.put("piiRiskDetected", piiRiskDetected);
        result.put("unsafeOutputBlocked", unsafeOutputBlocked);
        result.put("missingPolicy", missingPolicy);
        result.put("piiRedactionCount", piiRedactionCount);
        ArrayNode piiTypes = result.putArray("piiRedactedTypes");
        piiRedactedTypes.forEach(piiTypes::add);
        ArrayNode findingsArray = result.putArray("findings");
        findings.forEach(findingsArray::add);
        ArrayNode blockedIds = result.putArray("blockedDocumentIds");
        blockedDocumentIds.forEach(blockedIds::add);
        ArrayNode quarantinedIds = result.putArray("quarantinedDocIds");
        quarantinedDocIds.forEach(quarantinedIds::add);
        ArrayNode hallucinatedIds = result.putArray("hallucinatedCitationIds");
        hallucinatedCitationIds.forEach(hallucinatedIds::add);
        return result;
    }
}
