/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.repository;

import dev.chojo.ember.feature.quiz.entity.CatalogMetadata;
import dev.chojo.ember.feature.quiz.entity.QuestionConfig;
import dev.chojo.ember.feature.quiz.entity.QuizQuestionType;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The one-off rewriting of gap questions into the bracket form, run twice over questions written the
 * way the earlier editor, sheets and AI left them.
 */
class GapTextMigrationTest extends RepositoryTestBase {
    private static final String PATCH = "database/postgresql/1/patch_93.sql";
    private static final String FROM = "-- A gap question writes every answer in square brackets";
    private static final String UNTIL = "-- Reading and editing members no longer bring member documents along.";

    private static int threeUnderscores;
    private static int mixedRuns;
    private static int textInTitle;
    private static int moreRunsThanAnswers;
    private static int withoutRuns;
    private static int alreadyBracketed;
    private static int english;

    @BeforeAll
    static void writeQuestionsAndMigrate() throws IOException, SQLException {
        var station = stationRepo.create("Gap Migration " + UUID.randomUUID());
        int catalog = quizCatalogRepo
                .create(station.id(), "Lücken", "", false, CatalogMetadata.none(), null)
                .id();
        threeUnderscores =
                question(catalog, "Ein C-Schlauch ist ___ lang.", "Ein C-Schlauch ist ___ lang.", "[\"15 Meter\"]");
        mixedRuns = question(catalog, "Hauptstädte", "The capital is _ and ____.", "[\"Paris\",\"Berlin\"]");
        textInTitle = question(catalog, "Der __ schützt den ______.", "", "[\"Helm\",\"Kopf\"]");
        moreRunsThanAnswers = question(catalog, "Lücken", "Erst __ dann __.", "[\"eins\"]");
        withoutRuns = question(catalog, "Wasser", "Wasser löscht", "[\"Feuer\"]");
        alreadyBracketed = question(catalog, "Klammern", "Ein [B-Schlauch] ist breit_er.", "[\"B-Schlauch\"]");
        var englishStation = stationRepo.create("Gap Migration en " + UUID.randomUUID());
        stationRepo.updateLocale(englishStation.id(), "en-GB");
        int englishCatalog = quizCatalogRepo
                .create(englishStation.id(), "Gaps", "", false, CatalogMetadata.none(), null)
                .id();
        english = question(englishCatalog, "Hose", "A C hose is ___ long.", "[\"15 metres\"]");

        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute(inSchema(patch()));
            statement.execute(inSchema(patch()));
        }
    }

    private static int question(int catalog, String title, String text, String answers) {
        return quizCatalogRepo
                .createQuestion(
                        catalog,
                        null,
                        QuizQuestionType.FILL_IN_THE_BLANK,
                        title,
                        "",
                        null,
                        1,
                        false,
                        "{\"text\":%s,\"answers\":%s,\"distractors\":[]}".formatted(quoted(text), answers),
                        0)
                .id();
    }

    private static String quoted(String text) {
        return "\"" + text.replace("\"", "\\\"") + "\"";
    }

    private static QuestionConfig.FillInTheBlank config(int id) {
        return (QuestionConfig.FillInTheBlank)
                quizCatalogRepo.findQuestionById(id).orElseThrow().config();
    }

    private static String title(int id) {
        return quizCatalogRepo.findQuestionById(id).orElseThrow().title();
    }

    @Test
    void aRunOfUnderscoresTakesTheAnswerAtItsPosition() {
        assertEquals(
                "Ein C-Schlauch ist [15 Meter] lang.", config(threeUnderscores).text());
        assertEquals(List.of("15 Meter"), config(threeUnderscores).answers());
    }

    /** One underscore or four: every run is one gap. */
    @Test
    void runsOfAnyLengthAreOneGapEach() {
        assertEquals("The capital is [Paris] and [Berlin].", config(mixedRuns).text());
    }

    /** A sheet row kept the sentence in the title and left the text empty. */
    @Test
    void anEmptyTextIsTakenFromTheTitle() {
        assertEquals("Der [Helm] schützt den [Kopf].", config(textInTitle).text());
    }

    @Test
    void aRunWithoutAnAnswerIsMarkedForFixing() {
        assertEquals("Erst [eins] dann [?].", config(moreRunsThanAnswers).text());
        assertEquals(List.of("eins", "?"), config(moreRunsThanAnswers).answers());
    }

    @Test
    void answersWithoutARunAreAddedToTheEnd() {
        assertEquals("Wasser löscht [Feuer]", config(withoutRuns).text());
    }

    /** A text already in brackets is left as it is, underscores and all, also on a second run. */
    @Test
    void aBracketedTextStaysAsItIs() {
        assertEquals("Ein [B-Schlauch] ist breit_er.", config(alreadyBracketed).text());
    }

    @Test
    void theTitleIsFixedInTheStationsLanguage() {
        assertEquals("Ergänze den Lückentext.", title(threeUnderscores));
        assertEquals("Fill in the gaps.", title(english));
    }

    private static String inSchema(String sql) {
        return sql.replace("ember_schema", schemaName);
    }

    private static String patch() throws IOException {
        try (var in = Objects.requireNonNull(
                GapTextMigrationTest.class.getClassLoader().getResourceAsStream(PATCH))) {
            var patch = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return patch.substring(patch.indexOf(FROM), patch.indexOf(UNTIL));
        }
    }
}
