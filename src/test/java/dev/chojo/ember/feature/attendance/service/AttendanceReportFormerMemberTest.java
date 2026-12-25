/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.service;

import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.attendance.repository.AttendanceTimeRuleRepository;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A member who left the station stays in the attendance report under the name they were known by when they
 * left, rather than as a bare number.
 */
class AttendanceReportFormerMemberTest extends RepositoryTestBase {
    private static final Instant EVENING = Instant.parse("2026-05-05T17:00:00Z");

    private static AttendanceReportService service;
    private static Station station;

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
        station = stationRepo.create("Former Report Station");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    @Test
    void whoLeftIsNamedAsTheyWereKnown() {
        var account = accountRepo.create("former-report@test.com", "Lars", "Weg");
        var left = stationMemberRepo.create(station.id(), account.id());
        int templateId =
                attendanceRepo.createTemplate(station.id(), "Übungsabend").id();
        var session = attendanceRepo.createSession(
                templateId, EVENING, EVENING.plus(2, ChronoUnit.HOURS), null, "Übungsabend", null);
        attendanceRepo.createEntry(
                session.id(),
                left.id(),
                AttendanceEntry.AttendanceStatus.PRESENT,
                AttendanceEntry.EntrySource.EXPECTED);
        stationMemberRepo.setDisplayNameAndClearAccount(left.id(), "Lars Weg");
        stationMemberRepo.setFormer(left.id(), true);
        accountRepo.delete(account.id());

        var report = service.buildReport(
                station.id(),
                List.of(StationUserType.MEMBER),
                List.of(),
                EVENING.minus(1, ChronoUnit.HOURS),
                EVENING.plus(1, ChronoUnit.DAYS),
                "exact");

        var summary = report.members().stream()
                .filter(member -> member.memberId() == left.id())
                .findFirst()
                .orElseThrow();
        assertEquals("Lars Weg", summary.name());
    }
}
