/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.route;

import dev.chojo.ember.api.RouteHarness;
import dev.chojo.ember.api.TestSessions;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.repository.FieldCareRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.FieldAccess;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.members.service.ProfileFieldService;
import dev.chojo.ember.feature.members.service.StationMemberService;
import dev.chojo.ember.feature.question.FieldType;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static dev.chojo.ember.api.RouteHarness.PREFIX;
import static dev.chojo.ember.api.RouteHarness.body;
import static dev.chojo.ember.api.RouteHarness.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Whether a read-only question takes suggested answers, set on the question and per audience over HTTP. */
class ProfileFieldSuggestionSettingsRoutesTest {
    private static final int STATION = 3;

    private final ProfileFieldService fields = mock(ProfileFieldService.class);

    private RouteHarness harness() {
        return RouteHarness.serving(new ProfileFieldRoutes(
                fields,
                mock(StationMemberService.class),
                new FieldAccess(
                        mock(ProfileFieldRepository.class),
                        mock(FieldCareRepository.class),
                        fields,
                        new GuardianPolicy(mock(StationMemberRepository.class)))));
    }

    private static ProfileField juleica() {
        return new ProfileField(
                9,
                STATION,
                "Juleica",
                FieldType.DATE,
                ProfileFieldConfig.empty(),
                false,
                true,
                null,
                false,
                null,
                null,
                0);
    }

    @Test
    void aQuestionKeepsItsSuggestionSettings() {
        when(fields.create(anyInt(), any(), any(), any(), anyBoolean(), anyBoolean(), any(), anyBoolean()))
                .thenReturn(juleica());
        when(fields.findById(9)).thenReturn(Optional.of(juleica()));
        var harness = harness();
        var editor = harness.as(TestSessions.member(STATION, StationPermission.MEMBER_FIELDS));
        String request = """
                {"name": "Juleica", "fieldType": "DATE", "readonly": true, "config": {"suggestable": true,
                 "suggestionDocumentRequired": true, "suggestionDocumentHint": "Vorder- und Rückseite"}}""";

        harness.run((server, client) -> assertEquals(
                201,
                client.post(PREFIX + "/profile-fields", body(request), editor).code()));

        verify(fields)
                .create(
                        eq(STATION),
                        eq("Juleica"),
                        eq(FieldType.DATE),
                        argThat(config -> config.takesSuggestions()
                                && config.suggestionNeedsDocument()
                                && "Vorder- und Rückseite".equals(config.suggestionDocumentHint())),
                        anyBoolean(),
                        eq(true),
                        any(),
                        anyBoolean());
    }

    @Test
    void aHintLongerThanAFormShowsIsRefusedOnCreateAndChange() {
        when(fields.findById(9)).thenReturn(Optional.of(juleica()));
        var harness = harness();
        var editor = harness.as(TestSessions.member(STATION, StationPermission.MEMBER_FIELDS));
        String hint = "x".repeat(ProfileFieldConfig.MAX_SUGGESTION_HINT_LENGTH + 1);
        String request = """
                {"name": "Juleica", "fieldType": "DATE", "config": {"suggestionDocumentHint": "%s"}}""".formatted(hint);

        harness.run((server, client) -> {
            var created = client.post(PREFIX + "/profile-fields", body(request), editor);
            assertEquals(400, created.code());
            assertEquals(
                    MemberRefusal.FIELD_SUGGESTION_HINT_TOO_LONG.code(),
                    json(created).path("code").asString());
            var changed = client.put(PREFIX + "/profile-fields/9", body(request), editor);
            assertEquals(400, changed.code());
            assertEquals(
                    MemberRefusal.FIELD_SUGGESTION_HINT_TOO_LONG.code(),
                    json(changed).path("code").asString());
        });

        verify(fields, never()).create(anyInt(), any(), any(), any(), anyBoolean(), anyBoolean(), any(), anyBoolean());
        verify(fields, never()).change(anyInt(), any());
    }

    @Test
    void anAudienceDecidesOnSuggestionsForItself() {
        when(fields.findById(9)).thenReturn(Optional.of(juleica()));
        var harness = harness();
        var editor = harness.as(TestSessions.member(STATION, StationPermission.MEMBER_FIELDS));
        String request = """
                {"role": "MEMBER", "position": 0, "suggestableOverride": false}""";

        harness.run((server, client) -> assertEquals(
                204,
                client.put(PREFIX + "/profile-fields/9/assignments", body(request), editor)
                        .code()));

        verify(fields).assignToRole(9, ProfileFieldScope.MEMBER, 0, null, null, null, false);
    }
}
