/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.feature.quiz.entity.AiConnection;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.langchain4j.model.anthropic.AnthropicChatModel;
import dev.langchain4j.model.googleai.GoogleAiGeminiChatModel;
import dev.langchain4j.model.mistralai.MistralAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;

class AgentModelTest {
    private static final Map<AiVendor, Class<?>> EXPECTED = Map.of(
            AiVendor.OPENAI, OpenAiChatModel.class,
            AiVendor.DEEPSEEK, OpenAiChatModel.class,
            AiVendor.CLAUDE, AnthropicChatModel.class,
            AiVendor.GEMINI, GoogleAiGeminiChatModel.class,
            AiVendor.MISTRAL, MistralAiChatModel.class);

    @ParameterizedTest
    @EnumSource(AiVendor.class)
    void everyVendorGetsTheModelOfItsProtocol(AiVendor vendor) {
        var model = new AgentModel().open(new AiConnection(vendor, "key", vendor.defaultModel()));

        assertInstanceOf(EXPECTED.get(vendor), model);
    }
}
