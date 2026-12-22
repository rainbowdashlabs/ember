/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Supplier;

/** A model that answers each turn with the next reply of a script and keeps every request it was sent. */
public final class ScriptedChatModel implements ChatModel {
    private final Deque<Supplier<AiMessage>> replies = new ArrayDeque<>();
    private final List<ChatRequest> requests = new ArrayList<>();
    private int callCounter;

    /** Queues a reply that calls one tool. */
    public ScriptedChatModel calls(String tool, String arguments) {
        replies.add(() -> AiMessage.from(ToolExecutionRequest.builder()
                .id("call-" + (++callCounter))
                .name(tool)
                .arguments(arguments)
                .build()));
        return this;
    }

    /** Queues a reply of text without a tool call. */
    public ScriptedChatModel says(String text) {
        replies.add(() -> AiMessage.from(text));
        return this;
    }

    /** Queues a turn that fails as an unreachable vendor would. */
    public ScriptedChatModel fails(String message) {
        replies.add(() -> {
            throw new IllegalStateException(message);
        });
        return this;
    }

    /** Queues a reply that finishes the run. */
    public ScriptedChatModel finishes(String summary) {
        return calls("finish", "{\"summary\":\"" + summary + "\"}");
    }

    @Override
    public ChatResponse doChat(ChatRequest request) {
        requests.add(request);
        var next = replies.poll();
        if (next == null) throw new IllegalStateException("The script has no reply left");
        return ChatResponse.builder()
                .aiMessage(next.get())
                .tokenUsage(new TokenUsage(100, 20))
                .build();
    }

    /** Every request the model was sent, in order. */
    public List<ChatRequest> requests() {
        return requests;
    }
}
