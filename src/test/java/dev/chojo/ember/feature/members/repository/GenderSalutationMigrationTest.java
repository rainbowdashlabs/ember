/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Objects;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The one-off rewrite that gives the pronouns of every gender answer a salutation: the words of a predefined answer
 * take its salutation, any other answer none, and a salutation already there stays. It runs twice to show that a
 * second run changes nothing.
 */
class GenderSalutationMigrationTest extends RepositoryTestBase {
    private static final String PATCH = "database/postgresql/1/patch_101.sql";
    private static final String FROM =
            "-- The pronouns of a gender field's answer gain the salutation before the surname.";
    private static final ObjectMapper JSON = new ObjectMapper();

    private static Station station;
    private static int field;

    @BeforeAll
    static void writeAndMigrate() throws IOException, SQLException {
        station = stationRepo.create("Anrede " + UUID.randomUUID());
        String pronouns = """
                {"pronouns": {
                  "weiblich": {"de": {"subject": "sie", "object": "sie", "dative": "ihr", "possessive": "ihr"},
                               "en": {"subject": "she", "object": "her", "possessive": "her"}},
                  "männlich": {"de": {"subject": "er", "object": "ihn", "dative": "ihm", "possessive": "sein"}},
                  "divers": {"de": {"subject": "", "object": "", "dative": "", "possessive": ""}},
                  "eigene": {"de": {"subject": "sie", "object": "sie", "dative": "ihr", "possessive": "ihr",
                                    "salutation": "Dr."}},
                  "leer": null,
                  "halb": {"de": null}
                }}""";
        try (var connection = dataSource.getConnection();
                var statement = connection.prepareStatement(
                        "INSERT INTO " + schemaName + ".profile_field (station_id, name, field_type, config) "
                                + "VALUES (?, 'Geschlecht', 'GENDER', ?::jsonb) RETURNING id")) {
            statement.setInt(1, station.id());
            statement.setString(2, pronouns);
            try (var rows = statement.executeQuery()) {
                rows.next();
                field = rows.getInt(1);
            }
        }
        runMigration();
        runMigration();
    }

    @AfterAll
    static void cleanupStation() {
        stationRepo.delete(station.id());
    }

    /** The words of a predefined answer take its salutation in each language. */
    @Test
    void predefinedWordsTakeTheirSalutation() throws SQLException {
        var pronouns = pronouns();
        assertEquals("Frau", pronouns.at("/weiblich/de/salutation").asString());
        assertEquals("Ms", pronouns.at("/weiblich/en/salutation").asString());
        assertEquals("Herr", pronouns.at("/männlich/de/salutation").asString());
    }

    /** Any other answer takes none, and a salutation already there stays as it is. */
    @Test
    void otherAnswersTakeNoneAndOwnSalutationsStay() throws SQLException {
        var pronouns = pronouns();
        assertTrue(pronouns.at("/divers/de/salutation").isNull());
        assertEquals("Dr.", pronouns.at("/eigene/de/salutation").asString());
        assertTrue(pronouns.get("leer").isNull());
        assertTrue(pronouns.at("/halb/de").isNull());
    }

    private static JsonNode pronouns() throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.prepareStatement(
                        "SELECT config -> 'pronouns' FROM " + schemaName + ".profile_field WHERE id = ?")) {
            statement.setInt(1, field);
            try (var rows = statement.executeQuery()) {
                rows.next();
                return JSON.readTree(rows.getString(1));
            }
        }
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
                GenderSalutationMigrationTest.class.getClassLoader().getResourceAsStream(PATCH))) {
            var patch = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            int start = patch.indexOf(FROM);
            int next = patch.indexOf("\n\n-- ", start);
            return next == -1 ? patch.substring(start) : patch.substring(start, next);
        }
    }
}
