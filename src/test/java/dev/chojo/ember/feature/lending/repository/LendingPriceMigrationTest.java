/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Json;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The migration that gives an offer and a loan line one price per unit carries the single price every row had over to
 * the column of its unit, and rewrites the lines a guest's waiting request keeps, so nothing priced before loses its
 * price.
 *
 * <p>The database of this test is already migrated, so the old shape is put back by hand, filled, and the block of the
 * patch run over it once more, which is exactly what it met on a database that had prices.
 */
class LendingPriceMigrationTest extends RepositoryTestBase {
    private static final String PATCH = "database/postgresql/1/patch_101.sql";
    private static final String FROM = "-- Lending: an offer and a loan line carry a price per day";
    private static final LocalDate FIRST = LocalDate.of(2026, 12, 20);

    private static final LendingRepository loans = new LendingRepository();
    private static final LendingTermsRepository terms = new LendingTermsRepository();

    private static Station lender;
    private static Account account;
    private static StationMember member;
    private static int inventoryId;
    private static int otherInventoryId;

    @BeforeAll
    static void setup() {
        lender = stationRepo.create("PriceMigrationLender");
        account = accountRepo.create("price-migration@test.com", "Preis", "Migration");
        member = stationMemberRepo.create(lender.id(), account.id());
        inventoryId = inventoryRepo
                .create(lender.id(), "PriceMigrationInventory", InventoryType.INTERNAL, false)
                .id();
        otherInventoryId = inventoryRepo
                .create(lender.id(), "PriceMigrationOther", InventoryType.INTERNAL, false)
                .id();
    }

    @AfterAll
    static void cleanup() throws SQLException {
        execute("DELETE FROM lending_request WHERE owning_station_uid = '%s';".formatted(lender.uid()));
        stationRepo.delete(lender.id());
        accountRepo.delete(account.id());
    }

    /** A price per day, per weekend and per rental lands in the column of its unit, with its note. */
    @Test
    void eachSinglePriceLandsInTheColumnOfItsUnit() throws Exception {
        var loan = loans.createBorrowerLoan(
                lender.uid(), new LoanBorrower.Member(member.id(), "Mia Muster"), FIRST, FIRST, null, "", null);
        var day = line(loan.id());
        var weekend = line(loan.id());
        var rental = line(loan.id());
        var none = line(loan.id());
        restoreSinglePrice();
        execute("INSERT INTO lending_terms(station_id, audience, inventory_id, price_cents, price_unit, price_note) "
                + "VALUES (%d, 'PUBLIC', %d, 1200, 'PER_WEEKEND', 'Pfand')".formatted(lender.id(), inventoryId));
        execute("INSERT INTO lending_terms(station_id, audience, inventory_id, price_cents, price_unit) "
                + "VALUES (%d, 'MEMBERS', %d, 150, 'PER_DAY')".formatted(lender.id(), inventoryId));
        execute("INSERT INTO lending_terms(station_id, audience, inventory_id, price_cents, price_unit) "
                + "VALUES (%d, 'PUBLIC', %d, 4000, 'PER_RENTAL')".formatted(lender.id(), otherInventoryId));
        execute("UPDATE lending_request_item SET price_cents = 300, price_unit = 'PER_DAY', price_note = 'Kaution' "
                + "WHERE id = " + day);
        execute("UPDATE lending_request_item SET price_cents = 800, price_unit = 'PER_WEEKEND' WHERE id = " + weekend);
        execute("UPDATE lending_request_item SET price_cents = 2500, price_unit = 'PER_RENTAL' WHERE id = " + rental);
        int pending = pendingRequest(
                "[{\"inventoryId\":%d,\"quantity\":2,\"price\":{\"cents\":450,\"unit\":\"PER_DAY\",\"note\":\"Bar\"}},"
                                .formatted(inventoryId)
                        + "{\"inventoryId\":%d,\"quantity\":1,\"price\":null}]".formatted(inventoryId));

        migrate();

        var prices = loans.findLinePrices(loan.id());
        assertEquals(new LinePrice(300, null, null, null, "Kaution"), prices.get(day));
        assertEquals(new LinePrice(null, 800, null, null, null), prices.get(weekend));
        assertEquals(new LinePrice(null, null, null, 2500, null), prices.get(rental));
        assertEquals(null, prices.get(none));
        assertEquals(new LinePrice(null, 1200, null, null, "Pfand"), termsOf(LendingAudience.PUBLIC, inventoryId));
        assertEquals(new LinePrice(150, null, null, null, null), termsOf(LendingAudience.MEMBERS, inventoryId));
        assertEquals(new LinePrice(null, null, null, 4000, null), termsOf(LendingAudience.PUBLIC, otherInventoryId));
        List<Map<String, Object>> lines = Json.MAPPER.readValue(pendingLines(pending), List.class);
        assertEquals(Map.of("dayCents", 450, "note", "Bar"), lines.getFirst().get("price"));
        assertEquals(null, lines.get(1).get("price"));
    }

    private static LinePrice termsOf(LendingAudience audience, int inventory) {
        return terms.findByStation(lender.id(), audience).stream()
                .filter(row -> row.inventoryId() != null && row.inventoryId() == inventory)
                .findFirst()
                .orElseThrow()
                .price();
    }

    private static int line(int loanId) {
        return loans.addRequestItem(
                        loanId,
                        inventoryId,
                        null,
                        null,
                        1,
                        null,
                        new LendingRepository.OfferedIds(inventoryId, null, null),
                        null)
                .id();
    }

    private static int pendingRequest(String lines) {
        return query("""
                        INSERT INTO lending_guest_pending(station_id, name, mail, lines, date_from, date_to, consent_at,
                                                          token_hash)
                        VALUES (:station_id, 'Gast', 'gast@example.test', CAST(:lines AS JSONB), :day, :day, now(),
                                'migration-token')
                        RETURNING id;""")
                .single(call().bind("station_id", lender.id())
                        .bind("lines", lines)
                        .bind("day", FIRST))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    private static String pendingLines(int id) {
        return query("SELECT lines::TEXT AS lines FROM lending_guest_pending WHERE id = :id;")
                .single(call().bind("id", id))
                .map(row -> row.getString("lines"))
                .first()
                .orElseThrow();
    }

    /** Puts the single price of the shape before back on both tables, with its constraints, as an old database had it. */
    private static void restoreSinglePrice() throws SQLException {
        for (String table : List.of("lending_terms", "lending_request_item")) {
            execute("""
                    ALTER TABLE %1$s
                        DROP COLUMN price_day_cents,
                        DROP COLUMN price_weekend_cents,
                        DROP COLUMN price_week_cents,
                        DROP COLUMN price_rental_cents,
                        ADD COLUMN price_cents INTEGER NULL,
                        ADD COLUMN price_unit TEXT NULL,
                        ADD CONSTRAINT %1$s_price CHECK (price_cents IS NULL OR price_cents >= 0),
                        ADD CONSTRAINT %1$s_unit CHECK (price_unit IN ('PER_RENTAL', 'PER_DAY', 'PER_WEEKEND')),
                        ADD CONSTRAINT %1$s_priced CHECK ((price_cents IS NULL) = (price_unit IS NULL));""".formatted(table));
        }
    }

    /** Runs the block of the patch that moves the prices, and nothing after it. */
    private static void migrate() throws IOException, SQLException {
        String patch;
        try (var in = Objects.requireNonNull(
                LendingPriceMigrationTest.class.getClassLoader().getResourceAsStream(PATCH))) {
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
