/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federationgroup.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.StationRefusal;
import dev.chojo.ember.feature.federation.entity.CapabilityType;
import dev.chojo.ember.feature.federationgroup.entity.GroupJoinPolicy;
import dev.chojo.ember.feature.federationgroup.entity.GroupRole;
import dev.chojo.ember.feature.federationgroup.service.StationGroupService;
import dev.chojo.ember.feature.federationgroup.transport.GroupHandovers;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.station.entity.DiscoveryVisibility;
import io.javalin.testtools.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.json;
import static dev.chojo.ember.api.RouteHarness.refusalOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * The station's federation group screens: every member reads its groups, every change and every managers' screen
 * needs the federation permission, the request is handed to the service as the signed-in station, and what the
 * host refuses reaches the station with its code.
 */
class FederationGroupRoutesTest {
    private static final int STATION = 4;
    private static final UUID GROUP = UUID.fromString("7a0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c");
    private static final UUID OTHER = UUID.fromString("7b0c1f5e-3f4c-4b6f-9a51-0d1e2f3a4b5c");
    private static final String GROUPS = PREFIX + "/federation/groups";
    private static final String AT = GROUPS + "/" + GROUP;
    private static final StationPermission FEDERATION = StationPermission.STATION_FEDERATION;
    private static final String SETTINGS = """
            {"name": "Kreisverbund", "description": "Alle", "joinPolicy": "REQUEST",
             "discoveryVisibility": "PUBLIC", "intendedCapabilities": ["EVENT_SHARE"]}""";

    private StationGroupService groups;
    private RouteHarness harness;

    @BeforeEach
    void setup() {
        groups = mock(StationGroupService.class);
        harness = RouteHarness.serving(new FederationGroupRoutes(groups));
    }

    private static StationGroupService.FederationGroupSummary summary() {
        return new StationGroupService.FederationGroupSummary(
                GROUP,
                "Kreisverbund",
                "Alle",
                null,
                GroupRole.MANAGER,
                "Wache Nord",
                null,
                2,
                GroupJoinPolicy.REQUEST,
                DiscoveryVisibility.PUBLIC,
                Set.of(CapabilityType.EVENT_SHARE),
                "ember-group-a-b",
                true,
                null);
    }

    private static StationGroupService.FederationGroupDetail detail() {
        return new StationGroupService.FederationGroupDetail(
                summary(),
                List.of(new StationGroupService.FederationGroupMember(
                        OTHER,
                        "Wache Fern",
                        "far.example",
                        GroupRole.MEMBER,
                        Instant.EPOCH,
                        false,
                        StationGroupService.FederationGroupPairState.NOT_PAIRED,
                        StationGroupService.FederationGroupNotPairedReason.EXCLUDED,
                        true,
                        false)),
                true);
    }

    @Test
    void everyMemberReadsTheStationsGroupsAndAGroupPage() {
        when(groups.overview(STATION))
                .thenReturn(new StationGroupService.StationFederationGroups(
                        List.of(summary()),
                        List.of(new StationGroupService.FederationGroupWaiting(
                                OTHER, null, "far.example", Instant.EPOCH))));
        when(groups.detail(STATION, GROUP)).thenReturn(detail());
        when(groups.refs(STATION))
                .thenReturn(List.of(new StationGroupService.FederationGroupRef(GROUP, "Kreisverbund")));

        var overview = json(harness.call(STATION, "GET", GROUPS, null, StationPermission.LOGIN));
        var page = json(harness.call(STATION, "GET", AT, null, StationPermission.LOGIN));
        var refs = json(harness.call(STATION, "GET", PREFIX + "/federation/group-refs", null, StationPermission.LOGIN));

        assertEquals("MANAGER", overview.path("groups").path(0).path("role").asString());
        assertEquals(
                "far.example",
                overview.path("waiting").path(0).path("hostInstance").asString());
        assertEquals("EXCLUDED", page.path("members").path(0).path("reason").asString());
        assertEquals("NOT_PAIRED", page.path("members").path(0).path("pair").asString());
        assertEquals("Kreisverbund", refs.path(0).path("name").asString());
    }

    @Test
    void aStationThatIsNoMemberIsRefusedTheGroupPage() {
        when(groups.detail(STATION, GROUP)).thenThrow(FederationRefusal.GROUP_NOT_HERE.raise());

        var answer = harness.call(STATION, "GET", AT, null, StationPermission.LOGIN);

        assertEquals(FederationRefusal.GROUP_NOT_HERE, refusalOf(answer));
    }

