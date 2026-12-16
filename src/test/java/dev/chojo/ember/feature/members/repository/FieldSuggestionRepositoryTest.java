/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.repository;

import dev.chojo.ember.feature.members.entity.FieldSuggestionOutcome;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Suggested answers, one open per member and field, decided once, with at most one document each. */
class FieldSuggestionRepositoryTest extends RepositoryTestBase {
    private static FieldSuggestionRepository suggestions;
    private static Station station;
    private static Station otherStation;
    private static int fieldId;

    @BeforeAll
    static void setup() {
        suggestions = new FieldSuggestionRepository();
        station = stationRepo.create("Suggestion Station");
        otherStation = stationRepo.create("Suggestion Other Station");
        fieldId = profileFieldRepo
                .create(station.id(), "Juleica", FieldType.DATE, ProfileFieldConfig.empty(), false, true, null)
                .id();
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
    }

    private static StationMember memberAt(Station at, String name) {
        var account = accountRepo.create("suggestion-" + name + "@test.com", name, "Member");
        return stationMemberRepo.create(at.id(), account.id());
    }

    @Test
    void suggestingAgainClosesTheOpenSuggestionAsReplaced() {
        var member = memberAt(station, "again");
        var first = suggestions.suggest(fieldId, member.id(), "2027-01-01", "neue Karte", member.id());

        assertEquals(first.id(), suggestions.closeOpen(fieldId, member.id()).orElseThrow());
        var second = suggestions.suggest(fieldId, member.id(), "2027-02-01", null, member.id());

        assertNotEquals(first.id(), second.id());
        assertTrue(suggestions.findOpenById(first.id()).isEmpty());
        assertFalse(suggestions.decide(first.id(), FieldSuggestionOutcome.APPROVED, member.id(), null));
        var open = suggestions.findOpen(fieldId, member.id()).orElseThrow();
        assertEquals("2027-02-01", open.value());
        assertNull(open.note());
        assertTrue(suggestions
                .closeOpen(fieldId, memberAt(station, "nothing").id())
                .isEmpty());
    }

    @Test
    void aSuggestionIsDecidedOnceAndLeavesRoomForANewOne() {
        var member = memberAt(station, "once");
        var decider = memberAt(station, "decider");
        var suggestion = suggestions.suggest(fieldId, member.id(), "2027-01-01", null, member.id());

        assertTrue(suggestions.decide(suggestion.id(), FieldSuggestionOutcome.DENIED, decider.id(), "Falsches Datum"));
        assertFalse(suggestions.decide(suggestion.id(), FieldSuggestionOutcome.APPROVED, decider.id(), null));
        assertTrue(suggestions.findOpenById(suggestion.id()).isEmpty());
        assertTrue(suggestions.closeOpen(fieldId, member.id()).isEmpty());

        var next = suggestions.suggest(fieldId, member.id(), "2027-03-01", null, member.id());
        assertNotEquals(suggestion.id(), next.id());
    }

    @Test
    void theStationListHoldsOnlyOpenSuggestionsOfItsCurrentMembers() {
        var current = memberAt(station, "current");
        var former = memberAt(station, "former");
        var elsewhere = memberAt(otherStation, "elsewhere");
        int otherField = profileFieldRepo
                .create(otherStation.id(), "Juleica", FieldType.DATE, ProfileFieldConfig.empty(), false, true, null)
                .id();
        var open = suggestions.suggest(fieldId, current.id(), "2027-01-01", null, current.id());
        suggestions.suggest(fieldId, former.id(), "2027-01-01", null, former.id());
        stationMemberRepo.setFormer(former.id(), true);
        suggestions.suggest(otherField, elsewhere.id(), "2027-01-01", null, elsewhere.id());

        var listed = suggestions.findOpenAtStation(station.id());

        assertTrue(listed.stream().anyMatch(suggestion -> suggestion.id() == open.id()));
        assertTrue(listed.stream().noneMatch(suggestion -> suggestion.memberId() == former.id()));
        assertTrue(listed.stream().noneMatch(suggestion -> suggestion.memberId() == elsewhere.id()));
    }

    @Test
    void aDocumentIsReplacedAndForgotten() {
        var member = memberAt(station, "document");
        var suggestion = suggestions.suggest(fieldId, member.id(), "2027-01-01", null, member.id());

        suggestions.putFile(suggestion.id(), "front.pdf", "application/pdf", 100);
        suggestions.putFile(suggestion.id(), "both.pdf", "application/pdf", 200);
        var file = suggestions.findFile(suggestion.id()).orElseThrow();
        assertEquals("both.pdf", file.fileName());
        assertEquals(200, file.sizeBytes());

        var other =
                suggestions.suggest(fieldId, memberAt(station, "document-other").id(), "\"x\"", null, member.id());
        var found = suggestions.findFiles(List.of(suggestion.id(), other.id()));
        assertEquals(1, found.size());
        assertEquals("both.pdf", found.get(suggestion.id()).fileName());
        assertTrue(suggestions.findFiles(List.of()).isEmpty());

        assertTrue(suggestions.deleteFile(suggestion.id()));
        assertTrue(suggestions.findFile(suggestion.id()).isEmpty());
    }

    @Test
    void anAudienceKeepsItsOwnSuggestionSetting() {
        int field = profileFieldRepo
                .create(station.id(), "Führerschein", FieldType.TEXT, ProfileFieldConfig.empty(), false, true, null)
                .id();
        profileFieldRepo.assignToRole(field, ProfileFieldScope.MEMBER, 0, null, null, null, false);
        profileFieldRepo.assignToRole(field, ProfileFieldScope.TEAM, 0, null, null, null);

        var assignments = profileFieldRepo.findAssignments(field);
        var member = assignments.stream()
                .filter(a -> a.role() == ProfileFieldScope.MEMBER)
                .findFirst()
                .orElseThrow();
        var team = assignments.stream()
                .filter(a -> a.role() == ProfileFieldScope.TEAM)
                .findFirst()
                .orElseThrow();
        assertEquals(Boolean.FALSE, member.suggestableOverride());
        assertFalse(member.suggestable(true));
        assertNull(team.suggestableOverride());
        assertTrue(team.suggestable(true));
    }
}
