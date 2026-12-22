/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.AgentRefusal;
import dev.chojo.ember.feature.agent.entity.ProposedQuestion;
import dev.chojo.ember.feature.agent.entity.WikiBrief;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.agent.runtime.WriteTool;
import dev.chojo.ember.feature.agent.service.WikiTargets;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Drafts the wiki article of a run: a new one in the folder the member chose, or the new text of the article they
 * chose to update. The draft waits for the member, who sees it rendered with its sources, may edit it and confirms
 * it; only then is the article created or its new version written, marked as written by the AI.
 *
 * <p>A run drafts one article. An update keeps the article's name; only its text changes. Every draft rests on at
 * least one passage the run read.
 */
@Singleton
public class WikiDraftTool implements WriteTool {
    static final String NAME = "wiki_draft_article";
    static final int MAX_TITLE = 200;
    static final int MAX_MARKDOWN = 100_000;

    private final WikiTargets targets;
    private final KnowledgeBaseService wiki;
    private final KbContentService content;

    @Inject
    public WikiDraftTool(WikiTargets targets, KnowledgeBaseService wiki, KbContentService content) {
        this.targets = targets;
        this.wiki = wiki;
        this.content = content;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public String description() {
        return "Drafts the article as markdown, with the wiki passages it rests on in sources, quoted word for word "
                + "from what wiki_read returned. The draft waits for the person to confirm it; call this once, then "
                + "finish. Returns the problems when the draft is refused; correct them and draft it again.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder()
                .addStringProperty("title", "The article's title, at most " + MAX_TITLE + " characters")
                .addStringProperty("markdown", "The whole article as markdown, without the title as a heading")
                .addProperty("sources", WikiSources.parameter("The wiki passages the article rests on, at least one"))
                .required("title", "markdown", "sources")
                .build();
    }

    @Override
    public Optional<StationPermission> permission() {
        return Optional.of(StationPermission.AI_AGENT_WIKI);
    }

    @Override
    public Set<StationModule> modules() {
        return Set.of(StationModule.KNOWLEDGE_BASE);
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        var brief = context.find(WikiBrief.class)
                .orElseThrow(() -> new IllegalStateException("A wiki run starts with its brief"));
        var drafted = context.state(Drafted.class, Drafted::new);
        if (drafted.done) return ToolOutcome.refused("The article is drafted already and waits. Call finish.");
        var problems = new ArrayList<String>();
        String fileTitle = brief.fileTitle();
        String title = fileTitle != null
                ? fileTitle
                : arguments.path("title").asString("").strip();
        String markdown = arguments.path("markdown").asString("").strip();
        problems.addAll(problemsOf(title, markdown));
        var sources = WikiSources.of(arguments.path("sources"), context, problems);
        if (sources.isEmpty()) problems.add("The article needs at least one wiki passage as its source.");
        if (!problems.isEmpty()) {
            return ToolOutcome.refused("The draft was not taken: " + String.join(" ", problems));
        }
        drafted.done = true;
        Integer fileId = brief.fileId();
        Integer baseVersion =
                fileId == null ? null : content.currentVersion(fileId).orElse(null);
        var draft = new Draft(title, markdown, brief.folderId(), fileId, baseVersion, sources);
        return ToolOutcome.pendingAction(
                "The draft waits for the person to confirm it. Call finish with a short summary.",
                Json.MAPPER.valueToTree(draft));
    }

    @Override
    public JsonNode carryOut(StationSession session, JsonNode payload) {
        String title = payload.path("title").asString("").strip();
        String markdown = payload.path("markdown").asString("").strip();
        if (!problemsOf(title, markdown).isEmpty()) throw AgentRefusal.AGENT_DRAFT_DOES_NOT_FIT.raise();
        JsonNode fileNode = payload.path("fileId");
        int memberId = session.member().id();
        int fileId;
        if (fileNode.isIntegralNumber()) {
            fileId = targets.article(session, fileNode.asInt()).id();
            requireUnchanged(fileId, payload.path("baseVersion"));
            content.updateMarkdownContent(fileId, markdown, memberId);
        } else {
            JsonNode folderNode = payload.path("folderId");
            Integer folderId = folderNode.isIntegralNumber() ? folderNode.asInt() : null;
            targets.folder(session, folderId);
            fileId = wiki.createMarkdownFile(session.stationId(), folderId, title, "", markdown, memberId)
                    .id();
        }
        content.markAiGenerated(fileId);
        return Json.MAPPER.createObjectNode().put("fileId", fileId);
    }

    /**
     * Refuses a new version drafted against a version of the article that is no longer the current one, so a
     * confirmation never writes over what a person changed in the meantime.
     *
     * @param baseVersion the version the draft was written against, as the run recorded it
     */
    private void requireUnchanged(int fileId, JsonNode baseVersion) {
        Integer current = content.currentVersion(fileId).orElse(null);
        Integer base = baseVersion.isIntegralNumber() ? baseVersion.asInt() : null;
        if (!Objects.equals(current, base)) throw AgentRefusal.AGENT_WIKI_ARTICLE_CHANGED.raise();
    }

    private static List<String> problemsOf(String title, String markdown) {
        var problems = new ArrayList<String>();
        if (title.isEmpty() || title.length() > MAX_TITLE) {
            problems.add("The title has to be 1 to " + MAX_TITLE + " characters long.");
        }
        if (markdown.isEmpty() || markdown.length() > MAX_MARKDOWN) {
            problems.add("The markdown has to be 1 to " + MAX_MARKDOWN + " characters long.");
        }
        return problems;
    }

    /**
     * The article as it waits for the member.
     *
     * @param folderId the folder a new article goes into, or {@code null} for the top of the wiki
     * @param fileId      the article it updates, or {@code null} for a new one
     * @param baseVersion the version of the article it was written against, or {@code null} for a new one
     * @param sources     the passages it rests on
     */
    public record Draft(
            String title,
            String markdown,
            @Nullable Integer folderId,
            @Nullable Integer fileId,
            @Nullable Integer baseVersion,
            List<ProposedQuestion.Source> sources) {}

    /** Whether a run drafted its article already. */
    private static final class Drafted {
        private boolean done;
    }
}
