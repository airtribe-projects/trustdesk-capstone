package com.trustdesk.ai;

import org.springframework.lang.Nullable;

public interface LlmProvider {

    LlmResponse completeJson(String systemPrompt, String userPrompt, double temperature);

    @Nullable
    float[] embed(String text);
}
