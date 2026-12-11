/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.checklist.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.BodyRefusal;
import dev.chojo.ember.api.refusal.ChecklistRefusal;
import dev.chojo.ember.feature.checklist.entity.Checklist;
import dev.chojo.ember.feature.checklist.entity.ChecklistColumn;
import dev.chojo.ember.feature.checklist.entity.ChecklistEntry;
import dev.chojo.ember.feature.checklist.service.ChecklistExportService;
import dev.chojo.ember.feature.checklist.service.ChecklistService;
import dev.chojo.ember.feature.checklist.service.ChecklistService.ManualAddResult;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.events.service.EventRestrictionService;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.service.FinanceDuesService;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.restriction.Restriction;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Placing members on a checklist and ticking a column for many rows, over HTTP: only members of the
 * station and rows of the checklist are acted on.
 */
class ChecklistRoutesTest {
    private final FinanceDuesService dues = mock(FinanceDuesService.class);
    private final ModuleAvailability modules = mock(ModuleAvailability.class);

    @Test
    void membersAndRowsAreNarrowedToTheStationAndTheChecklist() {
        var checklists = mock(ChecklistService.class);
        when(checklists.findById(5))
                .thenReturn(Optional.of(new Checklist(5, 3, "Kleidung", null, null, null, null, null, null, null)));
        when(checklists.findColumn(8)).thenReturn(Optional.of(new ChecklistColumn(8, 5, 0, "Hose", null, null, false)));
        when(checklists.membersOfStation(List.of(11, 12), 3)).thenReturn(List.of(11));
        when(checklists.addMembers(5, List.of(11))).thenReturn(new ManualAddResult(1, 0, 0));
        when(checklists.rowsOfChecklist(List.of(1, 2), 5)).thenReturn(List.of(1));
        when(checklists.bulkSetColumn(eq(8), anyList(), eq(true), anyInt())).thenReturn(1);
        var harness = RouteHarness.serving(new ChecklistRoutes(
                checklists,
                mock(ChecklistExportService.class),
                mock(MemberNameResolver.class),
                mock(EventCrudService.class),
                mock(EventRestrictionService.class),
                dues,
                modules));

        harness.run((server, client) -> {
            var manager = harness.as(TestSessions.member(3, StationPermission.CHECKLIST_MANAGE));
            assertEquals(
                    1,
                    json(client.post(PREFIX + "/checklist/5/entry", body("{\"memberIds\": [11, 12]}"), manager))
                            .path("added")
                            .asInt());
            assertEquals(
                    ChecklistRefusal.CHECKLIST_NAMES_NO_MEMBERS,
                    refusalOf(client.post(PREFIX + "/checklist/5/entry", body("{\"memberIds\": []}"), manager)));
            assertEquals(
                    1,
                    json(client.post(
                                    PREFIX + "/checklist/5/column/8/bulk",
                                    body("{\"entryIds\": [1, 2], \"checked\": true}"),
                                    manager))
                            .path("updated")
                            .asInt());
        });

        verify(checklists).bulkSetColumn(8, List.of(1), true, TestSessions.MEMBER_ID);
    }

    @Test
    void theFilterIsReadAndAnsweredByItsUserTypesAndItsMode() {
        var checklists = mock(ChecklistService.class);
        var before = new Checklist(5, 3, "Kleidung", "", RestrictionMode.AND, null, null, null, null, null);
        var after = new Checklist(5, 3, "Kleidung", "", RestrictionMode.OR, null, null, null, null, null);
        when(checklists.findById(5)).thenReturn(Optional.of(before));
        when(checklists.update(eq(5), eq("Kleidung"), eq(""), eq(RestrictionMode.OR), any()))
                .thenReturn(after);
        when(checklists.findFilterRows(5))
                .thenReturn(List.of(new Restriction(1, StationUserType.TEAM, null, null, null)));
        var harness = RouteHarness.serving(new ChecklistRoutes(
                checklists,
                mock(ChecklistExportService.class),
                mock(MemberNameResolver.class),
                mock(EventCrudService.class),
                mock(EventRestrictionService.class),
                dues,
                modules));

        harness.run((server, client) -> {
            var manager = harness.as(TestSessions.member(3, StationPermission.CHECKLIST_MANAGE));
            var detail = json(client.patch(
                    PREFIX + "/checklist/5",
                    body("{\"restriction\": {\"userTypes\": [\"TEAM\"], \"mode\": \"OR\"}}"),
                    manager));
            assertEquals("OR", detail.path("mode").asString());
            assertEquals("OR", detail.path("restriction").path("mode").asString());
            assertEquals(
                    "TEAM", detail.path("restriction").path("userTypes").get(0).asString());
            assertEquals(
                    BodyRefusal.BODY_DOES_NOT_MATCH,
                    refusalOf(client.patch(
                            PREFIX + "/checklist/5", body("{\"restriction\": {\"mode\": \"XOR\"}}"), manager)));
        });

        verify(checklists)
                .update(eq(5), eq("Kleidung"), eq(""), eq(RestrictionMode.OR), argThat(filter -> filter.userTypes()
                        .equals(List.of(StationUserType.TEAM))));
    }

