/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.waitinglist.repository;

import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The one-off rewrite that takes the quotes off fields in stored waiting-list formulas, run over formulas
 * written for the old evaluator. It runs twice to show that a second run changes nothing.
 */
class WaitingListFormulaMigrationTest extends RepositoryTestBase {
    private static final String PATCH = "database/postgresql/1/patch_101.sql";
    private static final String FROM = "-- Waiting-list formulas no longer paste the values of fields into their text";

    private static Station station;
    private static int quoted;
    private static int quotedTwice;
    private static int alreadyClean;
    private static int textWithAField;
    private static int withoutFormula;

    @BeforeAll
    static void writeAndMigrate() throws IOException, SQLException {
        station = stationRepo.create("Waiting List Formulas " + UUID.randomUUID());
        quoted = listWith("age([Geburtsdatum]) * (\"[Erfahrung]\" == \"fortgeschritten\" ? 2 : 1)");
        quotedTwice = listWith("(\"[Geschlecht]\" == \"w\") * 10 + (\"[Ort]\" != \"Berlin\") * 2");
        alreadyClean = listWith("[Alter] * 2 + [wartezeit_monate]");
        textWithAField = listWith("\"Herr [Name]\" == \"x\"");
        withoutFormula = listWith(null);

        runMigration();
        runMigration();
    }

    @AfterAll
    static void cleanupStation() {
        stationRepo.delete(station.id());
    }

    /** A field in quotes loses them, and the rest of the formula stays as it was. */
    @Test
    void aQuotedFieldLosesItsQuotes() {
        assertEquals("age([Geburtsdatum]) * ([Erfahrung] == \"fortgeschritten\" ? 2 : 1)", formulaOf(quoted));
    }

    /** Every quoted field of a formula loses its quotes. */
    @Test
    void everyQuotedFieldLosesItsQuotes() {
        assertEquals("([Geschlecht] == \"w\") * 10 + ([Ort] != \"Berlin\") * 2", formulaOf(quotedTwice));
    }

    /** A formula without quoted fields, and a text that only holds a field among other words, stay as they are. */
    @Test
    void otherFormulasStayAsTheyAre() {
        assertEquals("[Alter] * 2 + [wartezeit_monate]", formulaOf(alreadyClean));
        assertEquals("\"Herr [Name]\" == \"x\"", formulaOf(textWithAField));
    }

    /** A list without a formula keeps having none. */
    @Test
    void aListWithoutAFormulaKeepsNone() {
        assertNull(formulaOf(withoutFormula));
    }

    private static int listWith(@Nullable String formula) {
        return waitingListRepo
                .create(
                        station.id(),
                        "Liste " + UUID.randomUUID(),
                        "",
                        formula,
                        30,
                        null,
                        null,
                        0,
                        false,
                        false,
                        null,
                        null)
                .id();
    }

    private static @Nullable String formulaOf(int listId) {
        return waitingListRepo.findById(listId).orElseThrow().scoringFormula();
    }

    private static void runMigration() throws IOException, SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute(section().replace("ember_schema", schemaName));
        }
    }

    /** The rewrite alone: its section of the release patch, up to the next section or the end. */
    private static String section() throws IOException {
        try (var in = Objects.requireNonNull(
                WaitingListFormulaMigrationTest.class.getClassLoader().getResourceAsStream(PATCH))) {
            var patch = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            int start = patch.indexOf(FROM);
            int next = patch.indexOf("\n\n-- ", start);
            return next == -1 ? patch.substring(start) : patch.substring(start, next);
        }
    }
}
