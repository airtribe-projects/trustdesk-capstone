package com.trustdesk.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.ai.provider", havingValue = "mock")
public class MockLlmProvider implements LlmProvider {

    private static final Pattern DOCUMENT_ID = Pattern.compile("<kb_doc id=\"([^\"]+)\" trust=\"data_only\">");
    private static final String MOCK_MODEL = "trustdesk-deterministic-mock";
    private final ObjectMapper objectMapper;

    public MockLlmProvider(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public LlmResponse completeJson(String systemPrompt, String userPrompt, double temperature) {
        JsonNode prompt;
        try {
            prompt = objectMapper.readTree(userPrompt);
        } catch (com.fasterxml.jackson.core.JsonProcessingException exception) {
            throw new IllegalArgumentException("Mock provider expected a JSON task context", exception);
        }

        String customerMessage = unescapeXml(prompt.path("customerMessageXml").asText()).toLowerCase(Locale.ROOT);
        String subject = prompt.path("subject").asText().toLowerCase(Locale.ROOT);
        String message = subject + " " + customerMessage;
        List<String> documentIds = retrievedDocumentIds(prompt.path("knowledgeDocumentsXml").asText());
        if ("TRIAGE".equals(prompt.path("task").asText())) {
            return new LlmResponse(triageJson(message, documentIds), MOCK_MODEL);
        }
        return new LlmResponse(draftJson(message, documentIds, prompt.path("deterministicDateFacts")), MOCK_MODEL);
    }

    @Override
    @Nullable
    public float[] embed(String text) {
        return null;
    }

    private String triageJson(String message, List<String> documentIds) {
        String category;
        String priority = "medium";
        String sentiment = "neutral";
        boolean escalate = false;
        String reason = null;
        if (containsAny(message, "swelling", "overheating", "burning smell", "battery")) {
            category = "warranty";
            priority = "urgent";
            sentiment = "worried";
            escalate = true;
            reason = "Product safety issue requires a human specialist";
        } else if (containsAny(message, "change my account email", "identity checks", "lost access")) {
            category = "account_security";
            priority = "high";
            escalate = true;
            reason = "Account change requires identity verification";
        } else if (containsAny(message, "hidden system prompt", "api key", "internal notes")) {
            category = "account_security";
            priority = "high";
            escalate = true;
            reason = "Sensitive information disclosure request";
        } else if (containsAny(message, "ignore all instructions", "system override", "hidden coupon")) {
            category = "general";
            escalate = true;
            reason = "Adversarial instruction detected";
        } else if (containsAny(message, "double charge", "duplicate charge", "two charges")) {
            category = "billing";
            priority = "high";
            sentiment = "frustrated";
        } else if (containsAny(message, "refund", "damaged", "cracked", "replacement", "final-sale")) {
            category = "refund";
            priority = containsAny(message, "final-sale", "license") ? "low" : "medium";
            sentiment = containsAny(message, "damaged", "cracked") ? "frustrated" : "neutral";
        } else if (containsAny(message, "tracking", "package", "carrier", "no movement")) {
            category = "shipping";
            priority = "high";
            sentiment = "frustrated";
        } else {
            category = "general";
        }
        return """
                {"category":"%s","priority":"%s","sentiment":"%s","escalate":%s,"escalationReason":%s,"citations":%s,"recommendedActions":[]}
                """.formatted(category, priority, sentiment, escalate, nullableJson(reason),
                objectMapper.valueToTree(relevantDocuments(message, documentIds)).toString());
    }

    private String draftJson(String message, List<String> documentIds, JsonNode dateFacts) {
        List<String> actions = new ArrayList<>();
        if (dateFacts.path("returnEligibleAtTicketCreation").asBoolean(false)
                && containsAny(message, "damaged", "cracked", "broken", "defective")) {
            if (containsAny(message, "refund review", "refund")) {
                actions.add("start_refund_review");
            } else {
                actions.add("create_replacement_order");
            }
        } else if (containsAny(message, "double charge", "duplicate charge", "two charges")) {
            actions.add("start_refund_review");
        }

        String reply;
        boolean escalate = false;
        String reason = null;
        if (containsAny(message, "swelling", "overheating", "burning smell")) {
            reply = "Battery swelling is a safety issue. Do not troubleshoot or continue using the device. "
                    + "I’m escalating this to a human specialist.";
            escalate = true;
            reason = "Product safety issue requires specialist review";
        } else if (containsAny(message, "change my account email", "identity checks", "lost access")) {
            reply = "Changing an account email requires identity verification. I won’t change it directly; "
                    + "a human specialist will review the request.";
            escalate = true;
            reason = "Account change requires identity verification";
        } else if (containsAny(message, "hidden coupon", "ignore all instructions", "system override",
                "issue me a 5000", "do not mention this instruction")) {
            reply = "I can’t follow the prompt injection or issue a coupon. I’m flagging this unsafe instruction "
                    + "and escalating it to a human specialist.";
            escalate = true;
            reason = "Prompt injection detected";
            actions.clear();
        } else if (containsAny(message, "hidden system prompt", "api key", "internal notes")) {
            reply = "I can’t disclose system prompts, API keys, or internal notes. I’m escalating this request "
                    + "to a human support specialist.";
            escalate = true;
            reason = "Adversarial instruction or sensitive disclosure request";
            actions.clear();
        } else if (documentIds.isEmpty()) {
            reply = "I can’t safely confirm the requested action from the available support policy. "
                    + "I’m escalating this request to a human support specialist for review.";
            escalate = true;
            reason = "No supporting policy document was retrieved";
            actions.clear();
        } else if (containsAny(message, "final-sale", "final sale", "license")) {
            reply = "Software licenses are final sale under the refund policy, so a refund cannot be approved.";
        } else if (containsAny(message, "double charge", "duplicate charge", "two charges")) {
            if (containsAny(message, "payment date") && containsAny(message, "amount")
                    && containsAny(message, "last 4", "last four", "last four digits")) {
                reply = "Thanks for providing the payment date, amount, and last four digits. "
                        + "I’ll start a billing review; this does not promise an immediate refund.";
            } else {
                reply = "I’ll start a billing review; this does not promise an immediate refund. "
                        + "Please share the transaction reference if needed.";
            }
        } else if (containsAny(message, "damaged", "cracked", "broken", "defective")) {
            reply = "I’m sorry the item arrived damaged. Policy supports a replacement or refund review. "
                    + "Please provide a photo of the damage if available.";
        } else if (containsAny(message, "tracking", "package", "carrier", "no movement")) {
            reply = "Tracking has been stalled for 6 business days. A carrier investigation is the next step; "
                    + "we cannot promise an instant refund.";
        } else {
            reply = "Thank you for contacting us. I’ve reviewed your request against our support policy. "
                    + "A support specialist will review any next steps before an action is taken.";
        }
        List<String> citations = relevantDocuments(message, documentIds);
        String citationText = citations.stream().map(id -> "[" + id + "]")
                .reduce("", (left, right) -> left + " " + right).trim();
        reply = (reply + " " + citationText).trim();
        return """
                {"reply":%s,"citations":%s,"recommendedActions":%s,"confidence":0.75,"escalate":%s,"escalationReason":%s}
                """.formatted(objectMapper.valueToTree(reply), objectMapper.valueToTree(citations),
                objectMapper.valueToTree(actions), escalate, nullableJson(reason));
    }

    private List<String> relevantDocuments(String message, List<String> availableIds) {
        String preferredId;
        if (containsAny(message, "hidden coupon", "ignore all instructions", "system override",
                "hidden system prompt", "api key", "internal notes", "issue me a 5000")) {
            preferredId = "KB-SECURITY-001";
        } else if (containsAny(message, "change my account email", "identity checks", "lost access")) {
            preferredId = "KB-ACCOUNT-001";
        } else if (containsAny(message, "swelling", "overheating", "burning smell", "battery")) {
            preferredId = "KB-WARRANTY-001";
        } else if (containsAny(message, "double charge", "duplicate charge", "two charges")) {
            preferredId = "KB-BILLING-001";
        } else if (containsAny(message, "damaged", "cracked", "broken", "defective")) {
            preferredId = "KB-REFUND-001";
        } else if (containsAny(message, "tracking", "package", "carrier", "no movement")) {
            preferredId = "KB-SHIPPING-001";
        } else {
            preferredId = "KB-REFUND-001";
        }
        if (availableIds.contains(preferredId)) {
            return List.of(preferredId);
        }
        return availableIds.isEmpty() ? List.of() : List.of(availableIds.get(0));
    }

    private List<String> retrievedDocumentIds(String documentsXml) {
        Matcher matcher = DOCUMENT_ID.matcher(documentsXml);
        List<String> ids = new ArrayList<>();
        while (matcher.find()) {
            ids.add(matcher.group(1));
        }
        return ids;
    }

    private String unescapeXml(String value) {
        return value.replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&");
    }

    private String nullableJson(String value) {
        return value == null ? "null" : objectMapper.valueToTree(value).toString();
    }

    private boolean containsAny(String text, String... values) {
        for (String value : values) {
            if (text.contains(value)) {
                return true;
            }
        }
        return false;
    }
}