    /**
     * A column tied to a payment request is never ticked by hand. It follows only a fee of the very date the list
     * follows that the caller reads, while finances run; anything else is refused as not here.
     */
    @Test
    void aTiedColumnFollowsOnlyAFeeOfItsDate() {
        var checklists = mock(ChecklistService.class);
        var date = LocalDate.of(2027, 7, 10);
        var list = new Checklist(5, 3, "Lager", null, null, null, null, null, 17, date);
        var tied = new ChecklistColumn(9, 5, 1, "Bezahlt", null, 40, false);
        when(checklists.findById(5)).thenReturn(Optional.of(list));
        when(checklists.findColumn(9)).thenReturn(Optional.of(tied));
        when(checklists.findEntry(1)).thenReturn(Optional.of(new ChecklistEntry(1, 5, 11, null, null)));
        when(checklists.tieColumn(tied, 41)).thenReturn(new ChecklistColumn(9, 5, 1, "Bezahlt", null, 41, false));
        when(dues.plansFollowingWithGroup(any(), eq(17), eq(date))).thenReturn(List.of(plan(41)));
        when(modules.isOn(3, StationModule.FINANCE)).thenReturn(true);
        var harness = RouteHarness.serving(new ChecklistRoutes(
                checklists,
                mock(ChecklistExportService.class),
                mock(MemberNameResolver.class),
                mock(EventCrudService.class),
                mock(EventRestrictionService.class),
                dues,
                modules));

        harness.run((server, client) -> {
            var manager = harness.as(TestSessions.member(3, StationPermission.CHECKLIST_MANAGE));
            var ticked = client.put(PREFIX + "/checklist/5/entry/1/column/9", body("{\"checked\": true}"), manager);
            var bulk = client.post(
                    PREFIX + "/checklist/5/column/9/bulk", body("{\"entryIds\": [1], \"checked\": true}"), manager);
            var unreadable =
                    client.put(PREFIX + "/checklist/5/column/9/dues-plan", body("{\"duesPlanId\": 42}"), manager);
            var retied =
                    json(client.put(PREFIX + "/checklist/5/column/9/dues-plan", body("{\"duesPlanId\": 41}"), manager));
            when(modules.isOn(3, StationModule.FINANCE)).thenReturn(false);
            var financesOff =
                    client.put(PREFIX + "/checklist/5/column/9/dues-plan", body("{\"duesPlanId\": 41}"), manager);

            assertEquals(ChecklistRefusal.CHECKLIST_COLUMN_TIED, RouteHarness.refusalOf(ticked));
            assertEquals(ChecklistRefusal.CHECKLIST_COLUMN_TIED, RouteHarness.refusalOf(bulk));
            assertEquals(ChecklistRefusal.CHECKLIST_DUES_PLAN_NOT_HERE, RouteHarness.refusalOf(unreadable));
            assertEquals(41, retied.path("duesPlanId").asInt());
            assertEquals(ChecklistRefusal.CHECKLIST_DUES_PLAN_NOT_HERE, RouteHarness.refusalOf(financesOff));
        });
    }

    private static FinanceDuesPlan plan(int id) {
        return new FinanceDuesPlan(
                id,
                3,
                2,
                null,
                5,
                "Zeltlager",
                2027,
                4000,
                LocalDate.of(2027, 6, 30),
                false,
                17,
                LocalDate.of(2027, 7, 10),
                List.of(),
                0,
                0,
                0,
                0,
                0,
                Instant.EPOCH,
                Instant.EPOCH,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }
}
