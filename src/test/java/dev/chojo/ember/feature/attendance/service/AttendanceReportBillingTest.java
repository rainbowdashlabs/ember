/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.attendance.entity.CaregiverKey;
import dev.chojo.ember.feature.attendance.repository.AttendanceTimeRuleRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.CsvWriter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The report billed with a caregiver key: one caregiver per started group of children, the hours of more
 * caregivers counted by their share, and every caregiver's shares added up before they are rounded up to full hours.
 */
class AttendanceReportBillingTest extends RepositoryTestBase {

    private static final Instant SATURDAY = Instant.parse("2026-05-09T08:00:00Z");
    private static AttendanceReportService service;
    private static Station station;
    private static final List<Account> accounts = new ArrayList<>();
    private static final List<StationMember> caregivers = new ArrayList<>();
    private static final List<StationMember> children = new ArrayList<>();
    private static int caregiverGroup;
    private static int childGroup;
    private static int templateId;

    @BeforeAll
    static void setup() {
        service = new AttendanceReportService(
                attendanceRepo,
                stationMemberRepo,
                accountRepo,
                stationRepo,
                memberGroupRepo,
                new Api(),
                newStationLogoService(),
                new AttendanceTimeRuleRepository(),
                restrictionService);
        station = stationRepo.create("Billing Station");
        caregiverGroup = memberGroupRepo.create(station.id(), "Betreuer").id();
        childGroup = memberGroupRepo.create(station.id(), "Kinder").id();
        for (int i = 0; i < 3; i++) caregivers.add(person("betreuer" + i, "Betreuer" + i, caregiverGroup));
        for (int i = 0; i < 12; i++) children.add(person("kind" + i, "Kind" + (char) ('A' + i), childGroup));
        templateId =
                attendanceRepo.createTemplate(station.id(), "Gruppenstunde").id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accounts.forEach(account -> accountRepo.delete(account.id()));
    }

    private static StationMember person(String mail, String firstName, int groupId) {
        var account = accountRepo.create(mail + "@billing.test", firstName, "Test");
        accounts.add(account);
        var member = stationMemberRepo.create(station.id(), account.id());
        memberGroupRepo.addMember(groupId, member.id());
        return member;
    }

    private static void sheet(Instant start, int hours, List<StationMember> present) {
        var session = attendanceRepo.createSession(
                templateId, start, start.plus(hours, ChronoUnit.HOURS), null, "Dienst", null);
        for (var member : present) {
            attendanceRepo.createEntry(
                    session.id(),
                    member.id(),
                    AttendanceEntry.AttendanceStatus.PRESENT,
                    AttendanceEntry.EntrySource.EXPECTED);
        }
    }

    private static CaregiverKey key(boolean participants) {
        return new CaregiverKey(List.of(), List.of(childGroup), 8, 1, participants);
    }

    private static AttendanceReportService.ReportData report(CaregiverKey key) {
        return service.buildReport(
                station.id(),
                List.of(),
                List.of(caregiverGroup),
                SATURDAY.minus(1, ChronoUnit.DAYS),
                SATURDAY.plus(10, ChronoUnit.DAYS),
                "exact",
                key);
    }

    /**
     * Twelve children and three caregivers for two hours make two caregivers billable, so each one's two hours
     * count by two thirds. Three children and three caregivers for an hour make one billable, a third each. A
     * caregiver's shares add up to an hour and two thirds, billed as two full hours.
     */
    @Test
    void sharesAreAddedUpPerCaregiverAndRoundedUpOnce() {
        var morning = new ArrayList<>(caregivers);
        morning.addAll(children);
        sheet(SATURDAY, 2, morning);
        var evening = new ArrayList<>(caregivers);
        evening.addAll(children.subList(0, 3));
        sheet(SATURDAY.plus(1, ChronoUnit.DAYS), 1, evening);

        var report = report(key(true));

        assertEquals(8, report.childrenPerCaregiver());
        var first = report.sessions().getFirst();
        assertEquals(12, first.children());
        assertEquals(2, first.billableCaregivers());
        assertEquals(2.0 / 3, first.share(), 1e-9);
        assertEquals(4.0 / 3, first.entries().getFirst().billableHours(), 1e-9);
        assertEquals(12, first.participants().size());
        assertEquals("KindA Test", first.participants().getFirst());
        var second = report.sessions().get(1);
        assertEquals(1, second.billableCaregivers());
        assertEquals(List.of("KindA Test", "KindB Test", "KindC Test"), second.participants());
        assertEquals(3, report.members().size());
        report.members().forEach(member -> {
            assertEquals(3.0, member.totalHours(), 1e-9);
            assertEquals(2.0, member.billableHours());
        });

        var plain = report(null);
        assertNull(plain.childrenPerCaregiver());
        assertNull(plain.members().getFirst().billableHours());
        assertNull(plain.sessions().getFirst().children());
        assertTrue(report(key(false)).sessions().getFirst().participants().isEmpty());

        var csv = service.exportReportCsv(
                        station.id(),
                        List.of(),
                        List.of(caregiverGroup),
                        SATURDAY.minus(1, ChronoUnit.DAYS),
                        SATURDAY.plus(10, ChronoUnit.DAYS),
                        "exact",
                        "custom",
                        CsvWriter.Separator.SEMICOLON,
                        key(true))
                .orElseThrow();
        String text = new String(csv.bytes(), StandardCharsets.UTF_8);
        assertTrue(text.contains("Abrechenbare Stunden"), text);
        assertTrue(text.contains(";3,0;0;0;2"), text);

        for (String locale : List.of("de-DE", "en")) {
            stationRepo.updateLocale(station.id(), locale);
            for (String period : List.of("custom", "quarter", "year")) {
                var pdf = service.exportReportPdf(
                        station.id(),
                        List.of(),
                        List.of(caregiverGroup),
                        SATURDAY.minus(1, ChronoUnit.DAYS),
                        SATURDAY.plus(10, ChronoUnit.DAYS),
                        "exact",
                        "Test",
                        period,
                        key(true));
                assertTrue(pdf.isPresent(), "the billed " + period + " printout renders in " + locale);
            }
        }
        stationRepo.updateLocale(station.id(), "de-DE");
    }

