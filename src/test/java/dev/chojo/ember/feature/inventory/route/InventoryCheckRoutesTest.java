/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.inventory.route;

import dev.chojo.ember.api.MemberIdentity;
import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.InventoryRefusal;
import dev.chojo.ember.feature.inventory.service.InventoryCheckService;
import dev.chojo.ember.feature.inventory.service.InventoryContainerService;
import dev.chojo.ember.feature.inventory.service.InventoryService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.MemberIdentityFactory;
import dev.chojo.ember.feature.members.service.StationMemberService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static dev.chojo.ember.api.TestSessions.MEMBER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The member a check is about is looked up through the member service and has to be of the
 * checker's station.
 */
class InventoryCheckRoutesTest {
    private static final int STATION = 3;

    private static StationMember memberAt(int id, int stationId) {
        return new StationMember(
                id, stationId, UUID.randomUUID(), 1, false, null, "Mara", StationUserType.MEMBER, LocalDate.EPOCH);
    }

    @Test
    void onlyAMemberOfTheStationIsChecked() {
        var checks = mock(InventoryCheckService.class);
        var members = mock(StationMemberService.class);
        when(members.findById(MEMBER_ID)).thenReturn(Optional.of(memberAt(MEMBER_ID, STATION)));
        when(members.findById(14)).thenReturn(Optional.of(memberAt(14, 4)));
        var harness = RouteHarness.serving(new InventoryCheckRoutes(
                checks,
                mock(InventoryService.class),
                mock(InventoryContainerService.class),
                members,
                mock(MemberIdentityFactory.class)));
        var checker = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_CHECK));

        harness.run((server, client) -> {
            assertEquals(
                    204,
                    client.post(PREFIX + "/inventory-checks/" + MEMBER_ID + "/cancel", null, checker)
                            .code());
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.post(PREFIX + "/inventory-checks/14/cancel", null, checker)));
            assertEquals(
                    InventoryRefusal.MEMBER_NOT_HERE_ON_CHECK,
                    refusalOf(client.post(PREFIX + "/inventory-checks/15/cancel", null, checker)));
        });

        verify(checks).cancelCheck(MEMBER_ID, MEMBER_ID);
    }

    @Test
    void piecesAreHandedOutAndTakenBackOnlyForTheOwnStation() {
        var inventory = mock(InventoryService.class);
        var members = mock(StationMemberService.class);
        when(members.findById(MEMBER_ID)).thenReturn(Optional.of(memberAt(MEMBER_ID, STATION)));
        when(members.findById(14)).thenReturn(Optional.of(memberAt(14, 4)));
        doThrow(GeneralRefusal.NOT_YOURS_TO_OPEN.raise()).when(inventory).requireOnStation(99, STATION);
        var harness = RouteHarness.serving(new InventoryCheckRoutes(
                mock(InventoryCheckService.class),
                inventory,
                mock(InventoryContainerService.class),
                members,
                mock(MemberIdentityFactory.class)));
        var checker = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_CHECK));

        harness.run((server, client) -> {
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.put(PREFIX + "/inventory-checks/14/assign", body("{\"newItemId\": 5}"), checker)));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.put(
                            PREFIX + "/inventory-checks/" + MEMBER_ID + "/assign",
                            body("{\"newItemId\": 99}"),
                            checker)));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.put(
                            PREFIX + "/inventory-checks/" + MEMBER_ID + "/unassign",
                            body("{\"itemId\": 99}"),
                            checker)));
            assertEquals(
                    GeneralRefusal.NOT_YOURS_TO_OPEN,
                    refusalOf(client.post(PREFIX + "/inventory-checks/14/start", null, checker)));
        });

        verify(inventory, never()).assignItem(anyInt(), any(), any());
        verify(inventory, never()).assignItem(anyInt(), any(), any(), any());
    }

    @Test
    void takingBackDuringACheckPassesTheAnswerAboutTheLastBox() {
        var inventory = mock(InventoryService.class);
        var checks = mock(InventoryCheckService.class);
        var members = mock(StationMemberService.class);
        when(members.findById(MEMBER_ID)).thenReturn(Optional.of(memberAt(MEMBER_ID, STATION)));
        when(checks.startCheck(anyInt(), anyInt(), anyInt()))
                .thenReturn(new InventoryCheckService.MemberCheckState(
                        "Mara",
                        new MemberIdentity(UUID.randomUUID(), UUID.randomUUID()),
                        List.of(),
                        List.of(),
                        null,
                        Map.of(),
                        Map.of(),
                        List.of()));
        var harness = RouteHarness.serving(new InventoryCheckRoutes(
                checks, inventory, mock(InventoryContainerService.class), members, mock(MemberIdentityFactory.class)));
        var checker = harness.as(TestSessions.member(STATION, StationPermission.INVENTORY_CHECK));
        String path = PREFIX + "/inventory-checks/" + MEMBER_ID + "/unassign";

        harness.run((server, client) -> {
            assertEquals(
                    200,
                    client.put(path, body("{\"itemId\": 5, \"backToLastBox\": true}"), checker)
                            .code());
            assertEquals(
                    200,
                    client.put(path, body("{\"itemId\": 6, \"backToLastBox\": false}"), checker)
                            .code());
            assertEquals(200, client.put(path, body("{\"itemId\": 7}"), checker).code());
        });

        verify(inventory).assignItem(5, null, null, true);
        verify(inventory).assignItem(6, null, null, false);
        verify(inventory).assignItem(7, null, null, (Boolean) null);
    }
}
