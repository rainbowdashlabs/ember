/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.SystemRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Objects;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** Reading the sheets of a spreadsheet over HTTP, for anybody signed in to a station. */
class UtilRoutesTest extends RepositoryTestBase {
    private static final String SHEETS = PREFIX + "/util/spreadsheet/sheets";

    private Station station;
    private Account account;
    private StationMember member;
    private RouteHarness harness;

    @BeforeEach
    void setUp() {
        station = stationRepo.create("SpreadsheetRouteStation");
        account = accountRepo.create("spreadsheetroute@test.example", "Sheet", "Reader");
        member = stationMemberRepo.create(station.id(), account.id());
        harness = RouteHarness.serving(new UtilRoutes()).withStations(stationRepo);
    }

    @AfterEach
    void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private Response upload(String fileName, byte[] data) {
        return harness.request(client -> client.request(
                SHEETS,
                harness.as(signedIn(member, StationPermission.LOGIN)).andThen(TestUploads.multipart(fileName, data))));
    }

    @Test
    void everySheetOfAWorkbookComesBackAsCsv() throws IOException {
        byte[] workbook;
        try (var in =
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("spreadsheet/sheets.xlsx"))) {
            workbook = in.readAllBytes();
        }

        var response = upload("Liste.xlsx", workbook);
        assertEquals(200, response.code());
        var sheets = json(response).get("sheets");
        assertEquals(2, sheets.size());
        assertEquals("Zweites Blatt", sheets.get(0).get("name").asString());
        assertEquals("Name\nErika\n", sheets.get(0).get("csv").asString());
        assertEquals("Übungen & Kurse", sheets.get(1).get("name").asString());
    }

    @Test
    void somethingThatOnlyLooksLikeAWorkbookIsNotRead() {
        assertEquals(
                SystemRefusal.SPREADSHEET_NOT_READ,
                refusalOf(upload("liste.xlsx", "kein Arbeitsblatt".repeat(50).getBytes())));
    }

    @Test
    void aWorkbookWithoutAFilledCellIsNotRead() throws IOException {
        byte[] workbook;
        try (var in =
                Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("spreadsheet/empty.ods"))) {
            workbook = in.readAllBytes();
        }

        assertEquals(SystemRefusal.SPREADSHEET_NOT_READ, refusalOf(upload("leer.ods", workbook)));
    }

    @Test
    void anUploadWithoutAFileIsRefused() {
        var response = harness.request(
                client -> client.post(SHEETS, "{}", harness.as(signedIn(member, StationPermission.LOGIN))));

        assertEquals(SystemRefusal.SPREADSHEET_UPLOAD_MISSING_FILE, refusalOf(response));
    }

    @Test
    void nobodyWhoIsNotSignedInHasASpreadsheetRead() {
        var response = harness.request(
                client -> client.request(SHEETS, TestUploads.multipart("liste.xlsx", new byte[] {1, 2, 3})));

        assertEquals(401, response.code());
    }

    @Test
    void aFileThatIsNoSpreadsheetIsNotRead() {
        assertEquals(
                SystemRefusal.SPREADSHEET_KIND_NOT_TAKEN, refusalOf(upload("liste.csv", "Name\nHans\n".getBytes())));
    }

    @Test
    void aSpreadsheetOverTenMegabytesIsNotRead() {
        assertEquals(
                SystemRefusal.SPREADSHEET_TOO_LARGE, refusalOf(upload("riesig.ods", new byte[10 * 1024 * 1024 + 1])));
    }
}
