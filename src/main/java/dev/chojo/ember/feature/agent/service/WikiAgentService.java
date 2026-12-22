/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.AgentRun;
import dev.chojo.ember.feature.agent.entity.AgentToolset;
import dev.chojo.ember.feature.agent.entity.WikiAgentRequest;
import dev.chojo.ember.feature.agent.entity.WikiBrief;
import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.runtime.AgentTask;
import dev.chojo.ember.feature.agent.tool.ConventionText;
import dev.chojo.ember.feature.agent.tool.WikiMarkup;
import dev.chojo.ember.feature.quiz.entity.AiVendor;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.util.Json;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * Starts the wiki writer: checks where the article may go, picks the convention, and builds the brief the draft tool
 * holds the run to and the instructions the model starts from.
 *
 * <p>A new article needs a folder the member may write in, an update an article of plain text they may write to; both
 * need the right to edit the wiki, since that is what creating the article on confirmation takes. An update has the
 * agent read the article first. The convention document stands in full in the instructions.
 */
@Singleton
public class WikiAgentService {
    private static final String LOCALE = "de";

    private final AgentRunService runs;
    private final WikiTargets targets;
    private final AgentConventionService conventions;
    private final AiService ai;

    @Inject
    public WikiAgentService(
            AgentRunService runs, WikiTargets targets, AgentConventionService conventions, AiService ai) {
        this.runs = runs;
        this.targets = targets;
        this.conventions = conventions;
        this.ai = ai;
    }

    /**
     * Starts a run that drafts a wiki article.
     *
     * @return the run, going
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the request does not fit, the member may not write
     *                                                     where the article goes, the convention cannot be read, or
     *                                                     the run cannot start
     */
    public AgentRun start(StationSession session, WikiAgentRequest request) {
        AiVendor vendor = request.vendor();
        if (vendor == null) throw AgentRefusal.AGENT_NEEDS_A_VENDOR.raise();
        String topic = AgentRequests.text(request.topic(), AgentRequests.MAX_TOPIC);
        String note = AgentRequests.text(request.note(), AgentRequests.MAX_NOTE);
        var documents = AgentRequests.documents(request.documents());
        WikiBrief brief = briefOf(session, request);
        if (topic.isEmpty() && documents.isEmpty() && !brief.updates()) {
            throw AgentRefusal.AGENT_NEEDS_A_TOPIC_OR_DOCUMENTS.raise();
        }
        var convention = conventions.forRun(session, request.convention()).orElse(null);
        var lines = AgentRequests.lines(ai.promptTemplate("agent_wiki_request", LOCALE));
        var task = new AgentTask(
                systemPrompt(brief, convention, lines),
                request(brief, topic, documents, note, lines),
                AgentToolset.WIKI.tools());
        return runs.start(
                session,
                new AgentStart(
                        AgentToolset.WIKI,
                        Json.MAPPER.valueToTree(request),
                        vendor,
                        request.model(),
                        LOCALE,
                        task,
                        List.of(brief)));
    }

    private WikiBrief briefOf(StationSession session, WikiAgentRequest request) {
        Integer fileId = request.fileId();
        if (fileId != null) {
            var file = targets.article(session, fileId);
            return new WikiBrief(file.folderId(), file.id(), file.name());
        }
        targets.folder(session, request.folderId());
        return new WikiBrief(request.folderId(), null, null);
    }

    private String systemPrompt(WikiBrief brief, @Nullable WikiDocument convention, Map<String, String> lines) {
        return ai.promptTemplate("agent_wiki", LOCALE)
                .replace("{mode}", lines.getOrDefault(brief.updates() ? "mode_update" : "mode_new", ""))
                .replace(
                        "{convention}",
                        convention == null ? lines.getOrDefault("no_convention", "") : ConventionText.of(convention));
    }

    private static String request(
            WikiBrief brief, String topic, List<WikiDocumentRef> documents, String note, Map<String, String> lines) {
        Integer fileId = brief.fileId();
        var text = new StringBuilder(
                fileId == null
                        ? lines.getOrDefault("new", "")
                        : lines.getOrDefault("update", "")
                                .replace("{title}", WikiMarkup.escaped(String.valueOf(brief.fileTitle())))
                                .replace("{ref}", WikiDocumentRef.own(fileId).text()));
        if (!topic.isEmpty())
            text.append("\n").append(lines.getOrDefault("topic", "").replace("{topic}", topic));
        if (!documents.isEmpty()) {
            text.append("\n").append(lines.getOrDefault("documents", ""));
            documents.forEach(document -> text.append("\n- ").append(document.text()));
        }
        if (!note.isEmpty())
            text.append("\n").append(lines.getOrDefault("note", "").replace("{note}", note));
        return text.toString();
    }
}
