/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.attendance.entity.AttendanceFieldConfig;
import dev.chojo.ember.feature.attendance.entity.AttendanceTemplateField;
import dev.chojo.ember.feature.attendance.entity.SessionAudience;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The sheet that is printed to be signed, and the address at the foot of the page.
 *
 * <p>The PDF itself is compiled by a program outside the JVM, so what is checked here is that it is
 * produced at all for each shape the dialog can ask for: a document that fails to render answers
 * empty, which is what these assertions would catch.
 */
class AttendanceExportServiceTest extends RepositoryTestBase {

    private static AttendanceExportService service;
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int sessionId;

    @BeforeAll
    static void setup() {
        service = new AttendanceExportService(
                attendanceRepo,
                accountRepo,
                stationMemberRepo,
                memberGroupRepo,
                stationRepo,
                new Api(),
                new AttendanceAudienceService(attendanceRepo),
                newStationLogoService());
        station = stationRepo.create("Signing Station");
        account = accountRepo.create("signing-sheet@test.com", "Anna", "Schmidt");
        member = stationMemberRepo.create(station.id(), account.id());
        int templateId =
                attendanceRepo.createTemplate(station.id(), "Signing Template").id();
        var session = attendanceRepo.createSession(
                templateId,
                Instant.parse("2026-03-06T17:00:00Z"),
                Instant.parse("2026-03-06T19:00:00Z"),
                null,
                "Dienstabend",
                null);
        sessionId = session.id();
        attendanceRepo.createEntry(
                sessionId, member.id(), AttendanceEntry.AttendanceStatus.PRESENT, AttendanceEntry.EntrySource.EXPECTED);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    private static byte[] export(AttendanceExportService.SheetOptions options) {
        var pdf = service.exportSessionPdf(sessionId, "Max Mustermann", options);
        assertTrue(pdf.isPresent(), "the sheet was rendered");
        return pdf.get().bytes();
    }

    @Test
    void theSheetIsStillTheOneItAlwaysWasWhenNothingIsAskedFor() {
        assertTrue(export(AttendanceExportService.SheetOptions.PLAIN).length > 0);
    }

    @Test
    void aSheetToSignRenders() {
        var options = new AttendanceExportService.SheetOptions(true, null, 0, null);

        assertTrue(export(options).length > 0);
    }

    @Test
    void aSheetCanBeHeadedByHandAndCarryRoomForPeopleNobodyExpected() {
        var options = new AttendanceExportService.SheetOptions(true, "", 6, null);

        assertTrue(export(options).length > 0);
    }

    @Test
    void aSheetCanBeGivenATitleOfItsOwn() {
        var options = new AttendanceExportService.SheetOptions(false, "Jahreshauptversammlung", 0, null);

        assertTrue(export(options).length > 0);
    }

    /**
     * The printed sheet is sectioned by whom it expects: its groups first, then a section per user
     * type named in the station's language for whoever no group took, then everybody else.
     */
    @Test
    void theSheetIsSectionedByItsGroupsThenItsUserTypes() {
        var group = memberGroupRepo.create(station.id(), "Jugendgruppe");
        var youthAccount = accountRepo.create("sections-youth@test.com", "Jana", "Jung");
        var youth = stationMemberRepo.create(station.id(), youthAccount.id());
        memberGroupRepo.addMember(group.id(), youth.id());
        stationMemberRepo.setUserType(youth.id(), StationUserType.TEAM);
        var teamAccount = accountRepo.create("sections-team@test.com", "Tim", "Team");
        var team = stationMemberRepo.create(station.id(), teamAccount.id());
        stationMemberRepo.setUserType(team.id(), StationUserType.TEAM);
        stationMemberRepo.setUserType(member.id(), StationUserType.MEMBER);
        var entries = List.of(entryOf(1, youth.id()), entryOf(2, team.id()), entryOf(3, member.id()));

        var sections = service.sections(
                new SessionAudience(Set.of(StationUserType.TEAM, StationUserType.GUARDIAN), List.of(group.id())),
                entries,
                station.id(),
                "de",
                entry -> Map.of("id", String.valueOf(entry.memberId())));

        assertEquals(
                List.of("Jugendgruppe", "Team", "Sonstige"),
                sections.stream().map(AttendanceExportService.Section::name).toList());
        assertEquals(
                List.of(Map.of("id", String.valueOf(youth.id()))),
                sections.get(0).entries());
        assertEquals(
                List.of(Map.of("id", String.valueOf(team.id()))),
                sections.get(1).entries());
        assertEquals(
                List.of(Map.of("id", String.valueOf(member.id()))),
                sections.get(2).entries());

        memberGroupRepo.delete(group.id());
        accountRepo.delete(youthAccount.id());
        accountRepo.delete(teamAccount.id());
    }

    private static AttendanceEntry entryOf(int id, int memberId) {
        return new AttendanceEntry(
                id,
                sessionId,
                memberId,
                AttendanceEntry.AttendanceStatus.PRESENT,
                null,
                null,
                AttendanceEntry.EntrySource.EXPECTED,
                false);
    }

    private static AttendanceTemplateField fieldOf(int id, String name, FieldType type) {
        return new AttendanceTemplateField(id, 0, name, type, AttendanceFieldConfig.parse("{}"), id);
    }

    /**
     * The sheet's own answers are printed the way every export prints one: a yes in any stored shape
     * as a word in the station's language, a day as a day, members by name, and an empty answer not
     * at all.
     */
    @Test
    void theSheetsAnswersArePrintedAsEveryExportPrintsThem() {
        var fields = List.of(
                fieldOf(1, "Fahrzeug geprüft", FieldType.BOOLEAN),
                fieldOf(2, "Funk geprüft", FieldType.BOOLEAN),
                fieldOf(3, "Datum", FieldType.DATE),
                fieldOf(4, "Leitung", FieldType.MEMBER_LIST_OF_GROUP),
                fieldOf(5, "Bemerkung", FieldType.TEXT),
                fieldOf(6, "Thema", FieldType.TEXT));
        var values = Map.of(
                1, "\"1\"",
                2, "true",
                3, "\"2026-03-06\"",
                4, "[7,8]",
                5, "\"Übung \\\"Brand\\\"\"",
                6, "\"\"");

        var lines = AttendanceExportService.fieldLines(fields, values, Map.of(7, "Anna Berg"), "de");

        assertEquals(
                List.of(
                        new AttendanceExportService.NameValue("Fahrzeug geprüft", "Ja"),
                        new AttendanceExportService.NameValue("Funk geprüft", "Ja"),
                        new AttendanceExportService.NameValue("Datum", "06.03.2026"),
                        new AttendanceExportService.NameValue("Leitung", "Anna Berg"),
                        new AttendanceExportService.NameValue("Bemerkung", "Übung \"Brand\"")),
                lines);
        assertEquals(
                "Yes",
                AttendanceExportService.fieldLines(fields.subList(0, 1), values, Map.of(), "en")
                        .getFirst()
                        .value());
    }

    /**
     * Somebody who left the station keeps their line and their count, named as they were known when they
     * left, and never as a bare number. A sheet to sign shows what was recorded only when it is asked to.
     */
    @Test
    void aSheetNamesWhoLeftAndShowsTheStatusWhenAsked() throws Exception {
        int templateId = attendanceRepo.findSessionById(sessionId).orElseThrow().templateId();
        var own = attendanceRepo.createSession(
                templateId,
                Instant.parse("2026-03-13T17:00:00Z"),
                Instant.parse("2026-03-13T19:00:00Z"),
                null,
                "Übungsabend",
                null);
        var leftAccount = accountRepo.create("left-the-station@test.com", "Lars", "Weg");
        var left = stationMemberRepo.create(station.id(), leftAccount.id());
        attendanceRepo.createEntry(
                own.id(), member.id(), AttendanceEntry.AttendanceStatus.PRESENT, AttendanceEntry.EntrySource.EXPECTED);
        attendanceRepo.createEntry(
                own.id(), left.id(), AttendanceEntry.AttendanceStatus.ABSENT, AttendanceEntry.EntrySource.EXPECTED);
        stationMemberRepo.setDisplayNameAndClearAccount(left.id(), "Lars Weg");
        stationMemberRepo.setFormer(left.id(), true);
        accountRepo.delete(leftAccount.id());
        var waiting = stationMemberRepo.createWithoutAccount(station.id(), "Wanda Wartend");
        attendanceRepo.createEntry(
                own.id(), waiting.id(), AttendanceEntry.AttendanceStatus.PRESENT, AttendanceEntry.EntrySource.EXPECTED);
        try {
            String plain = textOf(own.id(), AttendanceExportService.SheetOptions.PLAIN);
            assertTrue(plain.contains("Schmidt"), plain);
            assertFalse(plain.contains("#" + left.id()), "no number stands in for who left");
            assertTrue(plain.contains("Lars Weg"), "who left is named as they were known: " + plain);
            assertTrue(plain.contains("Wanda Wartend"), "who has yet to link an account is still named: " + plain);
            assertTrue(plain.contains("Gesamt: 3"), "who left is in the counts: " + plain);

            String signedOnly = textOf(own.id(), new AttendanceExportService.SheetOptions(true, null, 0, null));
            assertTrue(signedOnly.contains("Unterschrift"), signedOnly);
            assertFalse(signedOnly.contains("Gesamt"), "a sheet to sign leaves the status off: " + signedOnly);
            assertFalse(signedOnly.contains("Anwesend"), signedOnly);

            String withStatus = textOf(own.id(), new AttendanceExportService.SheetOptions(true, null, 0, null, true));
            assertTrue(withStatus.contains("Unterschrift"), withStatus);
            assertTrue(withStatus.contains("Gesamt: 3"), "asked for, the counts are there: " + withStatus);
            assertTrue(withStatus.contains("Status"), withStatus);
        } finally {
            attendanceRepo.deleteSession(own.id());
            stationMemberRepo.delete(waiting.id());
            stationMemberRepo.delete(left.id());
        }
    }

    private static String textOf(int session, AttendanceExportService.SheetOptions options) throws Exception {
        var pdf = service.exportSessionPdf(session, "Max Mustermann", options).orElseThrow();
        try (var document = Loader.loadPDF(pdf.bytes())) {
            return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
        }
    }

    /** A sheet whose fields hold answers still renders, members named in them included. */
    @Test
    void aSheetWithAnsweredFieldsRenders() {
        int templateId = attendanceRepo.findSessionById(sessionId).orElseThrow().templateId();
        attendanceRepo.createTemplateField(
                templateId, "Fahrzeug geprüft", FieldType.BOOLEAN, AttendanceFieldConfig.parse("{}"), 0);
        attendanceRepo.createTemplateField(
                templateId, "Leitung", FieldType.MEMBER, AttendanceFieldConfig.parse("{}"), 1);
        var fields = attendanceRepo.findTemplateFields(templateId);
        attendanceRepo.setSessionField(sessionId, fields.get(0).id(), "\"1\"");
        attendanceRepo.setSessionField(sessionId, fields.get(1).id(), String.valueOf(member.id()));

        assertTrue(export(AttendanceExportService.SheetOptions.PLAIN).length > 0);
    }

    /** An answer names somebody still waiting to link an account, and somebody who left, as they were written down. */
    @Test
    void anAnswerNamesWhoIsWaitingToLinkAndWhoLeft() throws Exception {
        int templateId = attendanceRepo.findSessionById(sessionId).orElseThrow().templateId();
        var own = attendanceRepo.createSession(
                templateId,
                Instant.parse("2026-03-20T17:00:00Z"),
                Instant.parse("2026-03-20T19:00:00Z"),
                null,
                "Gruppenstunde",
                null);
        attendanceRepo.createTemplateField(
                templateId, "Betreuung", FieldType.MEMBER_LIST, AttendanceFieldConfig.parse("{}"), 5);
        var field = attendanceRepo.findTemplateFields(templateId).stream()
                .filter(f -> f.name().equals("Betreuung"))
                .findFirst()
                .orElseThrow();
        var waiting = stationMemberRepo.createWithoutAccount(station.id(), "Willi Wartend");
        var gone = stationMemberRepo.createWithoutAccount(station.id(), "Greta Gegangen");
        stationMemberRepo.setFormer(gone.id(), true);
        attendanceRepo.setSessionField(own.id(), field.id(), "[" + waiting.id() + "," + gone.id() + "]");
        try {
            String text = textOf(own.id(), AttendanceExportService.SheetOptions.PLAIN);
            assertTrue(text.contains("Willi Wartend"), text);
            assertTrue(text.contains("Greta Gegangen"), text);
            assertFalse(text.contains(String.valueOf(gone.id()) + ","), text);
        } finally {
            attendanceRepo.deleteSession(own.id());
            stationMemberRepo.delete(waiting.id());
            stationMemberRepo.delete(gone.id());
        }
    }

    /** More blank lines than fit on a page are cut back rather than refused. */
    @Test
    void theRoomForUnexpectedPeopleIsBounded() {
        var asked = new AttendanceExportService.SheetOptions(true, null, 500, null);

        assertEquals(AttendanceExportService.SheetOptions.MAX_BLANK_ROWS, asked.blankRows());
        assertEquals(0, new AttendanceExportService.SheetOptions(true, null, -3, null).blankRows());
    }

    /**
     * A station that hides the address still prints it where the export asks for it, and the other
     * way round: the dialog decides the one document, the setting decides the rest.
     */
    @Test
    void whatTheStationSettledOnIsWhatIsPrintedUnlessTheExportSaysOtherwise() {
        stationRepo.updatePdfHidesInstanceUrl(station.id(), true);

        assertTrue(export(AttendanceExportService.SheetOptions.PLAIN).length > 0);
        assertTrue(export(new AttendanceExportService.SheetOptions(false, null, 0, true)).length > 0);

        var hidden = stationRepo.findById(station.id()).orElseThrow();
        assertTrue(hidden.pdfHidesInstanceUrl(), "the export did not write the station's own answer");

        stationRepo.updatePdfHidesInstanceUrl(station.id(), false);
        assertFalse(stationRepo.findById(station.id()).orElseThrow().pdfHidesInstanceUrl());
    }
}
