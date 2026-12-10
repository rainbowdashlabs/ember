/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.repository;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.attendance.entity.AttendanceFieldConfig;
import dev.chojo.ember.feature.attendance.entity.AttendanceSession;
import dev.chojo.ember.feature.attendance.entity.AttendanceTemplate;
import dev.chojo.ember.feature.attendance.entity.SessionAudience;
import dev.chojo.ember.feature.attendance.entity.SessionSummary;
import dev.chojo.ember.feature.attendance.entity.TemplateGroup;
import dev.chojo.ember.feature.members.entity.MemberAbsence;
import dev.chojo.ember.feature.members.entity.MemberGroup;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AttendanceRepositoryTest extends RepositoryTestBase {
    private static Station station;
    private static Account account;
    private static StationMember member;
    private static int templateId;
    private static int fieldId;
    private static int sessionId;
    private static int entryId;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Attendance Station");
        account = accountRepo.create("attend@test.com", "Att", "Endee");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @Test
    @Order(1)
    void createTemplate() {
        AttendanceTemplate t = attendanceRepo.createTemplate(station.id(), "Weekly");
        assertNotNull(t);
        assertEquals("Weekly", t.name());
        templateId = t.id();
    }

    @Test
    @Order(2)
    void findTemplateById() {
        assertTrue(attendanceRepo.findTemplateById(templateId).isPresent());
    }

    @Test
    @Order(3)
    void findTemplatesByStation() {
        assertEquals(1, attendanceRepo.findTemplatesByStation(station.id()).size());
    }

    @Test
    @Order(4)
    void updateTemplate() {
        assertTrue(attendanceRepo.updateTemplate(templateId, "Daily"));
        assertEquals(
                "Daily",
                attendanceRepo.findTemplateById(templateId).orElseThrow().name());
    }

    @Test
    @Order(10)
    void createTemplateField() {
        attendanceRepo.createTemplateField(templateId, "Notes", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 1);
        var fields = attendanceRepo.findTemplateFields(templateId);
        assertEquals(1, fields.size());
        assertEquals("Notes", fields.getFirst().name());
        fieldId = fields.getFirst().id();
    }

    @Test
    @Order(11)
    void updateTemplateField() {
        assertTrue(attendanceRepo.updateTemplateField(
                templateId, fieldId, "Comment", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 2));
        var fields = attendanceRepo.findTemplateFields(templateId);
        assertEquals("Comment", fields.getFirst().name());
        assertEquals(2, fields.getFirst().position());
    }

    @Test
    @Order(12)
    void archiveTemplateField() {
        assertFalse(attendanceRepo.isFieldArchived(templateId, fieldId));

        assertTrue(attendanceRepo.archiveTemplateField(templateId, fieldId));

        assertTrue(attendanceRepo.findTemplateFields(templateId).isEmpty());
        assertTrue(attendanceRepo.isFieldArchived(templateId, fieldId));
        assertFalse(attendanceRepo.archiveTemplateField(templateId, fieldId));
        assertFalse(attendanceRepo.updateTemplateField(
                templateId, fieldId, "Again", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 2));
    }

    @Test
    @Order(20)
    void createSession() {
        Instant start = Instant.now();
        Instant end = start.plus(2, ChronoUnit.HOURS);
        AttendanceSession s = attendanceRepo.createSession(templateId, start, end, null, "Test Session", null);
        assertNotNull(s);
        assertEquals(templateId, s.templateId());
        sessionId = s.id();
    }

    @Test
    @Order(21)
    void findSessionById() {
        assertTrue(attendanceRepo.findSessionById(sessionId).isPresent());
    }

    @Test
    @Order(22)
    void findSessionsByTemplate() {
        assertEquals(1, attendanceRepo.findSessionsByTemplate(templateId).size());
    }

    @Test
    @Order(23)
    void updateSession() {
        Instant newStart = Instant.now().plus(1, ChronoUnit.DAYS);
        Instant newEnd = newStart.plus(3, ChronoUnit.HOURS);
        assertTrue(attendanceRepo.updateSession(sessionId, newStart, newEnd, "Updated", 90, null));
        assertEquals(90, attendanceRepo.findSessionById(sessionId).orElseThrow().countedMinutes());
        assertTrue(attendanceRepo.updateSession(sessionId, newStart, newEnd, "Updated", null, null));
        assertNull(attendanceRepo.findSessionById(sessionId).orElseThrow().countedMinutes());
    }

    @Test
    @Order(24)
    void findSessionSummariesByStation() {
        var summaries = attendanceRepo.findSessionSummariesByStation(station.id(), null, 100, 0);
        assertNotNull(summaries);
        assertTrue(summaries.stream().anyMatch(s -> s.id() == sessionId));
    }

    /**
     * The past sheets are found by their own title or by their template's name, in any case, and a
     * page at a time without a sheet falling between two pages or standing on both.
     */
    @Test
    @Order(24)
    void theSummariesAreSearchedByTitleOrTemplateAndPaged() {
        var own = stationRepo.create("Search Station");
        try {
            int breathing =
                    attendanceRepo.createTemplate(own.id(), "Atemschutz").id();
            int youth = attendanceRepo.createTemplate(own.id(), "Jugend").id();
            Instant start = Instant.parse("2026-02-02T17:00:00Z");
            var ids = new ArrayList<Integer>();
            for (int day = 0; day < 5; day++) {
                Instant at = start.plus(day, ChronoUnit.DAYS);
                int template = day < 3 ? breathing : youth;
                String title = day == 1 ? "Übung am Wasser" : day == 4 ? null : "Dienstabend";
                ids.add(attendanceRepo
                        .createSession(template, at, at.plus(2, ChronoUnit.HOURS), null, title, null)
                        .id());
            }

            assertEquals(
                    List.of(ids.get(1)),
                    idsOf(attendanceRepo.findSessionSummariesByStation(own.id(), "WASSER", 25, 0)),
                    "by its own title, in any case");
            assertEquals(
                    List.of(ids.get(4), ids.get(3)),
                    idsOf(attendanceRepo.findSessionSummariesByStation(own.id(), "jugend", 25, 0)),
                    "by its template's name, an untitled sheet included, newest first");

            var first = idsOf(attendanceRepo.findSessionSummariesByStation(own.id(), null, 2, 0));
            var second = idsOf(attendanceRepo.findSessionSummariesByStation(own.id(), null, 2, 2));
            var third = idsOf(attendanceRepo.findSessionSummariesByStation(own.id(), null, 2, 4));
            assertEquals(List.of(ids.get(4), ids.get(3)), first);
            assertEquals(List.of(ids.get(2), ids.get(1)), second);
            assertEquals(List.of(ids.get(0)), third);
        } finally {
            stationRepo.delete(own.id());
        }
    }

    private static List<Integer> idsOf(List<SessionSummary> summaries) {
        return summaries.stream().map(SessionSummary::id).toList();
    }

    /**
     * A sheet filled in weeks after the appointment it records is an ordinary thing, and it is the
     * only case where when the appointment was and when somebody wrote it down disagree. Ordering by
     * the writing put such a sheet among this week's while it showed a date from July.
     *
     * <p>The old appointment is written down last here, and that order is the whole test: created the
     * other way round the two orderings agree and this would pass against the very bug it is for.
     */
    @Test
    @Order(24)
    void theSummariesReadNewestAppointmentFirstEvenWhenOneWasWrittenDownLate() {
        Instant recent = Instant.now().minus(1, ChronoUnit.DAYS);
        int yesterday = attendanceRepo
                .createSession(templateId, recent, recent.plus(2, ChronoUnit.HOURS), null, "Yesterday", null)
                .id();
        Instant longAgo = Instant.now().minus(60, ChronoUnit.DAYS);
        int backDated = attendanceRepo
                .createSession(templateId, longAgo, longAgo.plus(2, ChronoUnit.HOURS), null, "Back-dated", null)
                .id();

        var summaries = attendanceRepo.findSessionSummariesByStation(station.id(), null, 100, 0);
        var ids = summaries.stream().map(SessionSummary::id).toList();

        assertTrue(
                ids.indexOf(yesterday) < ids.indexOf(backDated),
                "the appointment from yesterday comes before the one from two months ago, "
                        + "however recently either was written down");

        var stored =
                summaries.stream().filter(s -> s.id() == backDated).findFirst().orElseThrow();
        assertEquals(
                longAgo.truncatedTo(ChronoUnit.SECONDS),
                stored.startTime().truncatedTo(ChronoUnit.SECONDS),
                "and it carries the appointment's own date, which is what the list shows");
        assertTrue(
                stored.createdAt().isAfter(stored.startTime()),
                "the two really do disagree here, or this test would prove nothing");
    }

    @Test
    @Order(24)
    void findSessionsByStationInRange() {
        Instant from = Instant.now().minus(1, ChronoUnit.DAYS);
        Instant to = Instant.now().plus(3, ChronoUnit.DAYS);
        var sessions = attendanceRepo.findSessionsByStationInRange(station.id(), from, to);
        assertNotNull(sessions);
    }

    @Test
    @Order(24)
    void findRecentSessions() {
        var recent = attendanceRepo.findRecentSessions(station.id(), 5);
        assertNotNull(recent);
    }

    @Test
    @Order(25)
    void setAndFindSessionField() {
        attendanceRepo.createTemplateField(
                templateId, "Location", FieldType.TEXT, AttendanceFieldConfig.parse("{}"), 1);
        int fId = attendanceRepo.findTemplateFields(templateId).getFirst().id();

        attendanceRepo.setSessionField(sessionId, fId, "\"Room A\"");
        var fields = attendanceRepo.findSessionFields(sessionId);
        assertEquals(1, fields.size());
        assertEquals("\"Room A\"", fields.getFirst().value());

        attendanceRepo.setSessionField(sessionId, fId, "\"Room B\"");
        assertEquals(
                "\"Room B\"",
                attendanceRepo.findSessionFields(sessionId).getFirst().value());

        attendanceRepo.deleteSessionField(sessionId, fId);
        assertTrue(attendanceRepo.findSessionFields(sessionId).isEmpty());
    }

    @Test
    @Order(30)
    void createEntry() {
        attendanceRepo.createEntry(
                sessionId, member.id(), AttendanceEntry.AttendanceStatus.PRESENT, AttendanceEntry.EntrySource.EXPECTED);
        var entries = attendanceRepo.findEntries(sessionId);
        assertEquals(1, entries.size());
        assertEquals(
                AttendanceEntry.AttendanceStatus.PRESENT, entries.getFirst().status());
        entryId = entries.getFirst().id();
    }

    @Test
    @Order(31)
    void findEntry() {
        var entry = attendanceRepo.findEntry(sessionId, member.id()).orElseThrow();
        assertTrue(attendanceRepo.findEntryById(entry.id()).isPresent());
        assertEquals(
                sessionId,
                attendanceRepo.findEntryById(entry.id()).orElseThrow().sessionId());
        assertTrue(attendanceRepo.findEntryById(-1).isEmpty());
    }

    @Test
    @Order(32)
    void findEntriesByMember() {
        assertFalse(attendanceRepo.findEntriesByMember(member.id()).isEmpty());
    }

    @Test
    @Order(33)
    void checkInAndOut() {
        Instant now = Instant.now();
        assertTrue(attendanceRepo.checkIn(entryId, now));
        assertTrue(attendanceRepo.checkOut(entryId, now.plus(1, ChronoUnit.HOURS)));
        AttendanceEntry entry = attendanceRepo.findEntry(sessionId, member.id()).orElseThrow();
        assertNotNull(entry.checkIn());
        assertNotNull(entry.checkOut());
    }

    @Test
    @Order(33)
    void resetTimes() {
        assertTrue(attendanceRepo.resetTimes(entryId));
        AttendanceEntry entry = attendanceRepo.findEntry(sessionId, member.id()).orElseThrow();
        assertNull(entry.checkIn());
        assertNull(entry.checkOut());
    }

    @Test
    @Order(34)
    void deleteEntry() {
        assertTrue(attendanceRepo.deleteEntry(entryId));
        assertTrue(attendanceRepo.findEntries(sessionId).isEmpty());
    }

    @Test
    @Order(35)
    void updateEntryStatus() {
        attendanceRepo.createEntry(
                sessionId, member.id(), AttendanceEntry.AttendanceStatus.PRESENT, AttendanceEntry.EntrySource.EXPECTED);
        var entry = attendanceRepo.findEntry(sessionId, member.id()).orElseThrow();
        assertTrue(attendanceRepo.updateEntryStatus(entry.id(), AttendanceEntry.AttendanceStatus.ABSENT));
        assertEquals(
                AttendanceEntry.AttendanceStatus.ABSENT,
                attendanceRepo.findEntry(sessionId, member.id()).orElseThrow().status());
        attendanceRepo.deleteEntry(entry.id());
    }

    @Test
    @Order(40)
    void setAndFindTemplateGroups() {
        MemberGroup group1 = memberGroupRepo.create(station.id(), "Group A");
        MemberGroup group2 = memberGroupRepo.create(station.id(), "Group B");

        attendanceRepo.setTemplateGroups(
                templateId, List.of(new TemplateGroup(group1.id(), 1), new TemplateGroup(group2.id(), 2)));

        var groups = attendanceRepo.findTemplateGroups(templateId);
        assertEquals(2, groups.size());
        assertEquals(group1.id(), groups.get(0).groupId());
        assertEquals(1, groups.get(0).position());
        assertEquals(group2.id(), groups.get(1).groupId());
        assertEquals(2, groups.get(1).position());

        attendanceRepo.setTemplateGroups(templateId, List.of(new TemplateGroup(group2.id(), 1)));
        assertEquals(1, attendanceRepo.findTemplateGroups(templateId).size());

        attendanceRepo.setTemplateGroups(templateId, List.of());
        assertTrue(attendanceRepo.findTemplateGroups(templateId).isEmpty());

        memberGroupRepo.delete(group1.id());
        memberGroupRepo.delete(group2.id());
    }

    /** A template's user types are replaced as a whole, like its groups, and come back as a set. */
    @Test
    @Order(43)
    void setAndFindTemplateUserTypes() {
        assertTrue(attendanceRepo.findTemplateUserTypes(templateId).isEmpty());

        attendanceRepo.setTemplateUserTypes(templateId, Set.of(StationUserType.TEAM, StationUserType.TRIAL));
        assertEquals(
                Set.of(StationUserType.TEAM, StationUserType.TRIAL), attendanceRepo.findTemplateUserTypes(templateId));

        attendanceRepo.setTemplateUserTypes(templateId, Set.of(StationUserType.MEMBER));
        assertEquals(Set.of(StationUserType.MEMBER), attendanceRepo.findTemplateUserTypes(templateId));

        attendanceRepo.setTemplateUserTypes(templateId, Set.of());
        assertTrue(attendanceRepo.findTemplateUserTypes(templateId).isEmpty());
    }

    /** Archiving a template keeps its user types, because its sheets still read them. */
    @Test
    @Order(44)
    void templateUserTypesStayWithAnArchivedTemplate() {
        int archived = attendanceRepo.createTemplate(station.id(), "Archived").id();
        attendanceRepo.setTemplateUserTypes(archived, Set.of(StationUserType.TEAM));

        assertTrue(attendanceRepo.archiveTemplate(archived));

        assertEquals(Set.of(StationUserType.TEAM), attendanceRepo.findTemplateUserTypes(archived));
        assertTrue(attendanceRepo.isArchived(archived));
        assertTrue(attendanceRepo.findActiveTemplateById(archived).isEmpty());
    }

    /**
     * A sheet keeps whom it was started with: its user types and its groups, the groups in the order
     * they were chosen, and a group named twice only once.
     */
    @Test
    @Order(45)
    void aSheetKeepsItsAudience() {
        MemberGroup first = memberGroupRepo.create(station.id(), "Audience First");
        MemberGroup second = memberGroupRepo.create(station.id(), "Audience Second");
        int sheet = attendanceRepo
                .createSession(templateId, Instant.now(), Instant.now().plusSeconds(3600), null, "Audience", null)
                .id();

        assertTrue(attendanceRepo.findSessionAudience(sheet).namesNobody());

        attendanceRepo.setSessionAudience(
                sheet,
                new SessionAudience(Set.of(StationUserType.TEAM), List.of(second.id(), first.id(), second.id())));
        var kept = attendanceRepo.findSessionAudience(sheet);
        assertEquals(Set.of(StationUserType.TEAM), kept.userTypes());
        assertEquals(List.of(second.id(), first.id()), kept.groupIds());

        attendanceRepo.setSessionAudience(sheet, new SessionAudience(Set.of(StationUserType.GUARDIAN), List.of()));
        kept = attendanceRepo.findSessionAudience(sheet);
        assertEquals(Set.of(StationUserType.GUARDIAN), kept.userTypes());
        assertTrue(kept.groupIds().isEmpty());

        attendanceRepo.deleteSession(sheet);
        assertTrue(attendanceRepo.findSessionAudience(sheet).namesNobody());
        memberGroupRepo.delete(first.id());
        memberGroupRepo.delete(second.id());
    }

    @Test
    @Order(41)
    void findMemberIdsByUserType() {
        var ids = attendanceRepo.findMemberIdsByUserType(station.id(), StationUserType.MEMBER);
        assertNotNull(ids);
    }

    @Test
    @Order(42)
    void findMemberIdsByGroup() {
        MemberGroup group = memberGroupRepo.create(station.id(), "QueryGroup");
        var ids = attendanceRepo.findMemberIdsByGroup(group.id());
        assertNotNull(ids);
        memberGroupRepo.delete(group.id());
    }

    private static int presetId;
    private static MemberGroup presetGroupA;
    private static MemberGroup presetGroupB;

    @Test
    @Order(43)
    void createPreset() {
        presetGroupA = memberGroupRepo.create(station.id(), "PresetGroupA");
        presetGroupB = memberGroupRepo.create(station.id(), "PresetGroupB");
        var preset = attendanceRepo.createPreset(
                station.id(),
                "Weekly Report",
                List.of(StationUserType.MEMBER, StationUserType.TEAM),
                List.of(presetGroupA.id(), presetGroupB.id()),
                "week",
                "exact",
                null);
        assertNotNull(preset);
        assertEquals("Weekly Report", preset.name());
        assertEquals(List.of(StationUserType.MEMBER, StationUserType.TEAM), preset.userTypes());
        assertEquals(List.of(presetGroupA.id(), presetGroupB.id()), preset.groupIds());
        presetId = preset.id();
    }

    @Test
    @Order(44)
    void findPresetsReadsEveryUserTypeAndGroupBack() {
        var preset = attendanceRepo.findPresets(station.id()).stream()
                .filter(p -> p.id() == presetId)
                .findFirst()
                .orElseThrow();
        assertEquals(List.of(StationUserType.MEMBER, StationUserType.TEAM), preset.userTypes());
        assertEquals(List.of(presetGroupA.id(), presetGroupB.id()), preset.groupIds());
        assertEquals("week", preset.period());
        assertEquals("exact", preset.rounding());
    }

    @Test
    @Order(45)
    void deletingAGroupKeepsThePresetThatNamesIt() {
        memberGroupRepo.delete(presetGroupA.id());
        memberGroupRepo.delete(presetGroupB.id());
        var preset = attendanceRepo.findPresets(station.id()).stream()
                .filter(p -> p.id() == presetId)
                .findFirst()
                .orElseThrow();
        assertEquals(List.of(StationUserType.MEMBER, StationUserType.TEAM), preset.userTypes());
    }

    @Test
    @Order(46)
    void createPresetWithoutSelectionStoresEmptyLists() {
        var preset = attendanceRepo.createPreset(station.id(), "Empty", List.of(), List.of(), "month", "exact", null);
        assertTrue(preset.userTypes().isEmpty());
        assertTrue(preset.groupIds().isEmpty());
        assertTrue(attendanceRepo.deletePreset(preset.id()));
    }

    @Test
    @Order(47)
    void deletePreset() {
        assertTrue(attendanceRepo.deletePreset(presetId));
        assertTrue(attendanceRepo.findPresets(station.id()).stream().noneMatch(p -> p.id() == presetId));
    }

    private static int absenceId;

    @Test
    @Order(50)
    void createAbsence() {
        MemberAbsence absence = attendanceRepo.createAbsence(
                member.id(), LocalDate.now(), LocalDate.now().plusDays(7), "Vacation", null);
        assertNotNull(absence);
        assertEquals(member.id(), absence.memberId());
        assertEquals("Vacation", absence.reason());
        absenceId = absence.id();
    }

    @Test
    @Order(51)
    void findAbsenceById() {
        assertTrue(attendanceRepo.findAbsenceById(absenceId).isPresent());
    }

    @Test
    @Order(52)
    void findAbsencesByMember() {
        var absences = attendanceRepo.findAbsencesByMember(member.id());
        assertEquals(1, absences.size());
    }

    @Test
    @Order(53)
    void findActiveAbsencesByStation() {
        var active = attendanceRepo.findActiveAbsencesByStation(station.id());
        assertEquals(1, active.size());
    }

    @Test
    @Order(53)
    void findAbsencesByStationOnDate() {
        var absences = attendanceRepo.findAbsencesByStationOnDate(station.id(), LocalDate.now());
        assertTrue(absences.stream().anyMatch(a -> a.id() == absenceId));
    }

    @Test
    @Order(54)
    void isAbsent() {
        assertTrue(attendanceRepo.isAbsent(member.id()));
    }

    @Test
    @Order(55)
    void deleteAbsence() {
        assertTrue(attendanceRepo.deleteAbsence(absenceId));
        assertFalse(attendanceRepo.isAbsent(member.id()));
    }

    @Test
    @Order(56)
    void deleteExpiredAbsences() {
        attendanceRepo.createAbsence(
                member.id(), LocalDate.now().minusDays(2), LocalDate.now().minusDays(1), "Past", null);
        assertTrue(attendanceRepo.deleteExpiredAbsences());
        assertFalse(attendanceRepo.isAbsent(member.id()));
    }

    @Test
    @Order(57)
    void deleteAbsencesByMember() {
        attendanceRepo.createAbsence(
                member.id(), LocalDate.now(), LocalDate.now().plusDays(1), "Short leave", null);
        assertTrue(attendanceRepo.isAbsent(member.id()));
        attendanceRepo.deleteAbsencesByMember(member.id());
        assertFalse(attendanceRepo.isAbsent(member.id()));
    }

    @Test
    @Order(90)
    void deleteSession() {
        assertTrue(attendanceRepo.deleteSession(sessionId));
    }

    @Test
    @Order(99)
    void archiveTemplate() {
        assertFalse(attendanceRepo.isArchived(templateId));
        assertTrue(attendanceRepo.findActiveTemplateById(templateId).isPresent());

        assertTrue(attendanceRepo.archiveTemplate(templateId));

        assertTrue(attendanceRepo.findTemplatesByStation(station.id()).isEmpty());
        assertTrue(attendanceRepo.findTemplateById(templateId).isPresent());
        assertFalse(attendanceRepo.archiveTemplate(templateId));
    }
}
