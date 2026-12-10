/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.station.transfer;

import dev.chojo.ember.tracking.engine.GenericTableImporter.IdRemapper;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LendingRowScopeTest {

    /** A request exported without a sound last day arrives with its first day as its last. */
    @Test
    void aRequestWithoutALastDayArrivesWithItsFirstDay() {
        assertEquals(
                "2026-05-02",
                LendingRowScope.withLastDay(row("2026-05-02", null)).get("requested_date_to"));

        var named = row("2026-05-02", "2026-05-09");
        assertSame(named, LendingRowScope.withLastDay(named), "a last day already given stays as it is");
        assertEquals(
                "2026-05-02",
                LendingRowScope.withLastDay(row("2026-05-02", "2026-04-28")).get("requested_date_to"),
                "a last day before the first is settled like a missing one");
    }

    private static final UUID IMPORTED = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID ELSEWHERE = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private static Map<String, Object> loan(int id, String kind, UUID owning) {
        var row = row("2026-05-02", "2026-05-04");
        row.put("id", id);
        row.put("borrower_kind", kind);
        row.put("owning_station_uid", owning.toString());
        row.put("requesting_station_uid", null);
        return row;
    }

    private static Map<String, Object> message(int requestId, String kind, @Nullable UUID sender) {
        var row = new HashMap<String, Object>();
        row.put("request_id", requestId);
        row.put("sender_kind", kind);
        row.put("sender_station_uid", sender == null ? null : sender.toString());
        return row;
    }

    /** A loan to a member or a guest has no other station and moves with the station that lends it. */
    @Test
    void aLoanToAPersonArrivesWithTheStationThatLendsIt() {
        var context = new StationImportContext(1, new IdRemapper());

        var kept = LendingRowScope.requests(
                context, IMPORTED, List.of(loan(1, "MEMBER", IMPORTED), loan(2, "GUEST", IMPORTED)));

        assertEquals(List.of(1, 2), kept.stream().map(row -> row.get("id")).toList());
        assertTrue(context.tookLoanToAPerson(1));
        assertEquals(Set.of(IMPORTED), context.lendingPartiesOf(2));
    }

    @Test
    void aLoanToAPersonOfAnotherStationStaysBehind() {
        var context = new StationImportContext(1, new IdRemapper());

        assertEquals(List.of(), LendingRowScope.requests(context, IMPORTED, List.of(loan(3, "MEMBER", ELSEWHERE))));
        assertFalse(context.tookLoanToAPerson(3));
    }

    /** The borrower's messages come with their loan, the station's own as they always did. */
    @Test
    void theMessagesOfALoanToAPersonArriveWithIt() {
        var context = new StationImportContext(1, new IdRemapper());
        LendingRowScope.requests(context, IMPORTED, List.of(loan(4, "MEMBER", IMPORTED)));

        var kept = LendingRowScope.messages(
                context,
                List.of(
                        message(4, "MEMBER", null),
                        message(4, "STATION", IMPORTED),
                        message(4, "STATION", ELSEWHERE),
                        message(5, "GUEST", null)));

        assertEquals(
                List.of("MEMBER", "STATION"),
                kept.stream().map(row -> row.get("sender_kind")).toList());
        assertEquals(IMPORTED.toString(), kept.get(1).get("sender_station_uid"));
    }

    private static Map<String, Object> row(String from, String to) {
        var row = new HashMap<String, Object>();
        row.put("requested_date_from", from);
        row.put("requested_date_to", to);
        return row;
    }
}
