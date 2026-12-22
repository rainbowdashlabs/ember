/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.feature.agent.entity.AgentStepKind;
import dev.chojo.ember.feature.agent.entity.WikiBrief;
import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ReadBudget;
import dev.chojo.ember.feature.agent.service.WikiTargets;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.knowledgebase.service.KbContentService;
import dev.chojo.ember.feature.knowledgebase.service.KnowledgeBaseService;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** What the draft tool takes from the model and what it records for the member to confirm. */
class WikiDraftToolTest {
    private static final WikiDocumentRef REF = WikiDocumentRef.own(12);
    private static final String TEXT = "Der Atemschutzgeräteträger muss mindestens 18 Jahre alt sein und körperlich "
            + "geeignet. Die Einsatzdauer beträgt höchstens 30 Minuten.";

    private final WikiDraftTool tool =
            new WikiDraftTool(mock(WikiTargets.class), mock(KnowledgeBaseService.class), mock(KbContentService.class));

    private static AgentContext context(WikiBrief brief) {
        var context = new AgentContext(StationSession.of(TestSessions.member(3)), "de", new ReadBudget(1000, 1000));
        context.keep(brief);
        context.state(WikiReadLog.class, WikiReadLog::new)
                .record(new WikiDocument(REF, "AS-Merkblatt", "/", KbFileType.PDF, null, 4, TEXT), 0, TEXT.length());
        return context;
    }

    private static ObjectNode draft(String title, String markdown) {
        var draft = Json.MAPPER.createObjectNode().put("title", title).put("markdown", markdown);
        draft.putArray("sources").addObject().put("ref", "wiki:12").put("passage", "mindestens 18 Jahre alt sein");
        return draft;
    }

    @Test
    void theToolWritesAndNeedsTheAgentPermission() {
        assertTrue(tool.writes());
        assertEquals(Optional.of(StationPermission.AI_AGENT_WIKI), tool.permission());
        assertEquals(Set.of(StationModule.KNOWLEDGE_BASE), tool.modules());
    }

    @Test
    void aDraftWaitsForTheMemberWithItsTargetAndSources() {
        var outcome = tool.run(context(new WikiBrief(4, null, null)), draft("Atemschutz", "## Alter\nAb 18."));

        assertEquals(AgentStepKind.PENDING_ACTION, outcome.recorded());
        assertEquals("Atemschutz", outcome.details().get("title").asString());
        assertEquals(4, outcome.details().get("folderId").asInt());
        assertTrue(outcome.details().get("fileId").isNull());
        assertEquals(
                "wiki:12", outcome.details().get("sources").get(0).get("ref").asString());
        assertEquals(12, outcome.details().get("sources").get(0).get("fileId").asInt());
    }

    @Test
    void anUpdateKeepsTheArticlesTitle() {
        var outcome = tool.run(context(new WikiBrief(4, 9, "Atemschutz alt")), draft("Anderer Titel", "Neu."));

        assertEquals("Atemschutz alt", outcome.details().get("title").asString());
        assertEquals(9, outcome.details().get("fileId").asInt());
    }

    @Test
    void aDraftWithoutTextOrSourcesIsRefused() {
        var context = context(new WikiBrief(null, null, null));
        var unsourced = draft("Atemschutz", "Text");
        unsourced.putArray("sources");

        assertEquals(
                AgentStepKind.ERROR, tool.run(context, draft("Atemschutz", " ")).recorded());
        assertEquals(AgentStepKind.ERROR, tool.run(context, unsourced).recorded());
        assertTrue(tool.run(context, draft("Atemschutz", "Text")).content().contains("waits"));
    }

    @Test
    void aRunDraftsOneArticle() {
        var context = context(new WikiBrief(null, null, null));
        tool.run(context, draft("Atemschutz", "Text"));

        var second = tool.run(context, draft("Noch einer", "Text"));

        assertEquals(AgentStepKind.ERROR, second.recorded());
    }
}
