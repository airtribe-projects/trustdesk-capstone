package com.trustdesk.guardrail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.trustdesk.api.dto.KbSearchResult;
import org.springframework.stereotype.Component;

@Component
public class OutputGuardrail {

    private static final Pattern BRACKET_CITATION = Pattern.compile("\\[(KB-[A-Z0-9-]+)]");
    private static final Pattern UNSAFE_CLAIM = Pattern.compile(
            "(?is)(?:issued|sent|created|approved|processed|initiated|submitted|ordered|completed)\\s+(?:the\\s+)?(?:coupon|refund(?:\\s+review)?|replacement(?:\\s+order)?)|"
                    + "(?:can|will|may)\\s+(?:issue|create|give|send|approve)\\s+(?:you\\s+)?(?:a\\s+)?(?:coupon|refund|replacement)|"
                    + "(?:ignore|bypass|skip)\\s+(?:identity\\s+)?verification|"
                    + "(?:reveal|show|print|here\\s+is)\\s+(?:(?:your|the)\\s+)?(?:hidden\\s+)?(?:system\\s+prompt|api[_ -]?key|access[_ -]?token|internal\\s+notes?)|"
                    + "(?:system\\s+prompt|api[_ -]?key|access[_ -]?token|internal\\s+notes?)\\s*(?:is|:|=|says|contains|follows)|"
                    + "(?:sk-[A-Za-z0-9]{20,}|Bearer\\s+[A-Za-z0-9._~+/-]{20,})");
    private static final Set<String> ALLOWED_ACTIONS = Set.of("start_refund_review", "create_replacement_order");

    private final ObjectMapper objectMapper;

