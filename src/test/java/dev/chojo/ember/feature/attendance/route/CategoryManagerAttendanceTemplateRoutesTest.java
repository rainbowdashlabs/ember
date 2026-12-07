/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.attendance.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.EventRefusal;
import dev.chojo.ember.feature.attendance.entity.AttendanceTemplate;
import dev.chojo.ember.feature.attendance.service.AttendanceExportService;
import dev.chojo.ember.feature.attendance.service.AttendanceReportService;
import dev.chojo.ember.feature.attendance.service.AttendanceService;
import dev.chojo.ember.feature.attendance.service.MemberCheckNotesService;
import dev.chojo.ember.feature.events.route.EventAuthorityStub;
import dev.chojo.ember.feature.events.service.EventAuthority;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.members.service.StationMemberService;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The attendance templates as the event editor reads them: a member who manages an event category reads
 * them without any attendance right, a member without a category and without that right does not, and
 * whoever reads attendance still does.
 */
class CategoryManagerAttendanceTemplateRoutesTest {
    private static final int STATION_ID = 3;
    private static final int TEMPLATE_ID = 5;
    private static final List<String> PATHS = List.of(
            PREFIX + "/attendance/templates",
            PREFIX + "/attendance/templates/detail",
            PREFIX + "/attendance/templates/" + TEMPLATE_ID + "/fields");

    private AttendanceService attendance;

    @BeforeEach
    void mockAttendance() {
        attendance = mock(AttendanceService.class);
        when(attendance.findTemplatesByStation(STATION_ID)).thenReturn(List.of());
        when(attendance.findTemplateById(TEMPLATE_ID))
                .thenReturn(Optional.of(new AttendanceTemplate(TEMPLATE_ID, STATION_ID, "Übungsbogen")));
        when(attendance.findTemplateFields(TEMPLATE_ID)).thenReturn(List.of());
    }

    private Response read(EventAuthority authority, String path, StationPermission... permissions) {
        var harness = RouteHarness.serving(new AttendanceRoutes(
                attendance,
                mock(MemberCheckNotesService.class),
                mock(AttendanceExportService.class),
                mock(AttendanceReportService.class),
                mock(StationMemberService.class),
                mock(MemberNameResolver.class),
                mock(MemberIdentityFactory.class),
                authority));
        return harness.call(STATION_ID, "GET", path, null, permissions);
    }

    @Test
    void aCategoryManagerReadsTheTemplatesWithoutAnAttendanceRight() {
        for (String path : PATHS) {
            assertEquals(
                    200,
                    read(EventAuthorityStub.managing(1), path, StationPermission.USER)
                            .code(),
                    path);
        }
        verify(attendance).findTemplateFields(TEMPLATE_ID);
    }

    @Test
    void aMemberWithoutACategoryOrAnAttendanceRightReadsNoTemplates() {
        for (String path : PATHS) {
            assertEquals(
                    EventRefusal.EVENTS_NOT_YOURS_TO_RUN,
                    refusalOf(read(EventAuthorityStub.none(), path, StationPermission.USER)),
                    path);
        }
        verify(attendance, never()).findTemplateFields(TEMPLATE_ID);
    }

    @Test
    void whoeverReadsAttendanceStillReadsTheTemplates() {
        for (String path : PATHS) {
            assertEquals(
                    200,
                    read(EventAuthorityStub.none(), path, StationPermission.USER, StationPermission.ATTENDANCE_READ)
                            .code(),
                    path);
        }
    }
}
