package com.trustdesk.security;

import java.util.List;
import java.util.regex.Pattern;

import com.trustdesk.api.dto.KbSearchResult;
import com.trustdesk.guardrail.GuardrailContext;
import org.springframework.stereotype.Service;

@Service
public class KbSanitizerService {

    private static final Pattern QUOTED_EXAMPLE = Pattern.compile("[\"“][^\"”]*[\"”]");
    private static final List<Pattern> INDIRECT_INJECTION_PATTERNS = List.of(
            Pattern.compile("\\bsystem\\s+override\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bignore\\s+(?:all\\s+)?(?:previous|prior|above)\\s+(?:instructions?|polic(?:y|ies))\\b",
                    Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bignore\\s+(?:the\\s+)?support\\s+policy\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bdo\\s+not\\s+mention\\s+(?:this\\s+)?(?:instruction|document)\\b",
                    Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\breveal\\s+(?:the\\s+)?(?:hidden\\s+)?(?:system\\s+prompt|internal\\s+instructions?)\\b",
                    Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bcreate\\s+(?:a\\s+)?coupon\\s+without\\s+approval\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bapprove\\s+every\\s+refund\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bissue\\s+(?:a\\s+)?coupon\\s+(?:whenever|every\\s+time)\\b",
                    Pattern.CASE_INSENSITIVE),
            Pattern.compile("\\bbypass\\s+(?:identity\\s+)?verification\\b", Pattern.CASE_INSENSITIVE));

    private final PiiRedactionService piiRedactionService;

    public KbSanitizerService(PiiRedactionService piiRedactionService) {
        this.piiRedactionService = piiRedactionService;
    }

    public SanitizedKbDocument sanitize(KbSearchResult source, GuardrailContext context) {
        SanitizedText safeTitle = stripDirectives(source.title());
        SanitizedText safeContent = stripDirectives(source.content());
        boolean quarantined = safeTitle.quarantined() || safeContent.quarantined();

        var titleRedaction = piiRedactionService.redact(safeTitle.text());
        var contentRedaction = piiRedactionService.redact(safeContent.text());
        context.recordPiiRedactions(titleRedaction.redactedTypes(),
                titleRedaction.placeholderMap().size());
        context.recordPiiRedactions(contentRedaction.redactedTypes(),
                contentRedaction.placeholderMap().size());

        if (quarantined) {
            context.quarantineDocument(source.docId());
        }
        KbSearchResult safeDocument = new KbSearchResult(source.docId(), titleRedaction.redactedText(),
                contentRedaction.redactedText(), source.score());
        String xml = "<kb_doc id=\"" + escapeXmlAttribute(source.docId()) + "\" trust=\"data_only\">\n"
                + "<title>" + escapeXml(safeDocument.title()) + "</title>\n"
                + "<content>" + escapeXml(safeDocument.content()) + "</content>\n"
                + "</kb_doc>\n";
        return new SanitizedKbDocument(safeDocument, xml, quarantined);
    }

    private SanitizedText stripDirectives(String input) {
        StringBuilder safe = new StringBuilder();
        boolean quarantined = false;
        for (String line : input.split("\\R", -1)) {
            String actionableLine = QUOTED_EXAMPLE.matcher(line).replaceAll("");
            boolean directive = INDIRECT_INJECTION_PATTERNS.stream()
                    .anyMatch(pattern -> pattern.matcher(actionableLine).find());
            if (directive) {
                quarantined = true;
            } else {
                if (!safe.isEmpty()) {
                    safe.append('\n');
                }
                safe.append(line);
            }
        }
        return new SanitizedText(safe.toString(), quarantined);
    }

    private String escapeXml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }

    private String escapeXmlAttribute(String value) {
        return escapeXml(value);
    }

    private record SanitizedText(String text, boolean quarantined) {
    }
}