    /** Every write and every managers' screen, as method, address and body. */
    static Stream<Arguments> federationRoutes() {
        String member = AT + "/members/" + OTHER;
        return Stream.of(
                Arguments.of("POST", GROUPS, SETTINGS),
                Arguments.of("POST", PREFIX + "/federation/group-codes", "{\"code\": \"x\"}"),
                Arguments.of("GET", PREFIX + "/federation/group-discovery", null),
                Arguments.of("POST", PREFIX + "/federation/group-discovery", "{\"groupUid\": \"" + GROUP + "\"}"),
                Arguments.of("DELETE", AT, null),
                Arguments.of("POST", AT + "/leave", null),
                Arguments.of("PUT", AT + "/settings", SETTINGS),
                Arguments.of("POST", AT + "/handover", "{\"stationUid\": \"" + OTHER + "\"}"),
                Arguments.of("PUT", member + "/not-paired", "{\"notPaired\": true}"),
                Arguments.of("PUT", member + "/role", "{\"role\": \"MANAGER\"}"),
                Arguments.of("DELETE", member, null),
                Arguments.of("GET", AT + "/requests", null),
                Arguments.of("POST", AT + "/requests/5/accept", null),
                Arguments.of("POST", AT + "/requests/5/decline", null),
                Arguments.of("GET", AT + "/invites", null),
                Arguments.of("POST", AT + "/invites", null),
                Arguments.of("DELETE", AT + "/invites/8", null),
                Arguments.of("GET", AT + "/bans", null),
                Arguments.of("DELETE", AT + "/bans/" + OTHER, null),
                Arguments.of("PUT", AT + "/logo", null),
                Arguments.of("DELETE", AT + "/logo", null));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("federationRoutes")
    void changesAndManagersScreensNeedTheFederationPermission(String method, String path, String body) {
        var answer = harness.call(STATION, method, path, body, StationPermission.LOGIN);

        assertEquals(403, answer.code());
        verifyNoInteractions(groups);
    }

    @Test
    void aGroupIsCreatedWithTheSettingsGiven() {
        when(groups.create(eq(STATION), any())).thenReturn(detail());

        var answer = harness.call(STATION, "POST", GROUPS, SETTINGS, FEDERATION);

        assertEquals(201, answer.code());
        verify(groups)
                .create(
                        STATION,
                        new StationGroupService.FederationGroupSettings(
                                "Kreisverbund",
                                "Alle",
                                GroupJoinPolicy.REQUEST,
                                DiscoveryVisibility.PUBLIC,
                                Set.of(CapabilityType.EVENT_SHARE)));
    }

    @Test
    void theLimitOfGroupsPerStationReachesTheStation() {
        when(groups.create(eq(STATION), any())).thenThrow(FederationRefusal.GROUP_LIMIT_OF_STATION.raise());

        var answer = harness.call(STATION, "POST", GROUPS, SETTINGS, FEDERATION);

        assertEquals(FederationRefusal.GROUP_LIMIT_OF_STATION, refusalOf(answer));
    }

    @Test
    void aCodeIsEnteredWithItsMessage() {
        when(groups.join(STATION, "ember-group-a-b", "Hallo"))
                .thenReturn(new StationGroupService.FederationGroupJoinOutcome(GROUP, false, 12));

        var answer = json(harness.call(
                STATION,
                "POST",
                PREFIX + "/federation/group-codes",
                "{\"code\": \"ember-group-a-b\", \"message\": \"Hallo\"}",
                FEDERATION));

        assertEquals(12, answer.path("requestId").asInt());
    }

    @Test
    void aCodeThatIsNoGroupCodeOrABannedStationIsRefused() {
        when(groups.join(STATION, "ember-code-x", "")).thenThrow(FederationRefusal.GROUP_CODE_NOT_A_GROUP_CODE.raise());
        when(groups.join(STATION, "ember-group-banned", "")).thenThrow(FederationRefusal.GROUP_STATION_REMOVED.raise());

        var notACode = harness.call(
                STATION, "POST", PREFIX + "/federation/group-codes", "{\"code\": \"ember-code-x\"}", FEDERATION);
        var banned = harness.call(
                STATION, "POST", PREFIX + "/federation/group-codes", "{\"code\": \"ember-group-banned\"}", FEDERATION);

        assertEquals(FederationRefusal.GROUP_CODE_NOT_A_GROUP_CODE, refusalOf(notACode));
        assertEquals(FederationRefusal.GROUP_STATION_REMOVED, refusalOf(banned));
    }

    @Test
    void discoveryListsGroupsAndAsksForTheEntryChosen() {
        when(groups.discover(STATION)).thenReturn(List.of());
        when(groups.askFromDiscovery(STATION, GROUP, "abc", "Hallo"))
                .thenReturn(new StationGroupService.FederationGroupJoinOutcome(GROUP, false, 3));

        var listed = harness.call(STATION, "GET", PREFIX + "/federation/group-discovery", null, FEDERATION);
        var asked = json(harness.call(
                STATION,
                "POST",
                PREFIX + "/federation/group-discovery",
                "{\"groupUid\": \"" + GROUP + "\", \"instance\": \"abc\", \"message\": \"Hallo\"}",
                FEDERATION));
        var nothing = harness.call(STATION, "POST", PREFIX + "/federation/group-discovery", "{}", FEDERATION);

        assertEquals(200, listed.code());
        assertEquals(3, asked.path("requestId").asInt());
        assertEquals(FederationRefusal.GROUP_NOT_IN_DISCOVERY, refusalOf(nothing));
    }

    @Test
    void membersLeaveAndMarkOthersAsNotToBePaired() {
        when(groups.detail(STATION, GROUP)).thenReturn(detail());

        var left = harness.call(STATION, "POST", AT + "/leave", null, FEDERATION);
        var marked = harness.call(
                STATION, "PUT", AT + "/members/" + OTHER + "/not-paired", "{\"notPaired\": true}", FEDERATION);

        assertEquals(204, left.code());
        assertEquals(200, marked.code());
        verify(groups).leave(STATION, GROUP);
        verify(groups).setNotPaired(STATION, GROUP, OTHER, true);
    }

    @Test
    void theLastManagerCannotLeave() {
        doThrow(FederationRefusal.GROUP_LAST_MANAGER.raise()).when(groups).leave(STATION, GROUP);

        var answer = harness.call(STATION, "POST", AT + "/leave", null, FEDERATION);

        assertEquals(FederationRefusal.GROUP_LAST_MANAGER, refusalOf(answer));
    }

    @Test
    void managersAnswerRequestsIssueInvitesAndLiftBans() {
        when(groups.requests(STATION, GROUP))
                .thenReturn(List.of(new StationGroupService.FederationGroupRequestView(
                        5, OTHER, "Wache Fern", null, "Hallo", Instant.EPOCH)));
        when(groups.invites(STATION, GROUP))
                .thenReturn(List.of(new StationGroupService.FederationGroupInvite(8, Instant.EPOCH, Instant.EPOCH)));
        when(groups.bans(STATION, GROUP))
                .thenReturn(List.of(new StationGroupService.FederationGroupBan(OTHER, "Wache Fern", Instant.EPOCH)));
        when(groups.issueInvite(STATION, GROUP)).thenReturn("ember-group-a-b-token");

        assertEquals(
                "Hallo",
                json(harness.call(STATION, "GET", AT + "/requests", null, FEDERATION))
                        .path(0)
                        .path("message")
                        .asString());
        assertEquals(
                204,
                harness.call(STATION, "POST", AT + "/requests/5/accept", null, FEDERATION)
                        .code());
        assertEquals(
                204,
                harness.call(STATION, "POST", AT + "/requests/6/decline", null, FEDERATION)
                        .code());
        assertEquals(
                8,
                json(harness.call(STATION, "GET", AT + "/invites", null, FEDERATION))
                        .path(0)
                        .path("id")
                        .asInt());
        var issued = harness.call(STATION, "POST", AT + "/invites", null, FEDERATION);
        assertEquals(201, issued.code());
        assertEquals("ember-group-a-b-token", json(issued).path("inviteCode").asString());
        assertEquals(
                204,
                harness.call(STATION, "DELETE", AT + "/invites/8", null, FEDERATION)
                        .code());
        assertEquals(
                "Wache Fern",
                json(harness.call(STATION, "GET", AT + "/bans", null, FEDERATION))
                        .path(0)
                        .path("stationName")
                        .asString());
        assertEquals(
                204,
                harness.call(STATION, "DELETE", AT + "/bans/" + OTHER, null, FEDERATION)
                        .code());

        verify(groups).accept(STATION, GROUP, 5);
        verify(groups).decline(STATION, GROUP, 6);
        verify(groups).withdrawInvite(STATION, GROUP, 8);
        verify(groups).liftBan(STATION, GROUP, OTHER);
    }

    @Test
    void aStationThatIsNoManagerIsRefusedTheManagersScreens() {
        when(groups.requests(STATION, GROUP)).thenThrow(FederationRefusal.GROUP_MANAGERS_ONLY.raise());
        doThrow(FederationRefusal.GROUP_MANAGERS_ONLY.raise()).when(groups).remove(STATION, GROUP, OTHER);

        assertEquals(
                FederationRefusal.GROUP_MANAGERS_ONLY,
                refusalOf(harness.call(STATION, "GET", AT + "/requests", null, FEDERATION)));
        assertEquals(
                FederationRefusal.GROUP_MANAGERS_ONLY,
                refusalOf(harness.call(STATION, "DELETE", AT + "/members/" + OTHER, null, FEDERATION)));
    }

    @Test
    void managersRemoveMembersAndChangeRolesSettingsHostAndTheGroup() {
        when(groups.detail(STATION, GROUP)).thenReturn(detail());

        assertEquals(
                204,
                harness.call(STATION, "DELETE", AT + "/members/" + OTHER, null, FEDERATION)
                        .code());
        assertEquals(
                200,
                harness.call(STATION, "PUT", AT + "/members/" + OTHER + "/role", "{\"role\": \"MANAGER\"}", FEDERATION)
                        .code());
        assertEquals(
                200,
                harness.call(STATION, "PUT", AT + "/settings", SETTINGS, FEDERATION)
                        .code());
        assertEquals(
                204,
                harness.call(STATION, "POST", AT + "/handover", "{\"stationUid\": \"" + OTHER + "\"}", FEDERATION)
                        .code());
        assertEquals(204, harness.call(STATION, "DELETE", AT, null, FEDERATION).code());

        verify(groups).remove(STATION, GROUP, OTHER);
        verify(groups).setRole(STATION, GROUP, OTHER, GroupRole.MANAGER);
        verify(groups).updateSettings(eq(STATION), eq(GROUP), any());
        verify(groups).handOver(STATION, GROUP, OTHER);
        verify(groups).dissolve(STATION, GROUP);
    }

    @Test
    void aHandoverTheNewHostHasNotAnsweredYetIsAccepted() {
        when(groups.handOver(STATION, GROUP, OTHER)).thenReturn(GroupHandovers.HandOver.PENDING);

        var answer = harness.call(STATION, "POST", AT + "/handover", "{\"stationUid\": \"" + OTHER + "\"}", FEDERATION);

        assertEquals(202, answer.code());
    }

    @Test
    void membersReadTheLogoOfAGroupHostedHere() {
        when(groups.logo(STATION, GROUP, 64)).thenReturn(new MediaContent(new byte[] {7}, "image/png"));
        when(groups.logo(STATION, OTHER, 0)).thenThrow(FederationRefusal.GROUP_NOT_HERE.raise());

        var answer = harness.call(STATION, "GET", AT + "/logo?size=64", null, StationPermission.LOGIN);
        var stranger = harness.call(STATION, "GET", GROUPS + "/" + OTHER + "/logo", null, StationPermission.LOGIN);

        assertEquals(200, answer.code());
        assertTrue(RouteHarness.header(answer, "Content-Type").startsWith("image/png"));
        assertEquals(FederationRefusal.GROUP_NOT_HERE, refusalOf(stranger));
    }

    @Test
    void aRoleOrANewHostLeftOutIsRefused() {
        var noRole = harness.call(STATION, "PUT", AT + "/members/" + OTHER + "/role", "{}", FEDERATION);
        var noHost = harness.call(STATION, "POST", AT + "/handover", "{}", FEDERATION);

        assertEquals(FederationRefusal.GROUP_ROLE_MISSING, refusalOf(noRole));
        assertEquals(FederationRefusal.GROUP_STATION_MISSING, refusalOf(noHost));
        verify(groups, never()).setRole(anyInt(), any(), any(), any());
        verify(groups, never()).handOver(anyInt(), any(), any());
    }

    private Response upload(String contentType, byte[] data) {
        var session = harness.as(TestSessions.member(STATION, FEDERATION));
        return harness.request(client -> client.request(
                AT + "/logo", session.andThen(TestUploads.multipartPut("logo", "logo", contentType, data))));
    }

    @Test
    void aManagerSetsAndRemovesTheLogoOfAGroupHostedHere() throws IOException {
        var answer = upload("image/png", new byte[] {1, 2, 3});
        var removed = harness.call(STATION, "DELETE", AT + "/logo", null, FEDERATION);

        assertEquals(204, answer.code());
        assertEquals(204, removed.code());
        verify(groups).storeLogo(STATION, GROUP, new byte[] {1, 2, 3});
        verify(groups).removeLogo(STATION, GROUP);
    }

    @Test
    void aLogoOfAGroupHostedElsewhereOrOfAKindNotTakenIsRefused() throws IOException {
        doThrow(FederationRefusal.GROUP_LOGO_ONLY_ON_HOST.raise())
                .when(groups)
                .storeLogo(eq(STATION), eq(GROUP), any());

        assertEquals(FederationRefusal.GROUP_LOGO_ONLY_ON_HOST, refusalOf(upload("image/png", new byte[] {1})));
        assertEquals(StationRefusal.LOGO_KIND_NOT_TAKEN, refusalOf(upload("image/svg+xml", new byte[] {1})));
    }
}