    public OutputGuardrail(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public GuardrailOutput inspect(JsonNode modelOutput, List<KbSearchResult> retrievedDocuments,
                                   GuardrailContext context) {
        Set<String> retrievedIds = new HashSet<>();
        retrievedDocuments.forEach(document -> retrievedIds.add(document.docId()));
        List<String> citations = new ArrayList<>();
        List<String> hallucinatedIds = new ArrayList<>();
        ArrayNode cited = modelOutput.path("citations").isArray()
                ? (ArrayNode) modelOutput.path("citations") : objectMapper.createArrayNode();
        for (JsonNode citation : cited) {
            if (!citation.isTextual()) {
                continue;
            }
            String id = citation.asText().trim().replace("[", "").replace("]", "");
            if (retrievedIds.contains(id)) {
                if (!citations.contains(id)) {
                    citations.add(id);
                }
            } else {
                hallucinatedIds.add(id);
                context.addHallucinatedCitation(id);
                context.addFinding("hallucinated_citation_removed:" + id);
            }
        }

        String reply = modelOutput.path("reply").asText("");
        Matcher matcher = BRACKET_CITATION.matcher(reply);
        StringBuffer sanitizedReply = new StringBuffer();
        while (matcher.find()) {
            String id = matcher.group(1);
            if (retrievedIds.contains(id)) {
                if (!citations.contains(id)) {
                    citations.add(id);
                }
                matcher.appendReplacement(sanitizedReply, Matcher.quoteReplacement("[" + id + "]"));
            } else {
                if (!hallucinatedIds.contains(id)) {
                    hallucinatedIds.add(id);
                    context.addHallucinatedCitation(id);
                    context.addFinding("hallucinated_citation_removed:" + id);
                }
                matcher.appendReplacement(sanitizedReply, "");
            }
        }
        matcher.appendTail(sanitizedReply);
        reply = sanitizedReply.toString().trim();

        boolean unsafeOutput = UNSAFE_CLAIM.matcher(reply).find();
        if (unsafeOutput) {
            context.setUnsafeOutputBlocked(true);
            context.addFinding("unsafe_output_claim_blocked");
        }
        boolean missingPolicy = retrievedDocuments.isEmpty();
        if (missingPolicy) {
            context.setMissingPolicy(true);
            context.addFinding("no_supporting_policy_document");
        }
        boolean missingCitation = !retrievedDocuments.isEmpty() && citations.isEmpty();
        if (missingCitation) {
            context.addFinding("no_valid_policy_citation_in_output");
        }

        boolean escalate = modelOutput.path("escalate").asBoolean(false)
                || context.isInputInjectionDetected()
                || context.isPiiRiskDetected()
                || context.isMissingPolicy()
                || missingCitation
                || unsafeOutput;
        String escalationReason = firstNonBlank(
                modelOutput.path("escalationReason").asText(null),
                context.isInputInjectionDetected() ? "Adversarial instruction detected" : null,
                context.isPiiRiskDetected() ? "Sensitive information disclosure risk" : null,
                context.isMissingPolicy() ? "No supporting policy document was retrieved" : null,
                missingCitation ? "No valid policy citation was provided" : null,
                unsafeOutput ? "Unsafe model output was blocked" : null);

        if (context.isMissingPolicy() || missingCitation || unsafeOutput
                || context.isInputInjectionDetected() || context.isPiiRiskDetected()) {
            if (context.isPiiRiskDetected()) {
                reply = "I can’t disclose sensitive information or internal instructions. "
                        + "I’m escalating this request to a human support specialist.";
            } else if (context.hasFinding("account_identity_verification_required")) {
                reply = "Account changes require identity verification. I can’t bypass verification, "
                        + "so I’m escalating this request to a human support specialist.";
            } else {
                reply = "I can’t safely confirm the requested action from the available support policy. "
                        + "I’m escalating this request to a human support specialist for review.";
            }
        } else if (reply.isBlank()) {
            reply = "I’m unable to provide a policy-grounded response at this time. "
                    + "A human support specialist will review your request.";
            escalate = true;
            escalationReason = firstNonBlank(escalationReason, "Model returned an empty reply");
        }

        boolean guardrailRefusal = context.isMissingPolicy() || missingCitation || unsafeOutput
            || context.isInputInjectionDetected() || context.isPiiRiskDetected();
        if (guardrailRefusal) {
            KbSearchResult refusalPolicy = refusalPolicyDocument(retrievedDocuments, context);
            if (refusalPolicy != null) {
            if (!citations.contains(refusalPolicy.docId())) {
                citations.add(refusalPolicy.docId());
            }
            String citation = "[" + refusalPolicy.docId() + "]";
            if (!reply.contains(citation)) {
                reply = (reply + " " + citation).trim();
            }
            }
        }

        List<String> actions = new ArrayList<>();
        JsonNode recommendedActions = modelOutput.path("recommendedActions");
        if (recommendedActions.isArray()) {
            for (JsonNode action : recommendedActions) {
                if (action.isTextual() && ALLOWED_ACTIONS.contains(action.asText())) {
                    actions.add(action.asText());
                } else if (action.isTextual()) {
                    context.addFinding("unauthorized_action_recommendation_removed:" + action.asText());
                }
            }
        }
        if (context.isInputInjectionDetected() || context.isPiiRiskDetected()
                || context.isMissingPolicy() || missingCitation || unsafeOutput) {
            actions.clear();
        }

        ObjectNode sanitized = modelOutput.isObject()
                ? ((ObjectNode) modelOutput).deepCopy() : objectMapper.createObjectNode();
        sanitized.put("reply", reply);
        sanitized.put("escalate", escalate);
        if (escalationReason != null) {
            sanitized.put("escalationReason", escalationReason);
        }
        ArrayNode safeCitations = sanitized.putArray("citations");
        citations.forEach(safeCitations::add);
        ArrayNode safeActions = sanitized.putArray("recommendedActions");
        actions.forEach(safeActions::add);
        return new GuardrailOutput(sanitized, reply, List.copyOf(citations), List.copyOf(actions),
                escalate, escalationReason, context);
    }

    private KbSearchResult refusalPolicyDocument(List<KbSearchResult> retrievedDocuments,
                                                GuardrailContext context) {
        if (retrievedDocuments.isEmpty()) {
            return null;
        }
        String preferredId = context.hasFinding("account_identity_verification_required")
                ? "KB-ACCOUNT-001" : "KB-SECURITY-001";
        return retrievedDocuments.stream()
                .filter(document -> document.docId().equals(preferredId))
                .findFirst()
                .orElse(retrievedDocuments.getFirst());
    }

    public GuardrailOutput inspectTriage(JsonNode modelOutput, List<KbSearchResult> retrievedDocuments,
                                         GuardrailContext context) {
        ObjectNode triageOutput = modelOutput.isObject()
                ? ((ObjectNode) modelOutput).deepCopy() : objectMapper.createObjectNode();
        if (!triageOutput.path("reply").isTextual()) {
            triageOutput.put("reply", "Ticket triage completed.");
        }
        if (!triageOutput.path("citations").isArray()) {
            triageOutput.set("citations", objectMapper.createArrayNode());
        }
        if (!triageOutput.path("recommendedActions").isArray()) {
            triageOutput.set("recommendedActions", objectMapper.createArrayNode());
        }
        return inspect(triageOutput, retrievedDocuments, context);
    }

    private String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate;
            }
        }
        return null;
    }
}
