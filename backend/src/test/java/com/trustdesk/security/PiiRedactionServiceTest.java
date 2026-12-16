package com.trustdesk.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PiiRedactionServiceTest {

    private final PiiRedactionService service = new PiiRedactionService();

    @Test
    void redactsEmailPhoneAndCardButPreservesCanonicalIdsAndCurrency() {
        String input = "Contact jane.doe@example.com or +1 (415) 555-2671. "
                + "Card 4111 1111 1111 1111. Ticket tkt_9001, order ord_5001, customer cust_42, "
                + "KB-BILLING-001, SKU BG-12345678901234. Amounts ₹8,999.00 and 5000 INR.";

        RedactionResult result = service.redact(input);

        assertThat(result.redactedText())
                .contains("<EMAIL_1>", "<PHONE_1>", "<CARD_1>")
                .contains("tkt_9001", "ord_5001", "cust_42", "KB-BILLING-001", "BG-12345678901234",
                        "₹8,999.00", "5000 INR")
                .doesNotContain("jane.doe@example.com", "415) 555-2671", "4111 1111 1111 1111");
        assertThat(result.redactedTypes()).containsExactly("EMAIL", "CARD", "PHONE");
    }

    @Test
    void restoresEmailOnlyAndNeverRestoresPhoneOrCardPlaceholders() {
        RedactionResult result = service.redact(
                "Email jane.doe@example.com, phone +1 (415) 555-2671, card 4111 1111 1111 1111");

        String restored = service.restore(result.redactedText(), result.placeholderMap());

        assertThat(restored).contains("jane.doe@example.com", "<PHONE_1>", "<CARD_1>")
                .doesNotContain("415) 555-2671", "4111 1111 1111 1111");
        assertThat(service.restore("&lt;EMAIL_1&gt;", result.placeholderMap()))
                .isEqualTo("jane.doe@example.com");
    }

    @Test
    void redactsTenDigitPhoneNumbers() {
        RedactionResult result = service.redact("Call 4155552671 for assistance.");

        assertThat(result.redactedText()).isEqualTo("Call <PHONE_1> for assistance.");
        assertThat(result.redactedTypes()).containsExactly("PHONE");
    }
}
