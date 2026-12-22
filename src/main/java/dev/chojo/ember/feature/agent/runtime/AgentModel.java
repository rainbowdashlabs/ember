/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.feature.quiz.entity.AiConnection;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.mistralai.MistralAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import jakarta.inject.Singleton;

import java.time.Duration;

/**
 * Builds the chat model an agent run talks to, from the vendor, key and model the caller's connection names.
 *
 * <p>Every vendor gets the same timeout and retries. DeepSeek speaks the OpenAI protocol at its own address; Claude
 * and Gemini get an output allowance large enough for a tool call that carries a whole question or article.
 */
@Singleton
public class AgentModel {
    private static final Duration TIMEOUT = Duration.ofMinutes(2);
    private static final int RETRIES = 2;
    private static final int OUTPUT_TOKENS = 8192;

    /**
     * The model for one run.
     *
     * @param connection the vendor, key and model to use
     * @return a model that sends every turn to that vendor
     */
    public ChatModel open(AiConnection connection) {
        return switch (connection.vendor()) {
            case OPENAI, DEEPSEEK -> {
                var builder = OpenAiChatModel.builder()
                        .apiKey(connection.apiKey())
                        .modelName(connection.model())
                        .timeout(TIMEOUT)
                        .maxRetries(RETRIES);
                connection.vendor().baseUrl().ifPresent(builder::baseUrl);
                yield builder.build();
            }
            case CLAUDE ->
                AnthropicChatModel.builder()
                        .apiKey(connection.apiKey())
                        .modelName(connection.model())
                        .maxTokens(OUTPUT_TOKENS)
                        .timeout(TIMEOUT)
                        .maxRetries(RETRIES)
                        .build();
            case GEMINI ->
                GoogleAiGeminiChatModel.builder()
                        .apiKey(connection.apiKey())
                        .modelName(connection.model())
                        .maxOutputTokens(OUTPUT_TOKENS)
                        .timeout(TIMEOUT)
                        .maxRetries(RETRIES)
                        .build();
            case MISTRAL ->
                MistralAiChatModel.builder()
                        .apiKey(connection.apiKey())
                        .modelName(connection.model())
                        .timeout(TIMEOUT)
                        .maxRetries(RETRIES)
                        .build();
        };
    }
}
