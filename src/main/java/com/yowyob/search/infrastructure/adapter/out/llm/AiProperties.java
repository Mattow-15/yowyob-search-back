package com.yowyob.search.infrastructure.adapter.out.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "yowyob.search.ai")
public record AiProperties(
        boolean enabled,
        String groqApiKey,
        String groqModel,
        String geminiApiKey,
        String geminiModel,
        String ollamaBaseUrl,
        String ollamaModel) {

    public AiProperties {
        groqApiKey = groqApiKey == null ? "" : groqApiKey.trim();
        geminiApiKey = geminiApiKey == null ? "" : geminiApiKey.trim();
        ollamaBaseUrl = ollamaBaseUrl == null ? "" : ollamaBaseUrl.trim();
        if (groqModel == null || groqModel.isBlank()) {
            groqModel = "llama-3.3-70b-versatile";
        }
        if (geminiModel == null || geminiModel.isBlank()) {
            geminiModel = "gemini-2.0-flash";
        }
        if (ollamaBaseUrl.isBlank()) {
            ollamaBaseUrl = "http://localhost:11434";
        }
        if (ollamaModel == null || ollamaModel.isBlank()) {
            ollamaModel = "qwen2.5:1.5b";
        }
    }
}
