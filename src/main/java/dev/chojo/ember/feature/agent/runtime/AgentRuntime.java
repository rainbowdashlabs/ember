/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.Conf;
import dev.chojo.ember.feature.agent.entity.AgentLimit;
import dev.chojo.ember.feature.agent.entity.AgentRunStatus;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.util.Json;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.output.TokenUsage;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * The agent loop: sends the conversation and the offered tools to the model, runs the tools it asks for, appends
 * their answers and repeats until the model calls finish, a limit is reached or the person stops the run.
 *
 * <p>The loop is the same for every toolset and every vendor. It checks the stop flag before each model turn and
 * each tool call, records every step in the trace as it happens, and counts the tokens the vendor reports. A tool
 * the model names that the run was not offered is refused like any other wrong call, so the model can only reach
 * what the member could reach through the UI.
 *
 * <p>A reply without a tool call is recorded as text and answered with a reminder to use the tools; after a few such
 * replies in a row the run ends with the last of them as its summary.
 */
@Singleton
public class AgentRuntime {
    private static final Logger log = LoggerFactory.getLogger(AgentRuntime.class);
    private static final int TEXT_LIMIT = 2000;
    private static final int IDLE_REPLIES_ALLOWED = 2;
    private static final String NUDGE = "Continue with the tools. Call finish when the task is done.";

    private final AgentToolRegistry registry;
    private final Supplier<AgentLimits> limits;
    private final Clock clock;

    @Inject
    public AgentRuntime(AgentToolRegistry registry, Conf conf) {
        this(registry, () -> AgentLimits.of(conf.main().agent()), Clock.systemUTC());
    }

    /**
     * @param limits the limits of a run, read when it starts
     * @param clock  the clock the time limit is measured with
     */
    public AgentRuntime(AgentToolRegistry registry, Supplier<AgentLimits> limits, Clock clock) {
        this.registry = registry;
        this.limits = limits;
        this.clock = clock;
    }

    /** The limits a run started now is held to. */
    public AgentLimits limits() {
        return limits.get();
    }

    /**
     * Runs a task to its end on the calling thread.
     *
     * @param task    what the run is asked to do
     * @param context the member, language and reading budget of the run
     * @param model   the model the run talks to
     * @param trace   where each step is recorded as it happens
     * @param control the stop flag the person sets
     * @return how the run ended
     */
    public AgentResult run(
            AgentTask task, AgentContext context, ChatModel model, AgentTrace trace, AgentRunControl control) {
        var config = limits.get();
        Instant deadline = clock.instant().plus(config.maxDuration());
        List<AgentTool> offered = registry.offered(task.tools(), context);
        Map<String, AgentTool> byName =
                offered.stream().collect(Collectors.toMap(AgentTool::name, Function.identity()));
        var specifications = AgentToolRegistry.specifications(offered);
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(SystemMessage.from(task.systemPrompt()));
        messages.add(UserMessage.from(task.userMessage()));
        Set<AgentLimit> reached = EnumSet.noneOf(AgentLimit.class);
        int idleReplies = 0;

        for (int turn = 0; ; turn++) {
            if (control.stopped()) return new AgentResult(AgentRunStatus.STOPPED, reached, "");
            if (turn >= config.maxTurns()) return cutShort(reached, AgentLimit.TURNS);
            if (!clock.instant().isBefore(deadline)) return cutShort(reached, AgentLimit.TIME);

            ChatResponse response;
            try {
                response = model.chat(ChatRequest.builder()
                        .messages(messages)
                        .toolSpecifications(specifications)
                        .build());
            } catch (RuntimeException e) {
                log.warn("Agent model turn failed: {}", e.getMessage());
                trace.step(
                        AgentStepKind.ERROR,
                        null,
                        Json.MAPPER.createObjectNode().put("model", shorten(e.getMessage())));
                return new AgentResult(AgentRunStatus.FAILED, reached, "");
            }
            recordUsage(response.tokenUsage(), trace);
            AiMessage reply = response.aiMessage();
            messages.add(reply);
            String text = Objects.requireNonNullElse(reply.text(), "").strip();
            if (!text.isEmpty()) {
                trace.step(
                        AgentStepKind.THOUGHT,
                        null,
                        Json.MAPPER.createObjectNode().put("text", shorten(text)));
            }

            if (!reply.hasToolExecutionRequests()) {
                if (++idleReplies > IDLE_REPLIES_ALLOWED) {
                    return new AgentResult(AgentRunStatus.FINISHED, reached, shorten(text));
                }
                messages.add(UserMessage.from(NUDGE));
                continue;
            }
            idleReplies = 0;

            for (var request : reply.toolExecutionRequests()) {
                if (control.stopped()) return new AgentResult(AgentRunStatus.STOPPED, reached, "");
                var outcome = call(request, byName, context, trace);
                messages.add(ToolExecutionResultMessage.from(request, outcome.content()));
                if (context.readBudget().exhausted()) reached.add(AgentLimit.READING);
                if (outcome.ends()) {
                    return new AgentResult(
                            AgentRunStatus.FINISHED,
                            reached,
                            outcome.details().path("summary").asString(""));
                }
            }
        }
    }

    private static AgentResult cutShort(Set<AgentLimit> reached, AgentLimit limit) {
        reached.add(limit);
        return new AgentResult(AgentRunStatus.CUT_SHORT, reached, "");
    }

    private static void recordUsage(TokenUsage usage, AgentTrace trace) {
        if (usage == null) return;
        long input = Objects.requireNonNullElse(usage.inputTokenCount(), 0);
        long output = Objects.requireNonNullElse(usage.outputTokenCount(), 0);
        trace.usage(input, output);
    }

    private ToolOutcome call(
            ToolExecutionRequest request, Map<String, AgentTool> offered, AgentContext context, AgentTrace trace) {
        String name = Objects.requireNonNullElse(request.name(), "");
        JsonNode arguments;
        try {
            String raw = request.arguments();
            arguments = Json.MAPPER.readTree(raw == null || raw.isBlank() ? "{}" : raw);
        } catch (JacksonException e) {
            arguments = Json.MAPPER.createObjectNode();
            trace.step(AgentStepKind.TOOL_CALL, name, arguments);
            return recorded(
                    ToolOutcome.refused("The arguments are not valid JSON: " + e.getOriginalMessage()), name, trace);
        }
        trace.step(AgentStepKind.TOOL_CALL, name, arguments);
        var tool = offered.get(name);
        if (tool == null) return recorded(ToolOutcome.refused("There is no tool named " + name + "."), name, trace);
        if (!arguments.isObject()) {
            return recorded(ToolOutcome.refused("The arguments have to be a JSON object."), name, trace);
        }
        try {
            return recorded(tool.run(context, arguments), name, trace);
        } catch (RefusalResponse e) {
            return recorded(ToolOutcome.refused("Refused: " + e.getMessage()), name, trace);
        } catch (RuntimeException e) {
            log.warn("Agent tool {} failed", name, e);
            return recorded(ToolOutcome.refused("The tool failed. Try something else."), name, trace);
        }
    }

    private static ToolOutcome recorded(ToolOutcome outcome, String tool, AgentTrace trace) {
        trace.step(outcome.recorded(), tool, outcome.details());
        return outcome;
    }

    private static String shorten(String text) {
        String value = Objects.requireNonNullElse(text, "");
        return value.length() > TEXT_LIMIT ? value.substring(0, TEXT_LIMIT) : value;
    }
}
