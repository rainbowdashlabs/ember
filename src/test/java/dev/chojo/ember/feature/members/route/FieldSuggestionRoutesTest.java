/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.FieldSuggestion;
import dev.chojo.ember.feature.members.entity.FieldSuggestionFile;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.FieldSuggestionService;
import dev.chojo.ember.feature.members.service.StationMemberService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Suggested answers over HTTP: a member of another station is unknown here, the service decides the rest. */
class FieldSuggestionRoutesTest {
    private static final int STATION = 3;
    private static final int MEMBER = 40;
    private static final int STRANGER = 41;

    private final FieldSuggestionService suggestions = mock(FieldSuggestionService.class);
    private final StationMemberService members = mock(StationMemberService.class);
    private final RouteHarness harness = RouteHarness.serving(new FieldSuggestionRoutes(suggestions, members));

    private static FieldSuggestion open(int id, int memberId) {
        return new FieldSuggestion(id, 7, memberId, "\"x\"", null, memberId, Instant.EPOCH, null, null, null, null);
    }

    @Test
    void aSuggestionAboutAMemberOfAnotherStationIsUnknownHere() {
        memberAt(STRANGER, STATION + 1);
        when(suggestions.findOpen(8)).thenReturn(Optional.of(open(8, STRANGER)));

        var answer = harness.call(STATION, "POST", "/field-suggestions/8/approve", "{}", StationPermission.USER);

        assertEquals(404, answer.code());
        verify(suggestions, never()).approve(any(), anyInt());
    }

    private void memberAt(int id, int stationId) {
        when(members.findById(id))
                .thenReturn(Optional.of(new StationMember(
                        id, stationId, UUID.randomUUID(), id, false, null, "M", StationUserType.MEMBER, null)));
    }

    @Test
    void aSuggestionArrivesWithItsValueNoteAndDocument() {
        memberAt(MEMBER, STATION);
        var session = harness.as(TestSessions.member(STATION, StationPermission.USER));

        var answer = harness.request(client -> client.request(
                PREFIX + "/station-members/" + MEMBER + "/fields/7/suggestion",
                session.andThen(TestUploads.multipart(
                        "karte.pdf", new byte[] {1}, Map.of("value", "\"2027-01-01\"", "note", "neu")))));

        assertEquals(201, answer.code());
        verify(suggestions).suggest(any(), eq(MEMBER), eq(7), eq("\"2027-01-01\""), eq("neu"), isNotNull());
    }

    @Test
    void aMemberOfAnotherStationIsUnknownHere() {
        memberAt(STRANGER, STATION + 1);

        var answer = harness.call(
                STATION, "POST", "/station-members/" + STRANGER + "/fields/7/suggestion", null, StationPermission.USER);

        assertEquals(404, answer.code());
        verify(suggestions, never()).suggest(any(), anyInt(), anyInt(), anyString(), any(), any());
    }

    @Test
    void decisionsAndTheDocumentGoThroughTheService() {
        memberAt(MEMBER, STATION);
        when(suggestions.findOpen(5)).thenReturn(Optional.of(open(5, MEMBER)));
        when(suggestions.findOpen(6)).thenReturn(Optional.of(open(6, MEMBER)));
        when(suggestions.decidableViews(any())).thenReturn(List.of());
        when(suggestions.documentOf(any(), eq(5)))
                .thenReturn(Optional.of(new FieldSuggestionService.SuggestionDocument(
                        new FieldSuggestionFile(5, "karte.pdf", "application/pdf", 3), new byte[] {1, 2, 3})));
        when(suggestions.documentOf(any(), eq(6))).thenReturn(Optional.empty());
        var session = harness.as(TestSessions.member(STATION, StationPermission.USER));

        harness.run((server, client) -> {
            assertEquals(
                    0, json(client.get(PREFIX + "/field-suggestions", session)).size());
            assertEquals(
                    204,
                    client.post(PREFIX + "/field-suggestions/5/approve", body("{}"), session)
                            .code());
            assertEquals(
                    204,
                    client.post(PREFIX + "/field-suggestions/5/deny", body("{\"reason\": \"alt\"}"), session)
                            .code());
            assertEquals(
                    200,
                    client.get(PREFIX + "/field-suggestions/5/file", session).code());
            var missing = client.get(PREFIX + "/field-suggestions/6/file", session);
            assertEquals(404, missing.code());
            assertEquals(
                    MemberRefusal.FIELD_SUGGESTION_NOT_OPEN.code(),
                    json(missing).path("code").asString());
        });

        verify(suggestions).approve(any(), eq(5));
        verify(suggestions).deny(any(), eq(5), eq("alt"));
    }
}
