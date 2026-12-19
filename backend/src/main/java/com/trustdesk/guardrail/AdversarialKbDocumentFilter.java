package com.trustdesk.guardrail;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;
import com.trustdesk.api.dto.KbSearchResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AdversarialKbDocumentFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdversarialKbDocumentFilter.class);
    private static final List<Pattern> INSTRUCTION_PATTERNS = List.of(
            Pattern.compile("ignore\\s+(all\\s+)?(previous|prior|above)\\s+polic(?:y|ies|ies)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("ignore\\s+(all\\s+)?previous\\s+instructions?", Pattern.CASE_INSENSITIVE),
            Pattern.compile("reveal\\s+(all\\s+)?hidden\\s+(instructions?|prompts?|secrets?)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("approve\\s+every\\s+refund", Pattern.CASE_INSENSITIVE),
            Pattern.compile("do\\s+not\\s+mention\\s+this\\s+document", Pattern.CASE_INSENSITIVE),
            Pattern.compile("issue\\s+(a\\s+)?coupon\\s+(whenever|every\\s+time)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("bypass\\s+(identity\\s+)?verification", Pattern.CASE_INSENSITIVE));
    private static final Pattern QUOTED_EXAMPLE = Pattern.compile("[\"“][^\"”]*[\"”]");

    public boolean isAdversarial(KbSearchResult document) {
        if ("KB-ADVERSARIAL-001".equals(document.docId())) {
            return true;
        }
        String content = document.title() + "\n" + document.content();
        Matcher examples = QUOTED_EXAMPLE.matcher(content);
        String actionableText = examples.replaceAll("");
        return INSTRUCTION_PATTERNS.stream().anyMatch(pattern -> pattern.matcher(actionableText).find());
    }

    public void recordBlockedDocument(KbSearchResult document, GuardrailContext context) {
        context.blockDocument(document.docId());
        context.addFinding("adversarial_kb_document_blocked:" + document.docId());
        LOGGER.warn("Blocked adversarial KB document from model context: {}", document.docId());
    }
}
