/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.members.service;

import dev.chojo.ember.api.TestUploads;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FieldAnswerSuggested;
import dev.chojo.ember.event.events.FieldSuggestionDecided;
import dev.chojo.ember.feature.members.entity.FieldCareAccess;
import dev.chojo.ember.feature.members.entity.FieldOrigin;
import dev.chojo.ember.feature.members.entity.FieldValueEntry;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.entity.ProfileFieldScope;
import dev.chojo.ember.feature.members.entity.ProfileWriter;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.FieldSuggestionRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.storage.backend.StorageBackendResolver;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.feature.storage.entity.StorageScope;
import dev.chojo.ember.feature.storage.entity.Variant;
import dev.chojo.ember.feature.storage.service.StorageService;
import dev.chojo.ember.repository.RepositoryTestBase;
import io.javalin.http.UploadedFile;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Suggested answers to read-only fields: who suggests, who decides, and where the value and document go. */
class FieldSuggestionServiceTest extends RepositoryTestBase {
    private static final List<Integer> ACCOUNTS = new ArrayList<>();
    private static final byte[] SCAN = "%PDF-1.4 scan".getBytes(StandardCharsets.UTF_8);

    private static FieldSuggestionService service;
    private static StorageService storage;
    private static DomainEventBus eventBus;
    private static Station otherStation;
    private static FieldSuggestionRepository suggestions;
    private static Station station;
    private static StationMember editor;
    private static StationMember caretaker;
    private static StationMember guardian;
    private static StationMember stranger;
    private static ProfileField juleica;
    private static ProfileField licence;
    private static ProfileField shoeSize;

    @BeforeAll
    static void setup() {
        var backend = localStorage();
        storage = new StorageService(new StorageBackendResolver(backend), backend);
        suggestions = new FieldSuggestionRepository();
        eventBus = mock(DomainEventBus.class);
        service = new FieldSuggestionService(
                suggestions,
                stationMemberRepo,
                profileFieldService,
                fieldAccess,
                new GuardianPolicy(stationMemberRepo),
                newDocumentIntake(),
                storage,
                newDocumentService(storage),
                new ModuleAvailability(stationRepo, clusterRepo),
                eventBus,
                memberIdentityFactory);

        station = stationRepo.create("Field Suggestion Station");
        otherStation = stationRepo.create("Field Suggestion Other Station");
        editor = member("editor");
        caretaker = member("caretaker");
        guardian = member("guardian");
        stranger = member("stranger");

        juleica = askedOf("Juleica", "{\"suggestable\": true}", true);
        licence = askedOf("Führerschein", "{\"suggestable\": true, \"suggestionDocumentRequired\": true}", true);
        shoeSize = askedOf("Schuhgröße", "{\"suggestable\": true}", false);

        var youth = memberGroupRepo.create(station.id(), "Jugendleitung");
        memberGroupRepo.addMember(youth.id(), caretaker.id());
        fieldCareRepo.replaceForField(juleica.id(), Map.of(youth.id(), FieldCareAccess.EDIT));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        ACCOUNTS.forEach(accountRepo::delete);
    }

    @Test
    void aMemberSuggestsAndAnEditorApprovesTheValueTheySaw() {
        var member = member("approved");
        var first = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", "neu", null);
        var second = service.suggest(session(member), member.id(), juleica.id(), "\"2027-02-01\"", null, null);

        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_OPEN,
                () -> service.approve(session(editor, StationPermission.MEMBER_EDIT), first.id()));
        service.approve(session(editor, StationPermission.MEMBER_EDIT), second.id());