    /**
     * A sheet marked to bill all caregivers makes all three present billable with their whole two hours, though two
     * children would bill only one of them under the key.
     */
    @Test
    void aSheetBillingAllCaregiversIgnoresTheChildren() {
        var start = SATURDAY.plus(20, ChronoUnit.DAYS);
        var present = new ArrayList<>(caregivers);
        present.addAll(children.subList(0, 2));
        var session = attendanceRepo.createSession(
                templateId, start, start.plus(2, ChronoUnit.HOURS), null, "Betreuerschulung", null);
        for (var member : present) {
            attendanceRepo.createEntry(
                    session.id(),
                    member.id(),
                    AttendanceEntry.AttendanceStatus.PRESENT,
                    AttendanceEntry.EntrySource.EXPECTED);
        }
        attendanceRepo.updateSession(
                session.id(), start, start.plus(2, ChronoUnit.HOURS), "Betreuerschulung", null, true);

        var report = service.buildReport(
                station.id(),
                List.of(),
                List.of(caregiverGroup),
                start.minus(1, ChronoUnit.DAYS),
                start.plus(1, ChronoUnit.DAYS),
                "exact",
                key(false));

        var only = report.sessions().getFirst();
        assertEquals(2, only.children());
        assertEquals(3, only.billableCaregivers());
        assertEquals(1.0, only.share(), 1e-9);
        report.members().forEach(member -> assertEquals(2.0, member.billableHours()));
        attendanceRepo.deleteSession(session.id());
    }

    /**
     * Two caregivers for the first ten children and one more per started ten beyond them: two up to ten children,
     * three from eleven, four from twenty-one and five from thirty-one.
     */
    @Test
    void theFirstGroupBillsItsOwnCountAndEveryFurtherGroupOneMore() {
        assertEquals(0, CaregiverKey.billableCaregivers(0, 10, 2));
        assertEquals(2, CaregiverKey.billableCaregivers(1, 10, 2));
        assertEquals(2, CaregiverKey.billableCaregivers(10, 10, 2));
        assertEquals(3, CaregiverKey.billableCaregivers(11, 10, 2));
        assertEquals(3, CaregiverKey.billableCaregivers(20, 10, 2));
        assertEquals(4, CaregiverKey.billableCaregivers(21, 10, 2));
        assertEquals(5, CaregiverKey.billableCaregivers(31, 10, 2));
    }

    /** One caregiver per started group of children, none without children, and never more than all of them. */
    @Test
    void theKeyCountsStartedGroupsAndCapsTheShare() {
        assertEquals(0, CaregiverKey.billableCaregivers(0, 8, 1));
        assertEquals(1, CaregiverKey.billableCaregivers(3, 8, 1));
        assertEquals(1, CaregiverKey.billableCaregivers(8, 8, 1));
        assertEquals(2, CaregiverKey.billableCaregivers(9, 8, 1));
        assertEquals(1.0, CaregiverKey.share(2, 1));
        assertEquals(0.5, CaregiverKey.share(1, 2));
        assertEquals(0.0, CaregiverKey.share(1, 0));
        assertEquals(1.0, CaregiverKey.fullHours(1.0000000001));
        assertEquals(2.0, CaregiverKey.fullHours(1.2));
        assertEquals(0.0, CaregiverKey.fullHours(0));
        assertEquals("attendance-report-quarter.typ", AttendanceReportService.reportTemplate("quarter"));
        assertEquals("attendance-report-year.typ", AttendanceReportService.reportTemplate("year"));
        assertEquals("attendance-report-period.typ", AttendanceReportService.reportTemplate("month"));
        assertEquals("1,33", AttendanceReportService.exactHoursIn(4.0 / 3, "de"));
        assertEquals("0,66", AttendanceReportService.exactHoursIn(2.0 / 3, "de"));
        assertEquals("0.29", AttendanceReportService.exactHoursIn(0.29, "en"));
    }
}
