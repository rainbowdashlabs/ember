/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.AttendanceRefusal;
import dev.chojo.ember.conf.file.elements.Attendance;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.attendance.entity.CaregiverKey;
import dev.chojo.ember.feature.attendance.repository.AttendanceTimeRuleRepository;
import dev.chojo.ember.feature.attendance.service.AttendanceAudienceService;
import dev.chojo.ember.feature.attendance.service.AttendanceExportService;
import dev.chojo.ember.feature.attendance.service.AttendanceReportService;
import dev.chojo.ember.feature.attendance.service.AttendanceService;
import dev.chojo.ember.feature.attendance.service.AttendanceTemplateGuards;
import dev.chojo.ember.feature.attendance.service.MemberCheckNotesService;
import dev.chojo.ember.feature.events.repository.EventDetachedDateRepository;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Billing over HTTP: the caregiver key a preview is asked with, its defaults, and the switch on a sheet that bills
 * every caregiver present regardless of the children.
 */
class AttendanceBillingRouteTest extends RepositoryTestBase {
    private static final String FROM = "2026-01-01T00:00:00Z";
    private static final String TO = "2026-02-01T00:00:00Z";

    private static AttendanceService attendanceService;
    private static AttendanceReportService reportService;
    private static RouteHarness harness;
    private static Station station;
    private static Account account;
    private static StationMember member;

    @BeforeAll
    static void setupClass() {
        attendanceService = new AttendanceService(
                attendanceRepo,
                eventRepo,
                eventFieldRepo,
                eventFieldDefaultRepo,
                eventRegistrationRepo,
                stationMemberRepo,
                memberGroupRepo,
                new Attendance(),
                stationRepo,
                eventDateCancellationRepo,
                new AttendanceAudienceService(attendanceRepo),
                memberEligibility,
                new AttendanceTemplateGuards(attendanceRepo),
                new AttendanceTimeRuleRepository(),
                new EventDetachedDateRepository());
        reportService = mock(AttendanceReportService.class);
        harness = RouteHarness.serving(new AttendanceRoutes(
                        attendanceService,
                        mock(MemberCheckNotesService.class),
                        mock(AttendanceExportService.class),
                        reportService,
                        mock(StationMemberService.class),
                        memberNameResolver,
                        memberIdentityFactory,
                        EventAuthorityStub.none()))
                .withStations(stationRepo);
        station = stationRepo.create("BillingRouteStation");
        account = accountRepo.create("billing-route@test.com", "Bea", "Billing");
        member = stationMemberRepo.create(station.id(), account.id());
    }

    @AfterAll
    static void cleanupClass() {
        stationRepo.delete(station.id());
        accountRepo.delete(account.id());
    }

    @BeforeEach
    void answerPreviews() {
        reset(reportService);
        when(reportService.buildReport(anyInt(), anyList(), anyList(), any(), any(), anyString(), any()))
                .thenReturn(new AttendanceReportService.ReportData("", List.of(), List.of(), List.of(), 10, 2));
    }

    @Test
    void aPreviewWithoutNumbersBillsTenChildrenPerCaregiverAndTwoForTheFirstGroup() {
        var answer = harness.request(client -> client.get(
                preview("&childTypes=MEMBER"), harness.as(sessionWith(StationPermission.ATTENDANCE_EXPORT))));

        assertEquals(200, answer.code());
        var key = askedKey();
        assertEquals(CaregiverKey.DEFAULT_CHILDREN_PER_CAREGIVER, key.childrenPerCaregiver());
        assertEquals(CaregiverKey.DEFAULT_FIRST_GROUP_CAREGIVERS, key.firstGroupCaregivers());
    }

    @Test
    void aPreviewTakesTheFirstGroupItIsAskedWith() {
        var answer = harness.request(client -> client.get(
                preview("&childTypes=MEMBER&childrenPerCaregiver=8&firstGroupCaregivers=3"),
                harness.as(sessionWith(StationPermission.ATTENDANCE_EXPORT))));

        assertEquals(200, answer.code());
        var key = askedKey();
        assertEquals(8, key.childrenPerCaregiver());
        assertEquals(3, key.firstGroupCaregivers());
    }

    @Test
    void aFirstGroupWithoutCaregiversIsRefused() {
        var answer = harness.request(client -> client.get(
                preview("&childTypes=MEMBER&firstGroupCaregivers=0"),
                harness.as(sessionWith(StationPermission.ATTENDANCE_EXPORT))));

        assertEquals(AttendanceRefusal.ATTENDANCE_BILLING_KEY_INVALID, refusalOf(answer));
    }

    @Test
    void aSheetIsSwitchedToBillAllCaregiversAndKeepsItWhenTheSwitchIsLeftOut() {
        int templateId =
                attendanceService.createTemplate(station.id(), "Abrechnung").id();
        var start = Instant.parse("2026-01-10T16:00:00Z");
        var end = Instant.parse("2026-01-10T18:00:00Z");
        int sessionId = attendanceService
                .createSession(templateId, start, end, null, "Schulung", null)
                .id();

        harness.run((server, client) -> {
            var switched = client.put(
                    RouteHarness.PREFIX + "/attendance/sessions/" + sessionId,
                    body(sheet(start, end, ",\"billAllCaregivers\":true")),
                    harness.as(sessionWith(StationPermission.ATTENDANCE_EDIT)));
            assertEquals(200, switched.code());
            assertTrue(json(switched).get("billAllCaregivers").asBoolean());

            var kept = client.put(
                    RouteHarness.PREFIX + "/attendance/sessions/" + sessionId,
                    body(sheet(start, end, "")),
                    harness.as(sessionWith(StationPermission.ATTENDANCE_EDIT)));
            assertTrue(json(kept).get("billAllCaregivers").asBoolean());

            var off = client.put(
                    RouteHarness.PREFIX + "/attendance/sessions/" + sessionId,
                    body(sheet(start, end, ",\"billAllCaregivers\":false")),
                    harness.as(sessionWith(StationPermission.ATTENDANCE_EDIT)));
            assertFalse(json(off).get("billAllCaregivers").asBoolean());
        });
        attendanceService.deleteSession(sessionId);
    }

    private static String sheet(Instant start, Instant end, String extra) {
        return "{\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\",\"title\":\"Schulung\"" + extra + "}";
    }

    private static String preview(String billing) {
        return RouteHarness.PREFIX + "/attendance/report/preview?from=" + FROM + "&to=" + TO
                + "&userTypes=TEAM&billing=true" + billing;
    }

    private static CaregiverKey askedKey() {
        var captor = ArgumentCaptor.forClass(CaregiverKey.class);
        verify(reportService).buildReport(anyInt(), anyList(), anyList(), any(), any(), anyString(), captor.capture());
        return captor.getValue();
    }

    private static UserSession sessionWith(StationPermission held) {
        return new UserSession(
                new Account(1, null, "wer@test.com", null, "Wer", "Da", true, null, "Wer Da", null, null),
                1,
                station.id(),
                station.uid(),
                member,
                EnumSet.of(StationPermission.USER, held),
                Set.of(),
                null);
    }
}