        assertEquals("2027-02-01", answerOf(member, juleica));
        assertTrue(suggestions.findOpen(juleica.id(), member.id()).isEmpty());
    }

    @Test
    void aCaretakerWithWritingDecidesOnlyTheFieldTheyLookAfter() {
        var member = member("cared");
        var cared = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", null, null);
        var other = service.suggest(session(member), member.id(), shoeSizeAsReadOnlyFor(member), "\"44\"", null, null);
        var reader = session(caretaker, StationPermission.MEMBER_LIST);

        assertTrue(service.mayDecide(reader, cared));
        assertFalse(service.mayDecide(reader, other));
        assertTrue(service.decidableBy(reader).stream().anyMatch(suggestion -> suggestion.id() == cared.id()));
        assertTrue(service.decidableBy(reader).stream().noneMatch(suggestion -> suggestion.id() == other.id()));

        service.approve(reader, cared.id());
        assertEquals("2027-01-01", answerOf(member, juleica));
    }

    @Test
    void nobodyDecidesTheirOwnSuggestionOrAnswer() {
        var member = member("own");
        var suggestion = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", null, null);

        assertFalse(service.mayDecide(session(member, StationPermission.MEMBER_EDIT), suggestion));
        assertFalse(service.mayDecide(session(stranger), suggestion));
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_OPEN, () -> service.approve(session(stranger), suggestion.id()));
    }

    @Test
    void aGuardianSuggestsForTheirWardAndNobodyElseDoes() {
        var ward = member("ward");
        stationMemberRepo.addManager(guardian.id(), ward.id());

        var suggestion = service.suggest(session(guardian), ward.id(), juleica.id(), "\"2027-01-01\"", null, null);
        assertEquals(guardian.id(), suggestion.suggestedBy());
        assertFalse(service.mayDecide(session(guardian, StationPermission.MEMBER_EDIT), suggestion));
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_YOURS,
                () -> service.suggest(session(stranger), ward.id(), juleica.id(), "\"2027-01-01\"", null, null));
    }

    @Test
    void onlyAReadOnlyFieldTakingSuggestionsTakesThem() {
        var member = member("writable");

        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_OFFERED,
                () -> service.suggest(session(member), member.id(), shoeSize.id(), "\"44\"", null, null));
    }

    @Test
    void aSuggestionIsCheckedLikeAnAnswer() {
        var member = member("checked");

        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOTE_TOO_LONG,
                () -> service.suggest(
                        session(member),
                        member.id(),
                        juleica.id(),
                        "\"2027-01-01\"",
                        "x".repeat(FieldSuggestionService.MAX_TEXT_LENGTH + 1),
                        null));
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NEEDS_DOCUMENT,
                () -> service.suggest(session(member), member.id(), licence.id(), "\"B\"", null, null));
        assertTrue(suggestions.findOpenOfMember(member.id()).isEmpty());
    }

    @Test
    void anApprovedDocumentIsFiledWithTheMember() {
        var member = member("filed");
        var suggestion = service.suggest(session(member), member.id(), licence.id(), "\"B, BE\"", null, scan());

        var document = service.documentOf(session(editor, StationPermission.MEMBER_EDIT), suggestion.id())
                .orElseThrow();
        assertArrayEquals(SCAN, document.bytes());
        service.approve(session(editor, StationPermission.MEMBER_EDIT), suggestion.id());

        assertEquals("B, BE", answerOf(member, licence));
        assertTrue(suggestions.findFile(suggestion.id()).isEmpty());
        assertTrue(bytesOf(suggestion.id()).isEmpty());
        assertTrue(memberDocumentRepo.findByMember(station.id(), member.id(), true).stream()
                .anyMatch(filed -> filed.title().equals("Führerschein")));
    }

    @Test
    void aDeniedOrWithdrawnSuggestionLeavesTheAnswerAndDropsTheDocument() {
        var member = member("denied");
        var denied = service.suggest(session(member), member.id(), licence.id(), "\"C\"", null, scan());
        service.deny(session(editor, StationPermission.MEMBER_EDIT), denied.id(), "Kein Nachweis für C");

        assertEquals("", answerOf(member, licence));
        assertTrue(suggestions.findFile(denied.id()).isEmpty());
        assertTrue(bytesOf(denied.id()).isEmpty());

        var withdrawn = service.suggest(session(member), member.id(), licence.id(), "\"C1\"", null, scan());
        service.withdraw(session(member), member.id(), licence.id());
        assertTrue(suggestions.findOpen(licence.id(), member.id()).isEmpty());
        assertTrue(suggestions.findFile(withdrawn.id()).isEmpty());
        assertTrue(bytesOf(withdrawn.id()).isEmpty());
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NONE_WAITING,
                () -> service.withdraw(session(member), member.id(), licence.id()));
    }

    @Test
    void aReplacedSuggestionTakesItsDocumentWithIt() {
        var member = member("replaced");
        var first = service.suggest(session(member), member.id(), licence.id(), "\"B\"", null, scan());
        service.suggest(session(member), member.id(), licence.id(), "\"BE\"", null, scan());

        assertTrue(suggestions.findFile(first.id()).isEmpty());
        assertTrue(bytesOf(first.id()).isEmpty());
    }

    @Test
    void theDecidersAreAskedOnceAndTheMemberLearnsTheOutcome() {
        var member = member("announced");
        var suggestion = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", null, null);
        verify(eventBus).publish(new FieldAnswerSuggested(station.id(), member.id(), juleica.id(), member.id()));

        service.deny(session(editor, StationPermission.MEMBER_EDIT), suggestion.id(), "Datum fehlt");
        verify(eventBus)
                .publish(new FieldSuggestionDecided(
                        station.id(), member.id(), juleica.id(), member.id(), false, "Datum fehlt"));

        var second = service.suggest(session(member), member.id(), juleica.id(), "\"2027-02-01\"", null, null);
        service.approve(session(editor, StationPermission.MEMBER_EDIT), second.id());
        verify(eventBus)
                .publish(new FieldSuggestionDecided(station.id(), member.id(), juleica.id(), member.id(), true, null));
    }

    @Test
    void aCorrectionAsksTheDecidersNothingNew() {
        var member = member("corrected");
        service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", null, null);
        service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-02\"", null, null);

        verify(eventBus, times(1))
                .publish(argThat(event ->
                        event instanceof FieldAnswerSuggested suggested && suggested.memberId() == member.id()));
    }

    @Test
    void aRefusedApprovalAnnouncesNothing() {
        var member = member("quiet");
        var field = askedOf("Quiet " + member.id(), "{\"suggestable\": true}", true);
        var suggestion = service.suggest(session(member), member.id(), field.id(), "\"x\"", null, null);
        profileFieldRepo.unassignRole(field.id(), ProfileFieldScope.MEMBER);

        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_CANNOT_BE_WRITTEN,
                () -> service.approve(session(editor, StationPermission.MEMBER_EDIT), suggestion.id()));
        verify(eventBus, never())
                .publish(argThat(
                        event -> event instanceof FieldSuggestionDecided decided && decided.memberId() == member.id()));
    }

    @Test
    void theViewsShowTheAnswerASuggestionWouldReplace() {
        var member = member("viewed");
        profileFieldService.setValues(
                member.id(),
                List.of(new FieldValueEntry(juleica.id(), "\"2026-01-01\"")),
                editor.id(),
                ProfileWriter.station(true));
        var suggestion = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", "neu", scan());

        var own = service.openViewsOf(session(member), member.id());
        assertEquals(1, own.size());
        assertFalse(own.getFirst().decidable());
        assertEquals("karte.pdf", own.getFirst().fileName());

        var decided = service.decidableViews(session(editor, StationPermission.MEMBER_EDIT)).stream()
                .filter(view -> view.id() == suggestion.id())
                .findFirst()
                .orElseThrow();
        assertTrue(decided.decidable());
        assertEquals("Juleica", decided.fieldName());
        assertTrue(decided.currentValue().contains("2026-01-01"));
        assertEquals("neu", decided.note());
        assertTrue(service.openViewsOf(session(stranger), member.id()).isEmpty());
    }

    @Test
    void anApprovalThatCannotBeWrittenAnyMoreKeepsTheSuggestionOpen() {
        var member = member("unasked");
        var field = askedOf("Atemschutz " + member.id(), "{\"suggestable\": true}", true);
        var suggestion = service.suggest(session(member), member.id(), field.id(), "\"G26\"", null, null);
        profileFieldRepo.unassignRole(field.id(), ProfileFieldScope.MEMBER);

        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_CANNOT_BE_WRITTEN,
                () -> service.approve(session(editor, StationPermission.MEMBER_EDIT), suggestion.id()));
        assertTrue(suggestions.findOpenById(suggestion.id()).isPresent());
    }

    @Test
    void aCaretakerWhoAlsoLooksAfterTheMemberWritesAsCaretaker() {
        var ward = member("caretakers-ward");
        stationMemberRepo.addManager(caretaker.id(), ward.id());
        var suggestion = service.suggest(session(ward), ward.id(), juleica.id(), "\"2027-05-01\"", null, null);

        service.approve(session(caretaker, StationPermission.MEMBER_LIST), suggestion.id());

        assertEquals("2027-05-01", answerOf(ward, juleica));
    }

    @Test
    void aCaretakerWhoMayNotListMembersDecidesNothing() {
        var member = member("unlisted");
        var suggestion = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", null, null);

        assertFalse(service.mayDecide(session(caretaker), suggestion));
        assertTrue(service.decidableBy(session(caretaker)).isEmpty());
    }

    @Test
    void theDocumentReachesOnlyTheMemberTheirGuardianAndTheDeciders() {
        var ward = member("document-ward");
        stationMemberRepo.addManager(guardian.id(), ward.id());
        var suggestion = service.suggest(session(guardian), ward.id(), licence.id(), "\"B\"", null, scan());
        var elsewhere = memberAt(otherStation, "document-elsewhere");

        assertArrayEquals(
                SCAN,
                service.documentOf(session(ward), suggestion.id()).orElseThrow().bytes());
        assertArrayEquals(
                SCAN,
                service.documentOf(session(guardian), suggestion.id())
                        .orElseThrow()
                        .bytes());
        assertTrue(service.documentOf(session(editor, StationPermission.MEMBER_EDIT), suggestion.id())
                .isPresent());
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_OPEN, () -> service.documentOf(session(stranger), suggestion.id()));
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_OPEN,
                () -> service.documentOf(session(caretaker, StationPermission.MEMBER_LIST), suggestion.id()));
        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_NOT_OPEN,
                () -> service.documentOf(
                        stationSession(elsewhere, StationPermission.USER, StationPermission.MEMBER_EDIT),
                        suggestion.id()));
    }

    @Test
    void aValueTheFieldWouldNotTakeIsRefusedAtOnce() {
        var member = member("dated");
        var field = profileFieldRepo.create(
                station.id(),
                "Gültig bis " + member.id(),
                FieldType.DATE,
                ProfileFieldConfig.parse("{\"suggestable\": true}"),
                false,
                true,
                null);
        profileFieldRepo.assignToRole(field.id(), ProfileFieldScope.MEMBER, 0, null, null, null);

        assertRefused(
                MemberRefusal.PROFILE_ANSWER_NOT_ACCEPTED,
                () -> service.suggest(session(member), member.id(), field.id(), "\"irgendwann\"", null, null));
    }

    @Test
    void aReasonLongerThanANotificationCarriesIsRefused() {
        var member = member("long-reason");
        var suggestion = service.suggest(session(member), member.id(), juleica.id(), "\"2027-01-01\"", null, null);

        assertRefused(
                MemberRefusal.FIELD_SUGGESTION_REASON_TOO_LONG,
                () -> service.deny(
                        session(editor, StationPermission.MEMBER_EDIT),
                        suggestion.id(),
                        "x".repeat(FieldSuggestionService.MAX_TEXT_LENGTH + 1)));
        assertTrue(suggestions.findOpenById(suggestion.id()).isPresent());
    }

    @Test
    void withoutDocumentsAnApprovalDropsTheDocumentUnfiled() {
        var member = member("no-documents");
        var suggestion = service.suggest(session(member), member.id(), licence.id(), "\"A\"", null, scan());
        stationRepo.setModuleDisabled(station.id(), StationModule.DOCUMENTS, true);
        try {
            service.approve(session(editor, StationPermission.MEMBER_EDIT), suggestion.id());
        } finally {
            stationRepo.setModuleDisabled(station.id(), StationModule.DOCUMENTS, false);
        }

        assertEquals("A", answerOf(member, licence));
        assertTrue(bytesOf(suggestion.id()).isEmpty());
        assertTrue(
                memberDocumentRepo.findByMember(station.id(), member.id(), true).isEmpty());
    }

    private static java.util.Optional<byte[]> bytesOf(int suggestionId) {
        return storage.readAllBytes(
                new StorageScope.Station(station.id(), stationRepo.requireUid(station.id())),
                StorageCategory.FIELD_SUGGESTION_DOCUMENTS,
                suggestionId + "/file",
                Variant.ORIGINAL);
    }

    private static StationMember memberAt(Station at, String name) {
        var account = accountRepo.create("field-suggestion-" + name + "@test.com", name, "Member");
        ACCOUNTS.add(account.id());
        return stationMemberRepo.create(at.id(), account.id());
    }

    private static int shoeSizeAsReadOnlyFor(StationMember member) {
        var group = memberGroupRepo.create(station.id(), "Schuhe " + member.id());
        memberGroupRepo.addMember(group.id(), member.id());
        var field = profileFieldRepo.create(
                station.id(),
                "Größe " + member.id(),
                FieldType.TEXT,
                ProfileFieldConfig.parse("{\"suggestable\": true}"),
                false,
                true,
                null);
        profileFieldRepo.assignToGroup(field.id(), group.id(), 0, null, null, null);
        return field.id();
    }

    private static String answerOf(StationMember member, ProfileField field) {
        return profileFieldService.findValues(member.id()).stream()
                .filter(value -> value.origin() == FieldOrigin.STATION && value.fieldId() == field.id())
                .map(value -> value.value() == null ? "" : value.value().replace("\"", ""))
                .findFirst()
                .orElse("");
    }

    private static UploadedFile scan() {
        return TestUploads.of("karte.pdf", "application/pdf", SCAN);
    }

    private static dev.chojo.ember.api.StationSession session(StationMember who, StationPermission... permissions) {
        var held = new ArrayList<>(List.of(permissions));
        held.add(StationPermission.USER);
        return stationSession(who, held.toArray(StationPermission[]::new));
    }

    private static StationMember member(String name) {
        var account = accountRepo.create("field-suggestion-" + name + "@test.com", name, "Member");
        ACCOUNTS.add(account.id());
        var created = stationMemberRepo.create(station.id(), account.id());
        stationMemberRepo.setUserType(created.id(), StationUserType.MEMBER);
        return created;
    }

    private static ProfileField askedOf(String name, String config, boolean readonly) {
        var field = profileFieldRepo.create(
                station.id(), name, FieldType.TEXT, ProfileFieldConfig.parse(config), false, readonly, null);
        profileFieldRepo.assignToRole(field.id(), ProfileFieldScope.MEMBER, 0, null, null, null);
        return field;
    }
}
