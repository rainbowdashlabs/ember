/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.tool;

import dev.chojo.ember.feature.agent.entity.ProposedQuestion;
import dev.chojo.ember.feature.agent.entity.QuestionBrief;
import dev.chojo.ember.feature.agent.runtime.AgentContext;
import dev.chojo.ember.feature.agent.runtime.ToolOutcome;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.feature.quiz.service.QuizGapText;
import dev.chojo.ember.feature.quiz.service.QuizProposalCheck;
import dev.chojo.ember.util.Json;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Takes one question into the run's proposals, after checking it the way a person's review would be spared: the
 * type is allowed, the config fits the type, the level and category fit the brief, the title is new, and every
 * source is a passage of a document the run actually read. A refused question comes back with what is wrong, so the
 * model corrects it in its next turn. Nothing is saved as a question here.
 */
@Singleton
public class ProposeQuestionTool extends QuestionTool {
    static final int MAX_TITLE = 500;

    @Override
    public String name() {
        return "propose_question";
    }

    @Override
    public String description() {
        return "Proposes one question for review. The config follows the schema question_types shows for the type. "
                + "Name every wiki passage the question rests on in sources, with the document's ref and the passage "
                + "quoted word for word from what wiki_read returned. Returns the problems when the question is "
                + "refused; correct them and propose it again.";
    }

    @Override
    public JsonObjectSchema parameters() {
        return JsonObjectSchema.builder()
                .addEnumProperty(
                        "type",
                        Arrays.stream(QuizQuestionType.values())
                                .filter(QuizQuestionType::writtenByAi)
                                .map(Enum::name)
                                .toList(),
                        "The question type, one of the allowed ones")
                .addStringProperty("title", "The question as the person answering it reads it")
                .addProperty(
                        "config",
                        JsonObjectSchema.builder()
                                .description("The config of the type, as question_types shows it")
                                .additionalProperties(true)
                                .build())
                .addIntegerProperty("difficulty", "The level from 1 to 10, within the catalog's range")
                .addIntegerProperty("categoryId", "The category id from catalog_overview; leave out for the default")
                .addProperty(
                        "sources",
                        WikiSources.parameter("The wiki passages the question rests on; empty only for a question "
                                + "from general knowledge, where that is allowed"))
                .required("type", "title", "config", "difficulty", "sources")
                .build();
    }

    @Override
    public ToolOutcome run(AgentContext context, JsonNode arguments) {
        var brief = brief(context);
        var proposals = context.state(Proposals.class, Proposals::new);
        if (proposals.count() >= brief.count()) {
            return ToolOutcome.refused("All " + brief.count() + " questions are proposed. Call finish.");
        }
        var problems = new ArrayList<String>();
        var type = typeOf(arguments.path("type").asString(""), brief, problems);
        String title = arguments.path("title").asString("").strip();
        JsonNode config = arguments.path("config");
        String name = QuizGapText.nameOf(title, config.toString());
        checkTitle(title, name, brief, proposals, problems);
        if (type != null) problems.addAll(QuizProposalCheck.problems(type, config));
        int difficulty = arguments.path("difficulty").asInt(0);
        if (difficulty < brief.difficultyMin() || difficulty > brief.difficultyMax()) {
            problems.add("The difficulty has to be between " + brief.difficultyMin() + " and " + brief.difficultyMax()
                    + ".");
        }
        Integer categoryId = categoryOf(arguments.path("categoryId"), brief, problems);
        var sources = WikiSources.of(arguments.path("sources"), context, problems);
        if (sources.isEmpty() && !brief.generalKnowledge()) {
            problems.add("Every question needs at least one wiki passage as its source.");
        }
        if (!problems.isEmpty() || type == null) {
            return ToolOutcome.refused("The question was not taken: " + String.join(" ", problems));
        }
        proposals.take(name);
        var proposal = new ProposedQuestion(
                type,
                title,
                QuizProposalCheck.cleaned(type, config),
                difficulty,
                categoryId,
                sources,
                sources.isEmpty());
        return ToolOutcome.proposal(
                "Proposed (" + proposals.count() + " of " + brief.count() + ").", Json.MAPPER.valueToTree(proposal));
    }

    private static @Nullable QuizQuestionType typeOf(String name, QuestionBrief brief, List<String> problems) {
        var type = Arrays.stream(QuizQuestionType.values())
                .filter(candidate -> candidate.name().equals(name))
                .findFirst();
        if (type.isEmpty() || !brief.types().contains(type.get())) {
            problems.add("The type has to be one of " + brief.types() + ".");
            return null;
        }
        return type.get();
    }

    /**
     * Refuses an empty or overlong title and a question the catalog or the run holds already. Questions are told
     * apart by their name: for a gap text with the fixed title its sentence, otherwise the title, the same way the
     * catalog's titles are listed.
     */
    private static void checkTitle(
            String title, String name, QuestionBrief brief, Proposals proposals, List<String> problems) {
        if (title.isEmpty()) {
            problems.add("The question needs a title.");
            return;
        }
        if (title.length() > MAX_TITLE) problems.add("The title may be at most " + MAX_TITLE + " characters long.");
        String key = normalized(name);
        boolean repeated = proposals.holds(key)
                || brief.existingTitles().stream()
                        .map(ProposeQuestionTool::normalized)
                        .anyMatch(key::equals);
        if (repeated) problems.add("A question with this title exists already; write a different one.");
    }

    private static @Nullable Integer categoryOf(JsonNode node, QuestionBrief brief, List<String> problems) {
        if (node.isMissingNode() || node.isNull()) return brief.categoryId();
        int id = node.asInt(-1);
        boolean known =
                node.isIntegralNumber() && brief.categories().stream().anyMatch(category -> category.id() == id);
        if (!known) {
            problems.add("The categoryId has to be one catalog_overview lists.");
            return null;
        }
        return id;
    }

    private static String normalized(String text) {
        return WikiSources.normalized(text);
    }

    /** The names of the questions proposed so far in a run, normalized, so the same one is not proposed twice. */
    static final class Proposals {
        private final Set<String> titles = new HashSet<>();

        void take(String name) {
            titles.add(normalized(name));
        }

        boolean holds(String normalizedTitle) {
            return titles.contains(normalizedTitle);
        }

        int count() {
            return titles.size();
        }
    }
}
