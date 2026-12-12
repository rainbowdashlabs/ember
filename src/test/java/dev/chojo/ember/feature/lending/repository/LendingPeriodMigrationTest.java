/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Objects;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The migration that bounds every loan takes the longest period a station set for its public rental as the station's
 * bound for all lending, so a station keeps what it set.
 *
 * <p>The database of this test is already migrated, so the old shape is put back by hand, filled, and the block of the
 * patch run over it once more.
 */
class LendingPeriodMigrationTest extends RepositoryTestBase {
    private static final String PATCH = "database/postgresql/1/patch_101.sql";
    private static final String FROM = "-- Lending: the longest a loan of a station may last";

    private static Station rents;
    private static Station plain;

    @BeforeAll
    static void setup() {
        rents = stationRepo.create("PeriodMigrationRents");
        plain = stationRepo.create("PeriodMigrationPlain");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(rents.id());
        stationRepo.delete(plain.id());
    }

    /** A station's rental bound becomes its bound for all lending; a station without rental settings keeps none. */
    @Test
    void theRentalBoundBecomesTheStations() throws Exception {
        execute("""
                DROP TABLE lending_settings;
                ALTER TABLE lending_terms DROP COLUMN longest_days;
                ALTER TABLE lending_rental_settings
                    ADD COLUMN longest_days INTEGER NOT NULL DEFAULT 14,
                    ADD CONSTRAINT lending_rental_settings_longest CHECK (longest_days BETWEEN 1 AND 365);""");
        execute("INSERT INTO lending_rental_settings(station_id, enabled, longest_days) VALUES (%d, FALSE, 21);"
                .formatted(rents.id()));

        migrate();

        var settings = new LendingSettingsRepository();
        assertEquals(Optional.of(21), settings.findLongestDays(rents.id()));
        assertEquals(Optional.empty(), settings.findLongestDays(plain.id()));
        assertEquals(
                21,
                new RentalSettingsRepository().find(rents.id()).orElseThrow().longestDays());
    }

    /** Runs the block of the patch that bounds every loan, and nothing after it. */
    private static void migrate() throws IOException, SQLException {
        String patch;
        try (var in = Objects.requireNonNull(
                LendingPeriodMigrationTest.class.getClassLoader().getResourceAsStream(PATCH))) {
            patch = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        int from = patch.indexOf(FROM);
        int next = patch.indexOf("\n-- ", from + FROM.length());
        String block = next < 0 ? patch.substring(from) : patch.substring(from, next);
        execute(block.replace("ember_schema", schemaName));
    }

    private static void execute(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }
}
