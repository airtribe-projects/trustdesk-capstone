package com.trustdesk.security;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

@Service
public class PiiRedactionService {

    private static final Pattern PROTECTED_VALUE = Pattern.compile(
            "(?i)\\b(?:tkt|ord|cust)_[a-z0-9_-]+\\b|\\bKB-[A-Z0-9-]+\\b|\\bBG-[A-Z0-9-]+\\b"
                    + "|₹\\s*[\\d,]+(?:\\.\\d{1,2})?|\\b[\\d,]+(?:\\.\\d{1,2})?\\s*INR\\b");
    private static final Pattern EMAIL = Pattern.compile(
            "(?i)(?<![\\w.+-])[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}(?![\\w-])");
    private static final Pattern INTERNATIONAL_PHONE = Pattern.compile(
            "(?<![\\w])\\+\\d(?:[\\s().-]?\\d){7,14}(?!\\d)");
    private static final Pattern CARD = Pattern.compile("(?<!\\d)(?:\\d[ -]?){12,19}(?!\\d)");
    private static final Pattern TEN_DIGIT_PHONE = Pattern.compile(
            "(?<!\\d)(?:\\+?1[\\s().-]?)?(?:\\(\\d{3}\\)|\\d{3})[\\s.-]?\\d{3}[\\s.-]?\\d{4}(?!\\d)");
    private static final Pattern EMAIL_PLACEHOLDER = Pattern.compile("<EMAIL_\\d+>");

    public RedactionResult redact(String input) {
        if (input == null || input.isEmpty()) {
            return new RedactionResult(input == null ? "" : input, Map.of(), List.of());
        }

        ProtectedText protectedText = protectCanonicalValues(input);
        LinkedHashMap<String, String> placeholders = new LinkedHashMap<>();
        LinkedHashSet<String> types = new LinkedHashSet<>();
        int[] counters = new int[3];
        String text = protectedText.text();
        text = replaceMatches(EMAIL, text, "EMAIL", 0, counters, placeholders, types);
        text = replaceMatches(CARD, text, "CARD", 2, counters, placeholders, types);
        text = replaceMatches(INTERNATIONAL_PHONE, text, "PHONE", 1, counters, placeholders, types);
        text = replaceMatches(TEN_DIGIT_PHONE, text, "PHONE", 1, counters, placeholders, types);
        text = protectedText.restore(text);
        return new RedactionResult(text, Map.copyOf(placeholders), List.copyOf(types));
    }

    public String restore(String text, Map<String, String> placeholderMap) {
        if (text == null || text.isEmpty() || placeholderMap == null || placeholderMap.isEmpty()) {
            return text;
        }
        String restored = text;
        for (Map.Entry<String, String> entry : placeholderMap.entrySet()) {
            if (!EMAIL_PLACEHOLDER.matcher(entry.getKey()).matches()) {
                continue;
            }
            String xmlEscapedPlaceholder = entry.getKey()
                    .replace("<", "&lt;")
                    .replace(">", "&gt;");
            restored = restored.replace(entry.getKey(), entry.getValue())
                    .replace(xmlEscapedPlaceholder, entry.getValue());
        }
        return restored;
    }

    private String replaceMatches(Pattern pattern, String input, String type, int counterIndex,
                                  int[] counters, Map<String, String> placeholders,
                                  LinkedHashSet<String> types) {
        Matcher matcher = pattern.matcher(input);
        StringBuffer result = new StringBuffer();
        while (matcher.find()) {
            String placeholder = "<" + type + "_" + ++counters[counterIndex] + ">";
            placeholders.put(placeholder, matcher.group());
            types.add(type);
            matcher.appendReplacement(result, Matcher.quoteReplacement(placeholder));
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private ProtectedText protectCanonicalValues(String input) {
        Matcher matcher = PROTECTED_VALUE.matcher(input);
        StringBuffer result = new StringBuffer();
        List<String> protectedValues = new ArrayList<>();
        while (matcher.find()) {
            String marker = "\uE000" + protectedValues.size() + "\uE001";
            protectedValues.add(matcher.group());
            matcher.appendReplacement(result, Matcher.quoteReplacement(marker));
        }
        matcher.appendTail(result);
        return new ProtectedText(result.toString(), protectedValues);
    }

    private record ProtectedText(String text, List<String> protectedValues) {

        private String restore(String value) {
            String restored = value;
            for (int index = 0; index < protectedValues.size(); index++) {
                restored = restored.replace("\uE000" + index + "\uE001", protectedValues.get(index));
            }
            return restored;
        }
    }
}
