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
import dev.chojo.ember.feature.agent.entity.QuestionBrief;
import dev.chojo.ember.feature.agent.entity.WikiDocument;
import dev.chojo.ember.feature.agent.entity.WikiDocumentRef;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ReadBudget;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.knowledgebase.entity.KbFileType;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.AiService;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.ObjectNode;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class QuestionToolsTest {
    private static final WikiDocumentRef REF = WikiDocumentRef.own(12);
    private static final UUID PARTNER = UUID.fromString("0000000a-0000-0000-0000-00000000000b");
    private static final String TEXT = "Der Atemschutzgeräteträger muss mindestens 18 Jahre alt sein & körperlich "
            + "geeignet. Die Einsatzdauer beträgt höchstens 30 Minuten.";

    private final ProposeQuestionTool propose = new ProposeQuestionTool();

    private static QuestionBrief brief(int count, boolean generalKnowledge) {
        return new QuestionBrief(
                5,
                "Atemschutz",
                "Grundlehrgang",
                7,
                List.of(new QuestionBrief.Category(7, "Technik"), new QuestionBrief.Category(8, "Recht")),
                count,
                3,
                6,
                List.of(QuizQuestionType.TRUE_FALSE, QuizQuestionType.ORDERING),
                generalKnowledge,
                List.of("Wie alt muss ein Atemschutzgeräteträger sein?"),
                "de");
    }

    private static AgentContext context(QuestionBrief brief) {
        var context = new AgentContext(StationSession.of(TestSessions.member(3)), "de", new ReadBudget(1000, 1000));
        context.keep(brief);
        var log = context.state(WikiReadLog.class, WikiReadLog::new);
        log.record(new WikiDocument(REF, "AS-Merkblatt", "/", KbFileType.PDF, null, 4, TEXT), 0, TEXT.length());
        return context;
    }

    private static ObjectNode question(String title) {
        var question = Json.MAPPER
                .createObjectNode()
                .put("type", "TRUE_FALSE")
                .put("title", title)
                .put("difficulty", 4);
        question.putObject("config").put("correctAnswer", true);
        question.putArray("sources")
                .addObject()
                .put("ref", "wiki:12")
                .put("passage", "mindestens 18  Jahre alt sein &amp; körperlich geeignet");
        return question;
    }

    @Test
    void theQuestionToolsNeedTheAgentPermissionAndTheQuiz() {
        for (var tool : List.of(propose, new CatalogOverviewTool(), new QuestionTypesTool(mock(AiService.class)))) {
            assertEquals(Optional.of(StationPermission.AI_AGENT_QUESTIONS), tool.permission());
            assertEquals(Set.of(StationModule.QUIZ), tool.modules());
            assertFalse(tool.writes());
            assertFalse(tool.description().isBlank());
        }
    }

    @Test
    void aFittingQuestionIsProposedWithItsSources() {
        var outcome = propose.run(context(brief(3, false)), question("Darf man mit 17 unter Atemschutz arbeiten?"));

        assertEquals(AgentStepKind.PROPOSAL, outcome.recorded());
        assertEquals("Proposed (1 of 3).", outcome.content());
        var proposal = outcome.details();
        assertEquals("TRUE_FALSE", proposal.path("type").asString());
        assertEquals(7, proposal.path("categoryId").asInt());
        assertEquals(4, proposal.path("difficulty").asInt());
        assertFalse(proposal.path("generalKnowledge").asBoolean());
        var source = proposal.path("sources").get(0);
        assertEquals("wiki:12", source.path("ref").asString());
        assertEquals("AS-Merkblatt", source.path("title").asString());
        assertEquals(4, source.path("version").asInt());
        assertEquals(12, source.path("fileId").asInt());
        assertTrue(source.path("partnerStationUid").isNull());
        assertEquals(
                "mindestens 18  Jahre alt sein & körperlich geeignet",
                source.path("excerpt").asString());
        assertTrue(proposal.path("config").path("correctAnswer").asBoolean());
    }

    @Test
    void theBriefsLimitsAreHeld() {
        var context = context(brief(3, false));
        var wrongType = question("Frage eins").put("type", "MULTIPLE_CHOICE");
        var tooEasy = question("Frage zwei").put("difficulty", 2);
        var foreignCategory = question("Frage drei").put("categoryId", 99);
        var repeated = question("wie alt muss ein  Atemschutzgeräteträger sein?");

        for (var refused : List.of(wrongType, tooEasy, foreignCategory, repeated)) {
            assertEquals(AgentStepKind.ERROR, propose.run(context, refused).recorded(), refused.toString());
        }
        assertTrue(propose.run(context, tooEasy).content().contains("between 3 and 6"));
    }

    @Test
    void aSourceHasToBeAPassageTheRunRead() {
        var context = context(brief(3, false));
        var unread = question("Frage A");
        ((ObjectNode) unread.path("sources").get(0)).put("ref", "partner:" + PARTNER + ":3");
        var invented = question("Frage B");
        ((ObjectNode) invented.path("sources").get(0)).put("passage", "Die Einsatzdauer beträgt 90 Minuten.");
        var noSource = question("Frage C");
        noSource.putArray("sources");

        assertTrue(propose.run(context, unread).content().contains("was never read"));
        assertTrue(propose.run(context, invented).content().contains("not in what was read"));
        assertTrue(propose.run(context, noSource).content().contains("needs at least one wiki passage"));
    }

    @Test
    void generalKnowledgeIsTakenWithoutSourcesWhereAllowed() {
        var question = question("Welche Farbe hat ein Feuerwehrauto?");
        question.putArray("sources");

        var outcome = propose.run(context(brief(3, true)), question);

        assertEquals(AgentStepKind.PROPOSAL, outcome.recorded());
        assertTrue(outcome.details().path("generalKnowledge").asBoolean());
    }

    @Test
    void theSameTitleIsTakenOnceAndTheCountEndsTheProposals() {
        var context = context(brief(2, false));

        assertEquals(
                AgentStepKind.PROPOSAL,
                propose.run(context, question("Frage eins")).recorded());
        assertEquals(
                AgentStepKind.ERROR,
                propose.run(context, question("FRAGE  eins")).recorded());
        assertEquals(
                AgentStepKind.PROPOSAL,
                propose.run(context, question("Frage zwei")).recorded());
        ToolOutcome third = propose.run(context, question("Frage drei"));
        assertTrue(third.content().startsWith("All 2 questions are proposed"));
    }

    @Test
    void gapTextsWithTheFixedTitleAreToldApartByTheirText() {
        var brief = new QuestionBrief(
                5,
                "Atemschutz",
                "",
                null,
                List.of(),
                3,
                1,
                10,
                List.of(QuizQuestionType.FILL_IN_THE_BLANK),
                true,
                List.of("Der Helm schützt den Kopf."),
                "de");
        var context = context(brief);

        var first = gap("Die [Einsatzdauer] beträgt höchstens [30] Minuten.");
        var second = gap("Ein Träger muss mindestens [18] Jahre alt sein.");
        var known = gap("Der [Helm] schützt den [Kopf].");

        assertEquals(AgentStepKind.PROPOSAL, propose.run(context, first).recorded());
        assertEquals(AgentStepKind.PROPOSAL, propose.run(context, second).recorded());
        assertTrue(propose.run(context, known).content().contains("exists already"));
        assertTrue(propose.run(context, first).content().contains("exists already"));
    }

    private static ObjectNode gap(String text) {
        var question = Json.MAPPER
                .createObjectNode()
                .put("type", "FILL_IN_THE_BLANK")
                .put("title", "Ergänze den Lückentext.")
                .put("difficulty", 4);
        var config = question.putObject("config").put("text", text);
        config.putArray("distractors").add("Rücken").add("Arm").add("Schlauch");
        question.putArray("sources");
        return question;
    }

    @Test
    void theProposalKeepsOnlyWhatTheTypeReads() {
        var question = question("Darf ein Atemschutzgeräteträger 17 sein?");
        ((ObjectNode) question.path("config")).put("invented", "x");

        var outcome = propose.run(context(brief(3, false)), question);

        assertEquals(AgentStepKind.PROPOSAL, outcome.recorded());
        assertTrue(outcome.details().path("config").path("invented").isMissingNode());
        assertTrue(outcome.details().path("config").path("correctAnswer").asBoolean());
    }

    @Test
    void escapedWikiTextIsReadBackAsWritten() {
        String text = "a < b & \"c\" > d &lt;";

        assertEquals(text, WikiTool.unescaped(WikiTool.escaped(text)));
    }

    @Test
    void aConfigThatDoesNotFitTheTypeIsNamed() {
        var ordering = question("Bringe in Reihenfolge").put("type", "ORDERING");
        ordering.putObject("config").putArray("items").add("nur einer");

        assertTrue(propose.run(context(brief(3, false)), ordering).content().contains("not a complete ORDERING"));
    }

    @Test
    void aRunWithoutBriefCannotUseTheTools() {
        var bare = new AgentContext(StationSession.of(TestSessions.member(3)), "de", new ReadBudget(10, 10));

        assertThrows(IllegalStateException.class, () -> propose.run(bare, question("x")));
    }

    @Test
    void theOverviewShowsTheCatalogAndItsLimits() {
        var outcome = new CatalogOverviewTool().run(context(brief(3, true)), Json.MAPPER.createObjectNode());

        assertTrue(outcome.content().contains("Catalog: Atemschutz"));
        assertTrue(outcome.content().contains("Difficulty: levels 3 to 6 of 10"));
        assertTrue(outcome.content().contains("Allowed types: TRUE_FALSE, ORDERING"));
        assertTrue(outcome.content().contains("- id 8: Recht"));
        assertTrue(outcome.content().contains("- Wie alt muss ein Atemschutzgeräteträger sein?"));
        assertTrue(outcome.content().contains("allowed, marked as general knowledge"));
        assertEquals(1, outcome.details().path("questions").asInt());
    }

    @Test
    void theTypesAreDescribedByTheirPrompts() {
        var ai = mock(AiService.class);
        when(ai.typePrompt(QuizQuestionType.TRUE_FALSE, "de")).thenReturn("Wahr oder falsch");
        when(ai.typePrompt(QuizQuestionType.ORDERING, "de")).thenReturn("Reihenfolge");

        var outcome = new QuestionTypesTool(ai).run(context(brief(3, false)), Json.MAPPER.createObjectNode());

        assertTrue(outcome.content().startsWith(QuestionTypesTool.HOW_TO_READ));
        assertTrue(outcome.content().contains("## TRUE_FALSE\nWahr oder falsch"));
        assertTrue(outcome.content().contains("## ORDERING\nReihenfolge"));
        assertEquals(2, outcome.details().path("types").size());
    }
}
