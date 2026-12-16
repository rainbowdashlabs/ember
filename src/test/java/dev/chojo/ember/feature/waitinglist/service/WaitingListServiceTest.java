/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.waitinglist.service;

import de.chojo.sadu.queries.api.call.Call;
import de.chojo.sadu.queries.api.query.Query;
import dev.chojo.ember.api.UserSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.auth.StationUserType;
import dev.chojo.ember.api.refusal.MemberRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.api.refusal.WaitingListRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.WaitlistInvitationDatesGone;
import dev.chojo.ember.feature.account.service.AuthService;
import dev.chojo.ember.feature.accountlink.service.TestAccountLinks;
import dev.chojo.ember.feature.attendance.entity.AttendanceEntry;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.legal.entity.ConsentProof;
import dev.chojo.ember.feature.mail.entity.WaitlistInvitationDetails;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.entity.RuleNode;
import dev.chojo.ember.feature.members.entity.RuleOperator;
import dev.chojo.ember.feature.members.entity.RuleOwner;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.service.UserTagService;
import dev.chojo.ember.feature.members.service.UserTypeChangeService;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.feature.waitinglist.entity.GuardianInput;
import dev.chojo.ember.feature.waitinglist.entity.WaitingList;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListAnswer;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListEntry;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListEntryStatus;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListFieldConfig;
import dev.chojo.ember.feature.waitinglist.entity.WaitingListInvitation;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.node.IntNode;
import tools.jackson.databind.node.StringNode;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WaitingListServiceTest extends RepositoryTestBase {
    private static final ConsentProof TEST_CONSENT =
            new ConsentProof("c", "p", "t", "127.0.0.1", "DE", "test-agent", Instant.now());

    private static WaitingListService service;
    private static Station station;
    private static AuthService authService;
    private static EmailService emailService;
    private static ModuleAvailability modules;
    private static final List<WaitlistInvitationDatesGone> datesGone = new ArrayList<>();
    private int listId;

    private static List<GuardianInput> guardians(String name, String email) {
        return List.of(new GuardianInput(name, "", email, ""));
    }

    /** An invitation that names no appointment, which is every story not about the appointment. */
    private static WaitingListEntry invite(int entryId) {
        return service.inviteEntry(entryId, null);
    }

    /**
     * An invitation as it was sent some time ago, so it may hold dates that have begun since. Inviting
     * to such a date today is refused, so the dates are written straight onto the invited entry.
     */
    private static WaitingListEntry invitedEarlier(int entryId, WaitingListInvitation invitation) {
        invite(entryId);
        waitingListRepo.updateInvitation(entryId, invitation);
        return service.findEntryById(entryId).orElseThrow();
    }

    private static StationEvent appointment(String name) {
        return eventRepo.create(
                station.id(),
                name,
                "",
                StationEvent.EventType.ONE_TIME,
                null,
                Instant.parse("2099-05-12T18:00:00Z"),
                Instant.parse("2099-05-12T20:00:00Z"),
                null,
                false,
                RegistrationDeadline.none(),
                false,
                null,
                null,
                null,
                null);
    }

    @BeforeAll
    static void setup() {
        emailService = mock(EmailService.class);
        modules = mock(ModuleAvailability.class);
        var notificationService = mock(Notifier.class);
        authService = mock(AuthService.class);
        service = new WaitingListService(
                waitingListRepo,
                stationRepo,
                stationMemberRepo,
                newGroupMemberships(),
                new UserTypeChangeService(stationMemberRepo, newGroupMemberships(), new DomainEventBus(Set.of())),
                accountRepo,
                emailService,
                notificationService,
                TestAccountLinks.inviteService(
                        accountRepo, stationRepo, stationMemberRepo, newGroupMemberships(), authService),
                new WaitlistInvitationMessage(eventRepo, eventFieldRepo, emailService),
                new DomainEventBus(Set.of(new DomainEventHandler<WaitlistInvitationDatesGone>() {
                    @Override
                    public Class<WaitlistInvitationDatesGone> eventType() {
                        return WaitlistInvitationDatesGone.class;
                    }

                    @Override
                    public void handle(WaitlistInvitationDatesGone event) {
                        datesGone.add(event);
                    }
                })),
                newGdprDeletionService(),
                modules,
                new UserTagService(
                        userTagRepo,
                        memberGroupRepo,
                        memberRuleRepo,
                        newGroupMemberships(),
                        new DomainEventBus(Set.of())));
        station = stationRepo.create("WaitlistStation");
    }

    @BeforeEach
    void createList() {
        var list = service.create(
                station.id(), "Test " + UUID.randomUUID(), "", null, 180, null, null, 5, false, true, null, null);
        listId = list.id();
    }

    @Test
    void createAndFindList() {
        var list = service.create(
                station.id(), "New List", "Description", "[age] * 2", 90, null, null, 5, false, true, null, null);
        var found = service.findById(list.id());
        assertTrue(found.isPresent());
        assertEquals("New List", found.get().name());
        assertEquals("[age] * 2", found.get().scoringFormula());
    }

    @Test
    void updateList() {
        var updated = service.update(listId, "Updated", "New desc", "[a]", 60, null, null, 5, false, true, null, null);
        assertTrue(updated.isPresent());
        assertEquals("Updated", updated.get().name());
    }

    @Test
    void deleteList() {
        service.delete(listId);
        assertTrue(service.findById(listId).isEmpty());
    }

    @Test
    void fieldCrud() {
        var field =
                service.createField(listId, "Name", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 0, true, true);
        assertNotNull(field);

        var fields = service.findFieldsByList(listId);
        assertEquals(1, fields.size());

        var updated = service.updateField(
                field.id(), "Full Name", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 0, false, true);
        assertTrue(updated.isPresent());
        assertEquals("Full Name", updated.get().name());

        service.deleteField(field.id());
        assertTrue(service.findFieldsByList(listId).isEmpty());
    }

    /** A member is somebody already in the station, so a waiting list does not ask for one. */
    @Test
    void aTypeTheListDoesNotOfferIsRefused() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.createField(
                        listId, "Pate", FieldType.MEMBER, WaitingListFieldConfig.parse("{}"), 0, false, true));

        assertEquals(WaitingListRefusal.WAITING_LIST_FIELD_TYPE_NOT_OFFERED, refused.refusal());
        assertTrue(service.findFieldsByList(listId).isEmpty());
    }

    @Test
    void inviteCreation() {
        var invite = service.createInvite(listId, 3, null);
        assertNotNull(invite);
        assertTrue(invite.hasUsesLeft());
        assertFalse(invite.isExpired());

        var invites = service.findInvitesByList(listId);
        assertEquals(1, invites.size());
    }

    @Test
    void registerViaInvite() {
        var invite = service.createInvite(listId, 1, null);
        var field =
                service.createField(listId, "Age", FieldType.NUMBER, WaitingListFieldConfig.parse("{}"), 0, true, true);

        var entry = service.registerViaInvite(
                invite.code(),
                "Max",
                "Müller",
                guardians("Sabine", "test@test.com"),
                Map.of(field.id(), IntNode.valueOf(8)),
                "Test note",
                TEST_CONSENT);

        assertNotNull(entry);
        assertEquals("Max", entry.firstname());
        assertEquals("Müller", entry.lastname());
        assertEquals(WaitingListEntryStatus.WAITING, entry.status());

        var usedInvite = service.findInviteByCode(invite.code()).orElseThrow();
        assertFalse(usedInvite.hasUsesLeft());

        var values = service.findEntryValues(entry.id());
        assertEquals(1, values.size());
        assertEquals(IntNode.valueOf(8), values.getFirst().value());
    }

    /** A station that writes in English confirms a registration in English, not in the default German. */
    @Test
    void theRegistrationConfirmationIsWrittenInTheStationsLanguage() {
        var english = stationRepo.create("English Waitlist Station");
        stationRepo.updateLocale(english.id(), "en-GB");
        var list = service.create(
                english.id(), "English " + UUID.randomUUID(), "", null, 180, null, null, 5, false, true, null, null);
        var invite = service.createInvite(list.id(), 1, null);

        service.registerViaInvite(
                invite.code(), "Max", "Miller", guardians("Sarah", "sarah@test.com"), Map.of(), null, TEST_CONSENT);

        verify(emailService)
                .sendWaitlistRegistrationEmail(
                        eq("sarah@test.com"), anyString(), anyString(), anyString(), eq("en"), eq(english.id()));
    }

    @Test
    void registerViaInviteRejectsUsedUpCode() {
        var invite = service.createInvite(listId, 1, null);
        service.registerViaInvite(invite.code(), "A", "", guardians("", "a@test.com"), Map.of(), null, TEST_CONSENT);

        assertThrows(
                IllegalStateException.class,
                () -> service.registerViaInvite(
                        invite.code(), "B", "", guardians("", "b@test.com"), Map.of(), null, TEST_CONSENT));
    }

    @Test
    void manualEntryCreation() {
        var entry =
                service.createEntry(listId, "Child", "Last", guardians("Parent", "email@test.com"), Map.of(), "Notes");
        assertNotNull(entry);

        var found = service.findEntryById(entry.id());
        assertTrue(found.isPresent());
    }

    @Test
    void updateEntryStatus() {
        var entry = service.createEntry(listId, "Child", "Last", guardians("", "e@test.com"), Map.of(), "");
        service.updateEntryStatus(entry.id(), WaitingListEntryStatus.JOINED);

        var found = service.findEntryById(entry.id()).orElseThrow();
        assertEquals(WaitingListEntryStatus.JOINED, found.status());
    }

    @Test
    void selfServiceByToken() {
        var invite = service.createInvite(listId, 1, null);
        var entry = service.registerViaInvite(
                invite.code(), "Max", "", guardians("", "test@test.com"), Map.of(), null, TEST_CONSENT);

        var found = service.findEntryByToken(entry.accessToken());
        assertTrue(found.isPresent());

        service.confirmInterest(entry.accessToken());
        var confirmed = service.findEntryByToken(entry.accessToken()).orElseThrow();
        assertNotNull(confirmed.confirmedAt());

        clearInvocations(emailService);
        service.removeByToken(entry.accessToken());
        assertTrue(
                service.findEntryByToken(entry.accessToken()).isEmpty(),
                "while waiting there is nothing but the entry, so it goes for good");
        verify(emailService, never()).sendWaitlistRemovedEmail(any(), any(), any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void scoreEvaluation() {
        var ageField = service.createField(
                listId, "Alter", FieldType.NUMBER, WaitingListFieldConfig.parse("{}"), 0, true, true);
        var expField = service.createField(
                listId, "Erfahrung", FieldType.CHOICE, WaitingListFieldConfig.parse("{}"), 1, true, true);
        var list = service.update(
                        listId,
                        "Scored",
                        "",
                        "[Alter] * ([Erfahrung] == \"fortgeschritten\" ? 2 : 1)",
                        180,
                        null,
                        null,
                        5,
                        false,
                        true,
                        null,
                        null)
                .orElseThrow();

        var entry = service.createEntry(
                listId,
                "Max",
                "",
                guardians("", "test@test.com"),
                Map.of(ageField.id(), IntNode.valueOf(10), expField.id(), StringNode.valueOf("fortgeschritten")),
                "");

        var values = service.findEntryValues(entry.id());
        var fields = service.findFieldsByList(listId);
        double score = service.evaluateScore(entry, values, fields, list.scoringFormula());
        assertEquals(20.0, score);
    }

    @Test
    void scoreEvaluationWithNoFormula() {
        var entry = service.createEntry(listId, "Max", "", guardians("", "test@test.com"), Map.of(), "");
        var values = service.findEntryValues(entry.id());
        var fields = service.findFieldsByList(listId);
        assertEquals(0.0, service.evaluateScore(entry, values, fields, (String) null));
    }

    @Test
    void countEntries() {
        assertEquals(0, service.countEntries(listId));
        service.createEntry(listId, "A", "", guardians("", "a@test.com"), Map.of(), "");
        service.createEntry(listId, "B", "", guardians("", "b@test.com"), Map.of(), "");
        assertEquals(2, service.countEntries(listId));
    }

    @Test
    void findByStation() {
        var lists = service.findByStation(station.id());
        assertNotNull(lists);
        assertTrue(lists.stream().anyMatch(l -> l.id() == listId));
    }

    @Test
    void updateVisibleFields() {
        var updated = service.updateVisibleFields(listId, "[\"name\",\"age\"]");
        assertTrue(updated.isPresent());
    }

    @Test
    void deleteInvite() {
        var invite = service.createInvite(listId, 5, null);
        service.deleteInvite(invite.id());
        assertTrue(service.findInviteByCode(invite.code()).isEmpty());
    }

    @Test
    void updateEntry() {
        var entry =
                service.createEntry(listId, "Old", "Name", guardians("Parent", "old@test.com"), Map.of(), "old notes");
        service.updateEntry(entry.id(), "New", "Name", guardians("NewParent", "new@test.com"), "new notes", null);
        var found = service.findEntryById(entry.id()).orElseThrow();
        assertEquals("New", found.firstname());
        assertEquals("new@test.com", found.email());
    }

    @Test
    void updateEntryWithFieldValues() {
        var field = service.createField(
                listId, "Score", FieldType.NUMBER, WaitingListFieldConfig.parse("{}"), 0, false, true);
        var entry = service.createEntry(
                listId, "A", "B", guardians("", "e@test.com"), Map.of(field.id(), IntNode.valueOf(5)), "");
        service.updateEntry(
                entry.id(), "A", "B", guardians("", "e@test.com"), "", Map.of(field.id(), IntNode.valueOf(10)));
        var values = service.findEntryValues(entry.id());
        assertTrue(values.stream().anyMatch(v -> IntNode.valueOf(10).equals(v.value())));
    }

    @Test
    void updateCreatedAt() {
        var entry = service.createEntry(listId, "X", "", guardians("", "x@test.com"), Map.of(), "");
        var newCreatedAt = Instant.parse("2020-01-01T00:00:00Z");
        service.updateCreatedAt(entry.id(), newCreatedAt);
        var found = service.findEntryById(entry.id()).orElseThrow();
        assertNotNull(found.createdAt());
    }

    @Test
    void deleteEntry() {
        var entry = service.createEntry(listId, "ToDelete", "", guardians("", "del@test.com"), Map.of(), "");
        service.deleteEntry(entry.id());
        assertTrue(service.findEntryById(entry.id()).isEmpty());
    }

    @Test
    void findEntriesByList() {
        service.createEntry(listId, "E1", "", guardians("", "e1@test.com"), Map.of(), "");
        var entries = service.findEntriesByList(listId);
        assertFalse(entries.isEmpty());
    }

    @Test
    void findEntriesByStatus() {
        service.createEntry(listId, "StatusTest", "", guardians("", "st@test.com"), Map.of(), "");
        var waiting = service.findEntriesByStatus(listId, WaitingListEntryStatus.WAITING);
        assertFalse(waiting.isEmpty());
    }

    @Test
    void inviteEntryLifecycle() {
        var list =
                service.create(station.id(), "Invite Lifecycle", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(), "InviteeFirst", "InviteeLast", guardians("Parent", "invite@test.com"), Map.of(), "");

        var invited = invite(entry.id());
        assertEquals(WaitingListEntryStatus.INVITED, invited.status());
        assertNull(invited.memberId(), "an invitation must not put anybody on the station");

        var testing = service.moveToTesting(invited.id(), "");
        assertEquals(WaitingListEntryStatus.TESTING, testing.status());
        assertNotNull(testing.memberId(), "moving to testing is where the member appears");

        var joined = service.moveToJoined(testing.id());
        assertEquals(WaitingListEntryStatus.JOINED, joined.status());
    }

    /**
     * The parent who answers for a child is a member like any other, and joins the same way.
     *
     * <p>The waiting list used to write the account and a random password itself, so no setup mail
     * ever went out and the parent could not sign in at all.
     */
    @Test
    void aGuardianJoiningIsInvitedAndCarriesNoPassword() {
        var list =
                service.create(station.id(), "Guardian Invite", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(), "Kind", "Mustermann", guardians("Mutter", "mutter@test.com"), Map.of(), "");
        var joined = service.moveToJoined(
                service.moveToTesting(invite(entry.id()).id(), "").id());

        var managers = stationMemberRepo.findManagers(joined.memberId());
        assertEquals(1, managers.size(), "the child has exactly one guardian");
        var guardian = managers.getFirst();
        assertEquals(StationUserType.GUARDIAN, guardian.userType());
        assertTrue(
                accountRepo.findCredential(guardian.accountId()).isEmpty(),
                "the waiting list must not set a password nobody knows");
        verify(authService).sendPasswordSetup(guardian.accountId());
    }

    /**
     * A parent who gave no address still answers for their child.
     *
     * <p>They used to be skipped outright, which left the child on the list with nobody linked to
     * them. Nowhere to write to is a reason not to write, not a reason not to exist.
     */
    @Test
    void aGuardianWithoutAnAddressIsStillLinkedToTheChild() {
        var list =
                service.create(station.id(), "Guardian Silent", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Ohnemail", guardians("Vater", ""), Map.of(), "");
        var joined = service.moveToJoined(
                service.moveToTesting(invite(entry.id()).id(), "").id());

        var managers = stationMemberRepo.findManagers(joined.memberId());
        assertEquals(1, managers.size(), "the child still has a guardian");
        assertEquals(StationUserType.GUARDIAN, managers.getFirst().userType());
    }

    /**
     * The family is there for the trial, not only once the child has joined, so they can sign in
     * and look around while the station is still deciding. Nobody is created by the invitation.
     */
    @Test
    void guardiansArriveWithTheTrialAndNotWithTheInvitation() {
        var list = service.create(station.id(), "Trial Family", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(),
                "Kind",
                "Probe",
                guardians("Mutter", "probe-" + UUID.randomUUID() + "@test.com"),
                Map.of(),
                "");

        invite(entry.id());
        assertTrue(
                waitingListRepo.findGuardiansByEntry(entry.id()).stream().allMatch(g -> g.memberId() == null),
                "an invitation takes nobody on");

        var testing = service.moveToTesting(entry.id(), "");
        var managers = stationMemberRepo.findManagers(testing.memberId());
        assertEquals(1, managers.size(), "the guardian is there for the trial");
        assertEquals(StationUserType.GUARDIAN, managers.getFirst().userType());
        assertEquals(
                managers.getFirst().id(),
                waitingListRepo.findGuardiansByEntry(entry.id()).getFirst().memberId(),
                "the guardian row remembers whom it became");
    }

    /** Joining after a trial that already took the guardians on takes nobody on a second time. */
    @Test
    void joiningAfterTheTrialTakesNoGuardianOnTwice() {
        var list = service.create(station.id(), "Trial Twice", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Zweimal", guardians("Vater", ""), Map.of(), "");
        invite(entry.id());
        var testing = service.moveToTesting(entry.id(), "");
        var guardian = stationMemberRepo.findManagers(testing.memberId()).getFirst();

        var joined = service.moveToJoined(testing.id());

        var managers = stationMemberRepo.findManagers(joined.memberId());
        assertEquals(1, managers.size(), "still exactly one guardian, even without an address to tell them apart");
        assertEquals(guardian.id(), managers.getFirst().id());
    }

    /**
     * An entry that went into testing before guardians arrived with the trial still gets them when
     * it joins.
     */
    @Test
    void anOlderTrialGetsItsGuardiansWhenItJoins() {
        var list = service.create(station.id(), "Trial Older", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Aelter", guardians("Oma", ""), Map.of(), "");
        invite(entry.id());
        var testing = service.moveToTesting(entry.id(), "");
        var guardian = stationMemberRepo.findManagers(testing.memberId()).getFirst();
        stationMemberRepo.delete(guardian.id());

        var joined = service.moveToJoined(testing.id());

        assertEquals(1, stationMemberRepo.findManagers(joined.memberId()).size(), "the guardian is taken on at join");
    }

    /**
     * Ending a trial from the family's side withdraws the entry and lets go of the guardian the
     * trial took on, but only one who is at the station for this child alone.
     */
    @Test
    void endingATrialLetsGoOfAGuardianWhoAnsweredForThisChildAlone() {
        var list = service.create(station.id(), "Trial End", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(),
                "Kind",
                "Ende",
                guardians("Mutter", "ende-" + UUID.randomUUID() + "@test.com"),
                Map.of(),
                "");
        invite(entry.id());
        var testing = service.moveToTesting(entry.id(), "");
        var child = stationMemberRepo.findById(testing.memberId()).orElseThrow();
        var guardian = stationMemberRepo.findManagers(testing.memberId()).getFirst();
        clearInvocations(emailService);

        service.endTrial(station.id(), entry.id(), List.of(guardian.id(), testing.memberId()));

        assertTrue(service.findEntryById(entry.id()).isEmpty(), "the entry is gone");
        verify(emailService, never()).sendWaitlistRemovedEmail(any(), any(), any(), any(), any(), any(), anyBoolean());
        assertTrue(stationMemberRepo.findById(testing.memberId()).isEmpty(), "the trial member is gone");
        assertTrue(accountRepo.findById(child.accountId()).isEmpty(), "and so is the child's account");
        assertTrue(stationMemberRepo.findById(guardian.id()).isEmpty(), "the guardian answered for nobody else");
        assertTrue(
                accountRepo.findById(guardian.accountId()).isEmpty(),
                "the guardian's account had no other membership, so it goes too");
    }

    /** A guardian whose account is a member at another station keeps it, and only leaves this one. */
    @Test
    void endingATrialKeepsAGuardianAccountThatBelongsElsewhere() {
        var list = service.create(station.id(), "Trial Away", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(),
                "Kind",
                "Woanders",
                guardians("Mutter", "woanders-" + UUID.randomUUID() + "@test.com"),
                Map.of(),
                "");
        invite(entry.id());
        var testing = service.moveToTesting(entry.id(), "");
        var guardian = stationMemberRepo.findManagers(testing.memberId()).getFirst();
        var elsewhere = stationRepo.create("Elsewhere " + UUID.randomUUID());
        stationMemberRepo.create(elsewhere.id(), guardian.accountId());

        service.endTrial(station.id(), entry.id(), List.of(guardian.id(), testing.memberId()));

        assertTrue(stationMemberRepo.findById(guardian.id()).isEmpty(), "the membership here goes");
        assertTrue(accountRepo.findById(guardian.accountId()).isPresent(), "the account is still a member elsewhere");
        assertEquals(
                1, stationMemberRepo.findAllByAccountId(guardian.accountId()).size());
    }

    /** A guardian who looks after another child as well stays at the station. */
    @Test
    void endingATrialKeepsAGuardianWhoLooksAfterAnotherChild() {
        var list = service.create(station.id(), "Trial Sibling", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Geschwister", guardians("Vater", ""), Map.of(), "");
        invite(entry.id());
        var testing = service.moveToTesting(entry.id(), "");
        var guardian = stationMemberRepo.findManagers(testing.memberId()).getFirst();
        var sibling = stationMemberRepo.create(
                station.id(),
                accountRepo.create(null, "Bruder", "Geschwister", station.id()).id());
        stationMemberRepo.addManager(guardian.id(), sibling.id());

        service.endTrial(station.id(), entry.id(), List.of(guardian.id(), testing.memberId(), sibling.id()));

        assertTrue(stationMemberRepo.findById(guardian.id()).isPresent(), "the sibling still has their guardian");
        assertTrue(accountRepo.findById(guardian.accountId()).isPresent(), "and the guardian their account");
    }

    /** Somebody who does not look after the trial member cannot end the trial. */
    @Test
    void aTrialIsNotEndedBySomebodyElse() {
        var list = service.create(station.id(), "Trial Other", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Fremd", guardians("Mutter", ""), Map.of(), "");
        invite(entry.id());
        service.moveToTesting(entry.id(), "");

        var refused =
                assertThrows(RefusalResponse.class, () -> service.endTrial(station.id(), entry.id(), List.of(-1)));

        assertEquals(WaitingListRefusal.TRIAL_NOT_YOURS_TO_END, refused.refusal());
        assertTrue(service.findEntryById(entry.id()).isPresent(), "nothing was changed");

        var guardian = stationMemberRepo
                .findManagers(service.findEntryById(entry.id()).orElseThrow().memberId())
                .getFirst();
        var elsewhere = assertThrows(
                RefusalResponse.class,
                () -> service.endTrial(-1, entry.id(), List.of(guardian.id())),
                "not from another station, even by somebody who looks after the child");
        assertEquals(WaitingListRefusal.TRIAL_NOT_YOURS_TO_END, elsewhere.refusal());
    }

    /** A trial that has already ended cannot be ended again. */
    @Test
    void aTrialThatIsNotRunningIsNotEnded() {
        var list = service.create(station.id(), "Trial Over", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Vorbei", guardians("Mutter", ""), Map.of(), "");
        invite(entry.id());
        var joined = service.moveToJoined(service.moveToTesting(entry.id(), "").id());

        var refused = assertThrows(
                RefusalResponse.class, () -> service.endTrial(station.id(), entry.id(), List.of(joined.memberId())));

        assertEquals(WaitingListRefusal.TRIAL_NO_LONGER_RUNNING, refused.refusal());
    }

    /** The station sees the guardians' addresses before an invitation goes out, and nobody on a quiet list. */
    @Test
    void theRecipientsOfAnInvitationAreNamedBeforeItIsSent() {
        var writing = service.create(station.id(), "Writes", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                writing.id(), "Kind", "Empfang", guardians("Mutter", "empfang@test.com"), Map.of(), "");

        var recipients = service.invitationRecipients(entry.id());
        assertTrue(recipients.sendsMail());
        assertEquals(List.of("empfang@test.com"), recipients.addresses());

        var quiet = service.create(station.id(), "Quiet", "", null, 180, null, null, 5, false, false, null, null);
        var silent =
                service.createEntry(quiet.id(), "Kind", "Still", guardians("Mutter", "still@test.com"), Map.of(), "");
        var none = service.invitationRecipients(silent.id());
        assertFalse(none.sendsMail(), "a list that sends no mail writes to nobody");
        assertTrue(none.addresses().isEmpty());
    }

    /** The family sees the trial with its visits and the threshold the station looks for. */
    @Test
    void theFamilySeesTheTrialTheyAreIn() {
        var list = service.create(station.id(), "Trial Seen", "", null, 180, null, null, 4, false, true, null, null);
        var entry = service.createEntry(list.id(), "Kind", "Gesehen", guardians("Mutter", ""), Map.of(), "");
        invite(entry.id());
        var testing = service.moveToTesting(entry.id(), "");
        var guardian = stationMemberRepo.findManagers(testing.memberId()).getFirst();

        var trials = service.trialsOf(List.of(guardian.id(), testing.memberId()));

        assertEquals(1, trials.size());
        assertEquals("Kind Gesehen", trials.getFirst().name());
        assertEquals("Trial Seen", trials.getFirst().listName());
        assertEquals(0, trials.getFirst().visits());
        assertEquals(4, trials.getFirst().attendanceThreshold());
    }

    /** A personal note travels with the invitation and goes when the invitation is taken back. */
    @Test
    void thePersonalNoteGoesWithItsInvitation() {
        var event = appointment("Probedienst Notiz");
        var entry = service.createEntry(listId, "Kind", "Notiz", guardians("Mutter", "notiz@test.com"), Map.of(), "");

        var invited = service.inviteEntry(
                entry.id(),
                new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), null, "Bring Sportschuhe mit"));
        assertEquals("Bring Sportschuhe mit", invited.invitation().message());

        var back = service.returnToWaiting(entry.id());
        assertNull(back.invitation(), "the note goes with the invitation it was written into");
    }

    /**
     * The invitation names one occurrence: an appointment and the date of it, because a weekly
     * Dienst without a date would mean every Tuesday there has ever been.
     */
    @Test
    void anInvitationCarriesTheAppointmentItIsAbout() {
        var event = appointment("Schnupperdienst");
        var entry = service.createEntry(listId, "Neu", "Gast", guardians("", "gast@test.com"), Map.of(), "");

        var invited = service.inviteEntry(
                entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), LocalTime.of(17, 45)));

        assertEquals(WaitingListEntryStatus.INVITED, invited.status());
        assertNotNull(invited.invitation());
        var offered = invited.invitation().options().getFirst();
        assertEquals(event.id(), offered.eventId());
        assertEquals(LocalDate.of(2099, 5, 12), offered.date());
        assertEquals(LocalTime.of(17, 45), offered.arrivalTime());
        assertEquals(1, invited.invitationRound(), "an invitation starts a round its answer has to name");
    }

    /** Nobody is signed up from an invitation: they have not joined anything yet. */
    @Test
    void anInvitationSignsNobodyUpForTheAppointment() {
        var event = appointment("Kein Platz");
        var entry = service.createEntry(listId, "Neu", "Gast", guardians("", "gast2@test.com"), Map.of(), "");

        service.inviteEntry(entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), null));

        assertTrue(
                eventRegistrationRepo
                        .findByEventAndDate(event.id(), LocalDate.of(2099, 5, 12))
                        .isEmpty(),
                "an invitation is a message, not a place on the attendee list");
    }

    @Test
    void anInvitationMayNameNoAppointmentAtAll() {
        var entry = service.createEntry(listId, "Neu", "Ohne", guardians("", "ohne@test.com"), Map.of(), "");

        var invited = invite(entry.id());

        assertEquals(WaitingListEntryStatus.INVITED, invited.status());
        assertNull(invited.invitation());
    }

    /**
     * The way back, which is what a station takes when the answer was that the date does not suit.
     * The invitation goes with it, so an old mail can never answer the one that replaced it.
     */
    @Test
    void anInvitedEntryGoesBackToWaitingWithoutItsInvitation() {
        var event = appointment("Passt nicht");
        var entry = service.createEntry(listId, "Neu", "Zurueck", guardians("", "zurueck@test.com"), Map.of(), "");
        var invited =
                service.inviteEntry(entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), null));

        var back = service.returnToWaiting(invited.id());

        assertEquals(WaitingListEntryStatus.WAITING, back.status());
        assertNull(back.invitation(), "the invitation it carried is no longer current");
    }

    @Test
    void onlyAnInvitedEntryGoesBackToWaiting() {
        var entry = service.createEntry(listId, "Neu", "Wartend", guardians("", "wartend@test.com"), Map.of(), "");
        assertThrows(IllegalStateException.class, () -> service.returnToWaiting(entry.id()));
    }

    @Test
    void returnToWaitingNeedsAnEntry() {
        assertThrows(IllegalArgumentException.class, () -> service.returnToWaiting(-1));
    }

    /** The station knows to expect them, and the answer sits where somebody will see it. */
    @Test
    void anInvitationIsAnsweredWithoutSigningIn() {
        var event = appointment("Antwort");
        var entry = service.createEntry(listId, "Neu", "Ja", guardians("", "ja@test.com"), Map.of(), "");
        var invited =
                service.inviteEntry(entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), null));

        var answered = service.answerInvitation(
                invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, null, "  Bis dann  ");

        assertNotNull(answered.answer());
        assertEquals(WaitingListAnswer.COMING, answered.answer().answer());
        assertEquals("Bis dann", answered.answer().note());
        assertNotNull(answered.answer().answeredAt());
        assertEquals(0, answered.answer().position(), "the only date offered is the one picked");
    }

    private static WaitingListEntry inviteToTwoDates(int entryId, StationEvent event) {
        return service.inviteEntry(
                entryId,
                new WaitingListInvitation(
                        "",
                        List.of(
                                new WaitingListInvitation.OfferedDate(0, event.id(), LocalDate.of(2099, 5, 12), null),
                                new WaitingListInvitation.OfferedDate(
                                        1, event.id(), LocalDate.of(2099, 5, 19), null))));
    }

    @Test
    void comingToOneOfSeveralDatesNamesTheOnePicked() {
        var event = appointment("Wahl");
        var entry = service.createEntry(listId, "Neu", "Wahl", guardians("", "wahl@test.com"), Map.of(), "");
        var invited = inviteToTwoDates(entry.id(), event);

        var answered = service.answerInvitation(
                invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, 1, null);

        assertEquals(1, answered.answer().position());
        assertEquals(2, answered.invitation().options().size(), "the other date stays on the invitation");
    }

    @Test
    void comingToSeveralDatesWithoutPickingOneIsRefused() {
        var event = appointment("Ohne Wahl");
        var entry = service.createEntry(listId, "Neu", "Unklar", guardians("", "unklar@test.com"), Map.of(), "");
        var invited = inviteToTwoDates(entry.id(), event);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.answerInvitation(
                        invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, null, null));
        assertEquals(WaitingListRefusal.WAITING_LIST_ANSWER_NEEDS_A_DATE, refused.refusal());
    }

    /**
     * A date whose appointment has already begun can no longer be the one somebody comes to; with a
     * single date still ahead, coming without naming one picks that one.
     */
    @Test
    void comingToADateThatHasBegunIsRefused() {
        var event = appointment("Vorbei");
        var entry = service.createEntry(listId, "Neu", "Vorbei", guardians("", "vorbei@test.com"), Map.of(), "");
        var invited = invitedEarlier(
                entry.id(),
                new WaitingListInvitation(
                        "",
                        List.of(
                                new WaitingListInvitation.OfferedDate(0, event.id(), LocalDate.of(2020, 5, 12), null),
                                new WaitingListInvitation.OfferedDate(
                                        1, event.id(), LocalDate.of(2099, 5, 19), null))));

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.answerInvitation(
                        invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, 0, null));
        assertEquals(WaitingListRefusal.WAITING_LIST_ANSWER_DATE_PASSED, refused.refusal());

        var answered = service.answerInvitation(
                invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, null, null);
        assertEquals(1, answered.answer().position(), "the one date still ahead is the one picked");
    }

    @Test
    void comingToADateNotOfferedIsRefused() {
        var event = appointment("Falsche Wahl");
        var entry = service.createEntry(listId, "Neu", "Falsch", guardians("", "falsch@test.com"), Map.of(), "");
        var invited = inviteToTwoDates(entry.id(), event);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.answerInvitation(
                        invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, 2, null));
        assertEquals(WaitingListRefusal.WAITING_LIST_ANSWER_DATE_NOT_OFFERED, refused.refusal());
    }

    /** None of these suit picks nothing, whatever the page sent along. */
    @Test
    void noDateSuitsPicksNoDate() {
        var event = appointment("Keiner passt");
        var entry = service.createEntry(listId, "Neu", "Keiner", guardians("", "keiner@test.com"), Map.of(), "");
        var invited = inviteToTwoDates(entry.id(), event);

        var answered = service.answerInvitation(
                invited.accessToken(),
                invited.invitationRound(),
                WaitingListAnswer.DATE_DOES_NOT_SUIT,
                1,
                "Nur Freitags");

        assertNull(answered.answer().position());
        assertEquals("Nur Freitags", answered.answer().note());
    }

    /**
     * A refusal is recorded and nothing more. Withdrawing would move the entry into the closed
     * section, which is precisely where the manager is not looking.
     */
    @Test
    void arefusalLeavesTheEntryWhereTheManagerIsLooking() {
        var entry = service.createEntry(listId, "Neu", "Nein", guardians("", "nein@test.com"), Map.of(), "");
        var invited = invite(entry.id());

        var answered = service.answerInvitation(
                invited.accessToken(), invited.invitationRound(), WaitingListAnswer.NOT_INTERESTED, null, null);

        assertEquals(WaitingListEntryStatus.INVITED, answered.status());
        assertEquals(WaitingListAnswer.NOT_INTERESTED, answered.answer().answer());
        assertEquals("", answered.answer().note());
    }

    /** A page opened before the invitation was replaced cannot answer the one that replaced it. */
    @Test
    void anAnswerToAReplacedInvitationIsRefused() {
        var first = appointment("Erster");
        var second = appointment("Zweiter");
        var entry = service.createEntry(listId, "Neu", "Alt", guardians("", "alt@test.com"), Map.of(), "");
        var firstInvitation =
                service.inviteEntry(entry.id(), new WaitingListInvitation(first.id(), LocalDate.of(2099, 5, 12), null));
        service.returnToWaiting(entry.id());
        var invited = service.inviteEntry(
                entry.id(), new WaitingListInvitation(second.id(), LocalDate.of(2099, 5, 19), null));

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.answerInvitation(
                        invited.accessToken(),
                        firstInvitation.invitationRound(),
                        WaitingListAnswer.COMING,
                        null,
                        null));
        assertEquals(WaitingListRefusal.WAITING_LIST_INVITATION_ANSWER_FOR_ANOTHER, refused.refusal());
        assertEquals(firstInvitation.invitationRound() + 1, invited.invitationRound());
    }

    @Test
    void anEntryThatHasMovedOnCanNoLongerBeAnswered() {
        var entry = service.createEntry(listId, "Neu", "Weiter", guardians("", "weiter@test.com"), Map.of(), "");
        var testing = service.moveToTesting(invite(entry.id()).id(), "");

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.answerInvitation(
                        testing.accessToken(), testing.invitationRound(), WaitingListAnswer.COMING, null, null));
        assertEquals(WaitingListRefusal.WAITING_LIST_INVITATION_NO_LONGER_OPEN, refused.refusal());
    }

    @Test
    void answeringNeedsATokenThatNamesAnEntry() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.answerInvitation("nothing", 0, WaitingListAnswer.COMING, null, null));
    }

    /** Other dates replace the invitation in one step: the entry stays invited and the old answer goes. */
    @Test
    void otherDatesReplaceTheInvitationWithoutLeavingIt() {
        var first = appointment("Erste Wahl");
        var second = appointment("Zweite Wahl");
        var entry = service.createEntry(listId, "Neu", "Andere", guardians("", "andere@test.com"), Map.of(), "");
        var invited =
                service.inviteEntry(entry.id(), new WaitingListInvitation(first.id(), LocalDate.of(2099, 5, 12), null));
        service.answerInvitation(
                invited.accessToken(),
                invited.invitationRound(),
                WaitingListAnswer.DATE_DOES_NOT_SUIT,
                null,
                "Dienstags nie");

        var reoffered = service.reofferEntry(
                entry.id(),
                new WaitingListInvitation(second.id(), LocalDate.of(2099, 5, 15), null, "Wie wäre Freitag?"));

        assertEquals(WaitingListEntryStatus.INVITED, reoffered.status());
        assertNull(reoffered.answer(), "the answer belonged to the dates that were replaced");
        assertEquals(invited.invitationRound() + 1, reoffered.invitationRound());
        assertEquals(second.id(), reoffered.invitation().options().getFirst().eventId());
        assertEquals("Wie wäre Freitag?", reoffered.invitation().message());
        verify(emailService)
                .sendWaitlistOtherDatesEmail(
                        eq("andere@test.com"), anyString(), anyString(), anyString(), anyString(), any(), any());
    }

    @Test
    void onlyAnInvitedEntryIsOfferedOtherDates() {
        var event = appointment("Zu früh");
        var entry = service.createEntry(listId, "Neu", "Wartend", guardians("", "wartend@test.com"), Map.of(), "");

        assertThrows(
                IllegalStateException.class,
                () -> service.reofferEntry(
                        entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 15), null)));
    }

    /** Starting the trial notifies the family, with what the station wrote, and the page keeps it. */
    @Test
    void theTrialBeginsWithAMessageToTheFamily() {
        var entry = service.createEntry(listId, "Neu", "Probe", guardians("", "probebeginn@test.com"), Map.of(), "");

        var testing = service.moveToTesting(invite(entry.id()).id(), "  Bis Dienstag!  ");

        assertEquals("Bis Dienstag!", testing.trialMessage());
        verify(emailService)
                .sendWaitlistTrialStartedEmail(
                        eq("probebeginn@test.com"),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(),
                        anyString(),
                        eq("Bis Dienstag!"));
    }

    /** Taken off the list by the station, the family hears it, at the addresses the entry had. */
    @Test
    void aWithdrawalByTheStationTellsTheFamily() {
        var entry = service.createEntry(listId, "Neu", "Weg", guardians("Erika", "weg@test.com"), Map.of(), "");
        invite(entry.id());

        service.withdrawByStation(entry.id(), "Leider ist kein Platz frei.");

        assertTrue(service.findEntryById(entry.id()).isEmpty(), "the entry is gone");
        verify(emailService)
                .sendWaitlistRemovedEmail(
                        eq("weg@test.com"),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(),
                        eq("Leider ist kein Platz frei."),
                        eq(false));
    }

    @Test
    void aWithdrawalDuringTheTrialSaysTheTrialEnded() {
        var entry = service.createEntry(listId, "Neu", "Ende", guardians("Erika", "probeende@test.com"), Map.of(), "");
        service.moveToTesting(invite(entry.id()).id(), "");

        service.withdrawByStation(entry.id(), "");

        verify(emailService)
                .sendWaitlistRemovedEmail(
                        eq("probeende@test.com"), anyString(), anyString(), anyString(), any(), eq(""), eq(true));
    }

    @Test
    void aListThatWritesToNobodyWithdrawsInSilence() {
        var quiet = service.create(station.id(), "Still", "", null, 180, null, null, 5, false, false, null, null);
        var entry = service.createEntry(quiet.id(), "Neu", "Still", guardians("", "still@test.com"), Map.of(), "");

        service.withdrawByStation(entry.id(), "Tschüss");

        verify(emailService, never())
                .sendWaitlistRemovedEmail(eq("still@test.com"), any(), any(), any(), any(), any(), anyBoolean());
    }

    /** A list that writes to nobody still keeps the trial message, for the entry's page to show. */
    @Test
    void aListThatWritesToNobodyKeepsTheTrialMessageAndSendsNothing() {
        var quiet = service.create(station.id(), "Still Probe", "", null, 180, null, null, 5, false, false, null, null);
        var entry = service.createEntry(quiet.id(), "Neu", "Leise", guardians("", "leise@test.com"), Map.of(), "");
        var event = appointment("Leiser Abend");
        service.inviteEntry(entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), null));
        service.reofferEntry(entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 19), null));

        var testing = service.moveToTesting(entry.id(), "Willkommen");

        assertEquals("Willkommen", testing.trialMessage());
        verify(emailService, never())
                .sendWaitlistOtherDatesEmail(eq("leise@test.com"), any(), any(), any(), any(), any(), any());
        verify(emailService, never())
                .sendWaitlistTrialStartedEmail(eq("leise@test.com"), any(), any(), any(), any(), any(), any(), any());
    }

    /** The trial mail names the date the family said they would come to. */
    @Test
    void theTrialMailNamesThePickedDate() {
        var event = appointment("Gewählter Abend");
        var entry = service.createEntry(listId, "Neu", "Gewählt", guardians("", "gewaehlt@test.com"), Map.of(), "");
        var invited = inviteToTwoDates(entry.id(), event);
        service.answerInvitation(invited.accessToken(), invited.invitationRound(), WaitingListAnswer.COMING, 1, null);

        service.moveToTesting(entry.id(), "");

        var appointment = ArgumentCaptor.forClass(String.class);
        verify(emailService)
                .sendWaitlistTrialStartedEmail(
                        eq("gewaehlt@test.com"),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(),
                        appointment.capture(),
                        anyString());
        assertTrue(appointment.getValue().startsWith("Gewählter Abend, "), appointment.getValue());
    }

    /** Other dates are refused once the trial has begun, and nothing is written to the family. */
    @Test
    void otherDatesAreRefusedOnceTheTrialHasBegun() {
        var event = appointment("Zu spät");
        var entry = service.createEntry(listId, "Neu", "Spät", guardians("", "spaet@test.com"), Map.of(), "");
        service.moveToTesting(invite(entry.id()).id(), "");

        assertThrows(
                IllegalStateException.class,
                () -> service.reofferEntry(
                        entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 19), null)));
        verify(emailService, never())
                .sendWaitlistOtherDatesEmail(eq("spaet@test.com"), any(), any(), any(), any(), any(), any());
    }

    /** A second invitation is a new question, so the answer to the first does not stand for it. */
    @Test
    void aNewInvitationClearsTheAnswerToTheOldOne() {
        var entry = service.createEntry(listId, "Neu", "Nochmal", guardians("", "nochmal@test.com"), Map.of(), "");
        var invited = invite(entry.id());
        service.answerInvitation(
                invited.accessToken(),
                invited.invitationRound(),
                WaitingListAnswer.DATE_DOES_NOT_SUIT,
                null,
                "Da kann ich nicht");

        var back = service.returnToWaiting(invited.id());
        assertNull(back.answer(), "going back to waiting takes the answer with the invitation");

        var event = appointment("Neuer Anlauf");
        var again =
                service.inviteEntry(back.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 19), null));
        assertNull(again.answer());
    }

    /**
     * The list shows a count against a threshold, and the sheets are what feed it. Nothing else
     * happens when the threshold is reached: joining stays the deliberate act it is.
     */
    @Test
    void turningUpDuringTheTrialPeriodRaisesTheCount() {
        var entry = service.createEntry(listId, "Neu", "Probe", guardians("", "probe@test.com"), Map.of(), "");
        var testing = service.moveToTesting(invite(entry.id()).id(), "");

        markPresent(testing.memberId(), "Erster Abend");
        markPresent(testing.memberId(), "Zweiter Abend");

        assertEquals(2, service.findEntryById(testing.id()).orElseThrow().attendanceCount());
    }

    /** Only a trial period counts. An entry that has already joined is not still being measured. */
    @Test
    void turningUpAfterJoiningCountsTowardsNothing() {
        var entry = service.createEntry(listId, "Neu", "Dabei", guardians("", "dabei@test.com"), Map.of(), "");
        var joined = service.moveToJoined(
                service.moveToTesting(invite(entry.id()).id(), "").id());

        markPresent(joined.memberId(), "Abend danach");

        assertEquals(0, service.findEntryById(joined.id()).orElseThrow().attendanceCount());
    }

    /**
     * Somebody in a trial period at two stations has an entry at each, and only the one that saw
     * them counts the date: a member belongs to one station.
     */
    @Test
    void aTrialAtTwoStationsCountsOnlyWhereTheDateWas() {
        var elsewhere = stationRepo.create("SecondTrialStation");
        var otherList =
                service.create(elsewhere.id(), "Zweite Liste", "", null, 180, null, null, 5, false, true, null, null);

        var here = service.moveToTesting(
                invite(service.createEntry(listId, "Neu", "Hier", guardians("", "hier@test.com"), Map.of(), "")
                                .id())
                        .id(),
                "");
        var there = service.moveToTesting(
                invite(service.createEntry(otherList.id(), "Neu", "Dort", guardians("", "dort@test.com"), Map.of(), "")
                                .id())
                        .id(),
                "");

        markPresent(here.memberId(), "Abend hier");

        assertEquals(1, service.findEntryById(here.id()).orElseThrow().attendanceCount());
        assertEquals(0, service.findEntryById(there.id()).orElseThrow().attendanceCount());
    }

    /** One date of the station's own sheet, with the member written down as having been there. */
    private static void markPresent(int memberId, String title) {
        var template = attendanceRepo.createTemplate(station.id(), title);
        var session = attendanceRepo.createSession(
                template.id(), Instant.now().plusSeconds(3600), Instant.now().plusSeconds(7200), null, title, null);
        attendanceRepo.createEntry(
                session.id(), memberId, AttendanceEntry.AttendanceStatus.PRESENT, AttendanceEntry.EntrySource.EXPECTED);
    }

    @Test
    void inviteEntryWrongStatusThrows() {
        var entry = service.createEntry(listId, "Wrong", "", guardians("", "wrong@test.com"), Map.of(), "");
        service.updateEntryStatus(entry.id(), WaitingListEntryStatus.JOINED);
        assertThrows(IllegalStateException.class, () -> invite(entry.id()));
    }

    @Test
    void moveToTestingWrongStatusThrows() {
        var entry = service.createEntry(listId, "Bad", "", guardians("", "bad@test.com"), Map.of(), "");
        assertThrows(IllegalStateException.class, () -> service.moveToTesting(entry.id(), ""));
    }

    @Test
    void moveToJoinedWrongStatusThrows() {
        var entry = service.createEntry(listId, "Bad2", "", guardians("", "bad2@test.com"), Map.of(), "");
        assertThrows(IllegalStateException.class, () -> service.moveToJoined(entry.id()));
    }

    @Test
    void withdrawEntry() {
        var list = service.create(station.id(), "Withdraw Test", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Withdrawer", "", guardians("", "wd@test.com"), Map.of(), "");
        service.withdrawEntry(entry.id());
        assertTrue(service.findEntryById(entry.id()).isEmpty());
    }

    @Test
    void withdrawJoinedEntryThrows() {
        var entry = service.createEntry(listId, "Joined", "", guardians("", "joined@test.com"), Map.of(), "");
        service.updateEntryStatus(entry.id(), WaitingListEntryStatus.JOINED);
        assertThrows(IllegalStateException.class, () -> service.withdrawEntry(entry.id()));
    }

    @Test
    void checkExpiredConfirmations() {
        var list = service.findById(listId).orElseThrow();
        assertDoesNotThrow(() -> service.checkExpiredConfirmations(list));
    }

    @Test
    void scoreEvaluationWithBlankFormula() {
        var entry = service.createEntry(listId, "Max", "", guardians("", "test@test.com"), Map.of(), "");
        var values = service.findEntryValues(entry.id());
        var fields = service.findFieldsByList(listId);
        assertEquals(0.0, service.evaluateScore(entry, values, fields, ""));
    }

    @Test
    void scoreEvaluationWithAgeFunction() {
        var dobField = service.createField(
                listId, "Geburtsdatum", FieldType.DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);
        var list = service.update(
                        listId, "AgeScored", "", "age([Geburtsdatum])", 180, null, null, 5, false, true, null, null)
                .orElseThrow();

        var entry = service.createEntry(
                listId,
                "Max",
                "",
                guardians("", "test@test.com"),
                Map.of(dobField.id(), StringNode.valueOf("2016-05-26")),
                "");

        var values = service.findEntryValues(entry.id());
        var fields = service.findFieldsByList(listId);
        double score = service.evaluateScore(entry, values, fields, list.scoringFormula());
        assertEquals(10.0, score);
    }

    @Test
    void scoreEvaluationWithWaitingTime() {
        var list = service.update(
                        listId, "WaitScored", "", "wartezeit_tage", 180, null, null, 5, false, true, null, null)
                .orElseThrow();

        var entry = service.createEntry(listId, "Max", "", guardians("", "test@test.com"), Map.of(), "");
        var values = service.findEntryValues(entry.id());
        var fields = service.findFieldsByList(listId);
        double score = service.evaluateScore(entry, values, fields, list.scoringFormula());
        assertEquals(0.0, score);
    }

    /**
     * Withdrawing somebody who was only invited. Nothing was built on the invitation, so the entry
     * is all there is to take away.
     */
    @Test
    void withdrawInvitedEntryRemovesTheEntryAlone() {
        var list =
                service.create(station.id(), "Withdraw Invited", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(), "InvToWithdraw", "Last", guardians("Parent", "invwd@test.com"), Map.of(), "");
        var invited = invite(entry.id());
        assertNull(invited.memberId());
        service.withdrawEntry(invited.id());
        assertTrue(service.findEntryById(invited.id()).isEmpty());
    }

    /**
     * Withdrawing somebody who had already turned up. From the trial period on there is a member,
     * and it goes with the entry, together with the account nothing else points at.
     */
    @Test
    void withdrawTestingEntryDeletesTheMemberAndItsAccount() {
        var list =
                service.create(station.id(), "Withdraw Testing", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(), "TestToWithdraw", "Last", guardians("Parent", "testwd@test.com"), Map.of(), "");
        var testing = service.moveToTesting(invite(entry.id()).id(), "");
        int memberId = testing.memberId();
        int accountId = stationMemberRepo.findById(memberId).orElseThrow().accountId();

        service.withdrawEntry(testing.id());

        assertTrue(service.findEntryById(testing.id()).isEmpty());
        assertTrue(stationMemberRepo.findById(memberId).isEmpty());
        assertTrue(accountRepo.findById(accountId).isEmpty());
    }

    /**
     * A member withdrawn in the trial period leaves the way every deleted member does: a sealed document
     * about them stays, under their name, rather than the withdrawal being refused by the lock or the
     * document being left naming nobody.
     */
    @Test
    void withdrawTestingEntryKeepsASealedDocumentUnderTheName() {
        var list =
                service.create(station.id(), "Withdraw Sealed", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(), "SealedWithdraw", "Last", guardians("Parent", "sealedwd@test.com"), Map.of(), "");
        var testing = service.moveToTesting(invite(entry.id()).id(), "");
        int memberId = testing.memberId();
        var document = memberDocumentRepo.create(
                station.id(),
                "Einverständnis",
                "e.pdf",
                "application/pdf",
                1,
                false,
                true,
                Uploader.nobody(),
                List.of(memberId));
        memberDocumentRepo.seal(document.id());

        service.withdrawEntry(testing.id());

        assertTrue(stationMemberRepo.findById(memberId).isEmpty());
        assertTrue(memberDocumentRepo.findById(document.id()).isPresent());
        assertEquals(1, memberDocumentRepo.departedOf(document.id()).size());
    }

    @Test
    void findGuardiansByEntry() {
        var entry = service.createEntry(
                listId,
                "GuardianTest",
                "Last",
                List.of(
                        new GuardianInput("Parent1", "", "p1@test.com", "123"),
                        new GuardianInput("Parent2", "", "p2@test.com", "")),
                Map.of(),
                "");
        var guardians = service.findGuardiansByEntry(entry.id());
        assertEquals(2, guardians.size());
        assertTrue(guardians.stream().anyMatch(g -> g.email().equals("p1@test.com")));
        assertTrue(guardians.stream().anyMatch(g -> g.email().equals("p2@test.com")));
    }

    @Test
    void findGuardiansByList() {
        service.createEntry(
                listId, "ListGuardian1", "", List.of(new GuardianInput("G1", "", "lg1@test.com", "")), Map.of(), "");
        service.createEntry(
                listId, "ListGuardian2", "", List.of(new GuardianInput("G2", "", "lg2@test.com", "")), Map.of(), "");
        var guardians = service.findGuardiansByList(listId);
        assertTrue(guardians.size() >= 2);
    }

    @Test
    void registerViaInvalidInviteCodeThrows() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.registerViaInvite(
                        "nonexistent-code", "A", "", guardians("", "a@test.com"), Map.of(), null, TEST_CONSENT));
    }

    @Test
    void removeByTokenNonExistent() {
        assertDoesNotThrow(() -> service.removeByToken("no-such-token"));
    }

    @Test
    void confirmInterestNonExistent() {
        assertDoesNotThrow(() -> service.confirmInterest("no-such-token"));
    }

    @Test
    void registerViaExpiredInviteThrows() {
        var invite = service.createInvite(listId, 1, Instant.now().minusSeconds(3600));
        assertThrows(
                IllegalStateException.class,
                () -> service.registerViaInvite(
                        invite.code(), "A", "", guardians("", "a@test.com"), Map.of(), null, TEST_CONSENT));
    }

    /**
     * The whole way through a list that has both a testing group and a join group. The testing
     * group is reached when the trial period starts, not when the invitation goes out. Both groups
     * are bound to the type the entry has when it reaches them, so the join group is only reached
     * because the entry becomes a member first.
     */
    @Test
    void groupsFollowTheEntryThroughTheTrialPeriod() {
        var testingGroup = memberGroupRepo.create(station.id(), "WL Testing Group");
        var joinGroup = memberGroupRepo.create(station.id(), "WL Join Group");
        memberGroupRepo.replaceUserTypes(testingGroup.id(), List.of(StationUserType.TRIAL));
        memberGroupRepo.replaceUserTypes(joinGroup.id(), List.of(StationUserType.MEMBER));
        var list = service.create(
                station.id(),
                "GroupTest " + UUID.randomUUID(),
                "",
                null,
                180,
                testingGroup.id(),
                joinGroup.id(),
                5,
                false,
                true,
                null,
                null);
        var entry = service.createEntry(
                list.id(), "InviteeFirst2", "InviteeLast2", guardians("Parent", "inv2@test.com"), Map.of(), "");

        var invited = invite(entry.id());
        assertEquals(WaitingListEntryStatus.INVITED, invited.status());
        assertNull(invited.memberId());
        assertTrue(
                memberGroupRepo.findMembers(testingGroup.id()).isEmpty(),
                "without a member the testing group stays empty");

        var testing = service.moveToTesting(invited.id(), "");
        assertEquals(WaitingListEntryStatus.TESTING, testing.status());
        assertEquals(
                StationUserType.TRIAL,
                stationMemberRepo.findById(testing.memberId()).orElseThrow().userType());
        assertEquals(
                List.of(testing.memberId()),
                memberGroupRepo.findMembers(testingGroup.id()).stream()
                        .map(StationMember::id)
                        .toList());

        var trialOnly = memberGroupRepo.create(station.id(), "WL Trial Only");
        memberGroupRepo.replaceUserTypes(trialOnly.id(), List.of(StationUserType.TRIAL));
        memberGroupRepo.addMember(trialOnly.id(), testing.memberId());

        var joined = service.moveToJoined(testing.id());
        assertEquals(WaitingListEntryStatus.JOINED, joined.status());
        assertTrue(memberGroupRepo.findMembers(testingGroup.id()).isEmpty());
        assertTrue(memberGroupRepo.findMembers(trialOnly.id()).isEmpty());
        memberGroupRepo.delete(trialOnly.id());
        assertEquals(
                List.of(joined.memberId()),
                memberGroupRepo.findMembers(joinGroup.id()).stream()
                        .map(StationMember::id)
                        .toList());

        memberGroupRepo.delete(testingGroup.id());
        memberGroupRepo.delete(joinGroup.id());
    }

    /**
     * A list whose groups would not take the people it puts in them is refused where it is saved,
     * rather than leaving them out of the group later.
     */
    @Test
    void aListIsRefusedGroupsThatDoNotTakeItsPeople() {
        var trainers = memberGroupRepo.create(station.id(), "WL Trainers " + UUID.randomUUID());
        memberGroupRepo.replaceUserTypes(trainers.id(), List.of(StationUserType.TEAM));
        var elsewhere = stationRepo.create("WL Elsewhere " + UUID.randomUUID());
        var foreign = memberGroupRepo.create(elsewhere.id(), "Fremd");

        assertEquals(
                WaitingListRefusal.WAITING_LIST_TESTING_GROUP_WRONG_USER_TYPE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.create(
                                        station.id(),
                                        "Refused",
                                        "",
                                        null,
                                        180,
                                        trainers.id(),
                                        null,
                                        5,
                                        false,
                                        true,
                                        null,
                                        null))
                        .refusal());
        assertEquals(
                WaitingListRefusal.WAITING_LIST_JOIN_GROUP_WRONG_USER_TYPE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.create(
                                        station.id(),
                                        "Refused",
                                        "",
                                        null,
                                        180,
                                        null,
                                        trainers.id(),
                                        5,
                                        false,
                                        true,
                                        null,
                                        null))
                        .refusal());
        var list = service.create(
                station.id(), "Allowed " + UUID.randomUUID(), "", null, 180, null, null, 5, false, true, null, null);
        assertEquals(
                WaitingListRefusal.WAITING_LIST_JOIN_GROUP_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.update(
                                        list.id(),
                                        "Refused",
                                        "",
                                        null,
                                        180,
                                        null,
                                        foreign.id(),
                                        5,
                                        false,
                                        true,
                                        null,
                                        null))
                        .refusal());
        assertEquals(
                WaitingListRefusal.WAITING_LIST_TESTING_GROUP_NOT_HERE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.update(
                                        list.id(),
                                        "Refused",
                                        "",
                                        null,
                                        180,
                                        foreign.id(),
                                        null,
                                        5,
                                        false,
                                        true,
                                        null,
                                        null))
                        .refusal());

        memberGroupRepo.delete(trainers.id());
        stationRepo.delete(elsewhere.id());
    }

    /** A group a rule fills cannot be a list's join or testing group, because the rule decides who is in it. */
    @Test
    void aListIsRefusedGroupsARuleFills() {
        var ruled = memberGroupRepo.create(station.id(), "WL Ruled " + UUID.randomUUID());
        memberRuleRepo.replace(station.id(), RuleOwner.group(ruled.id()), RuleNode.all());

        assertEquals(
                MemberRefusal.RULE_GROUP_NOT_HANDED_OUT,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.create(
                                        station.id(),
                                        "Refused",
                                        "",
                                        null,
                                        180,
                                        ruled.id(),
                                        null,
                                        5,
                                        false,
                                        true,
                                        null,
                                        null))
                        .refusal());
        assertEquals(
                MemberRefusal.RULE_GROUP_NOT_HANDED_OUT,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.create(
                                        station.id(),
                                        "Refused",
                                        "",
                                        null,
                                        180,
                                        null,
                                        ruled.id(),
                                        5,
                                        false,
                                        true,
                                        null,
                                        null))
                        .refusal());

        memberGroupRepo.delete(ruled.id());
    }

    private static WaitingListEntry inTrial(int listId, String name) {
        var entry = service.createEntry(listId, name, "Trial", guardians("Parent", name + "@test.com"), Map.of(), "");
        return service.moveToTesting(invite(entry.id()).id(), "");
    }

    private static UserSession manager() {
        var account = accountRepo.create("manager-" + UUID.randomUUID() + "@test.com", "List", "Manager", station.id());
        return signedIn(stationMemberRepo.create(station.id(), account.id()), StationPermission.WAITLIST_EDIT);
    }

    /**
     * The membership is created when the trial begins and dated that day. Joining dates it anew to the day of
     * joining, so the trial does not count as time in the station, and gives the list's join tag.
     */
    @Test
    void joiningDatesTheMembershipToThatDayAndGivesTheJoinTag() {
        var list = service.create(station.id(), "Join Tag", "", null, 180, null, null, 5, false, true, null, null);
        var tag = userTagRepo.create(station.id(), "WL Joined " + UUID.randomUUID());
        service.setJoinTag(list.id(), tag.id(), manager());
        var testing = inTrial(list.id(), "Tagged");
        stationMemberRepo.setJoinDate(testing.memberId(), LocalDate.of(2020, 1, 1));

        var joined = service.moveToJoined(testing.id());

        var today = LocalDate.now(
                StationFormat.timezoneOf(stationRepo.findById(station.id()).orElseThrow()));
        assertEquals(
                today,
                stationMemberRepo.findById(joined.memberId()).orElseThrow().joinDate());
        assertEquals(
                List.of(joined.memberId()),
                userTagRepo.findMembers(tag.id()).stream()
                        .map(StationMember::id)
                        .toList());
        userTagRepo.delete(tag.id());
    }

    /** A list cannot give a tag of another station, nor one a rule fills, and leaves a tag a rule took over since. */
    @Test
    void aJoinTagMustBeHereAndNotKeptByARule() {
        var list =
                service.create(station.id(), "Join Tag Refused", "", null, 180, null, null, 5, false, true, null, null);
        var elsewhere = stationRepo.create("WL Tag Elsewhere " + UUID.randomUUID());
        var foreign = userTagRepo.create(elsewhere.id(), "Foreign");
        var ruled = userTagRepo.create(station.id(), "WL Ruled Tag " + UUID.randomUUID());
        memberRuleRepo.replace(station.id(), RuleOwner.tag(ruled.id()), RuleNode.all());
        var by = manager();

        assertEquals(
                WaitingListRefusal.WAITING_LIST_JOIN_TAG_NOT_HERE,
                assertThrows(RefusalResponse.class, () -> service.setJoinTag(list.id(), foreign.id(), by))
                        .refusal());
        assertEquals(
                WaitingListRefusal.WAITING_LIST_JOIN_TAG_KEPT_BY_RULE,
                assertThrows(RefusalResponse.class, () -> service.setJoinTag(list.id(), ruled.id(), by))
                        .refusal());

        var later = userTagRepo.create(station.id(), "WL Later Ruled " + UUID.randomUUID());
        service.setJoinTag(list.id(), later.id(), by);
        memberRuleRepo.replace(station.id(), RuleOwner.tag(later.id()), RuleNode.none());
        var joined = service.moveToJoined(inTrial(list.id(), "Untagged").id());

        assertEquals(WaitingListEntryStatus.JOINED, joined.status());
        assertTrue(userTagRepo.findMembers(later.id()).isEmpty());
        userTagRepo.delete(later.id());
        userTagRepo.delete(ruled.id());
        stationRepo.delete(elsewhere.id());
    }

    /**
     * A list hands out its groups to everybody it takes in, so a manager may only set a testing or join group
     * whose permissions they hold, also where a rule moves its members on into such a group. A list set up by
     * somebody else stays editable while its groups stay as they are.
     */
    @Test
    void aListOnlyHandsOutGroupsGrantingWhatTheCallerHolds() {
        var granting = memberGroupRepo.create(station.id(), "WL Granting " + UUID.randomUUID());
        memberGroupRepo.addGroupPermission(granting.id(), permissionId(StationPermission.STATION_ADMINISTRATOR));
        var plain = memberGroupRepo.create(station.id(), "WL Plain " + UUID.randomUUID());
        memberRuleRepo.replace(
                station.id(),
                RuleOwner.group(granting.id()),
                RuleNode.all(RuleNode.group(RuleOperator.IN, plain.id())));
        var by = manager();
        var refusal = WaitingListRefusal.WAITING_LIST_GROUP_GRANTS_MORE_THAN_YOURS;

        assertEquals(
                refusal,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.requireMayHandOut(station.id(), null, null, granting.id(), null, by))
                        .refusal());
        assertEquals(
                MemberRefusal.GROUP_GRANTS_MORE_THAN_YOURS_THROUGH_RULE,
                assertThrows(
                                RefusalResponse.class,
                                () -> service.requireMayHandOut(station.id(), null, plain.id(), null, null, by))
                        .refusal());

        var list =
                service.create(station.id(), "WL Set Up", "", null, 180, null, plain.id(), 5, false, true, null, null);
        assertDoesNotThrow(() -> service.requireMayHandOut(station.id(), list, null, plain.id(), null, by));

        memberRuleRepo.delete(RuleOwner.group(granting.id()));
        assertDoesNotThrow(() -> service.requireMayHandOut(station.id(), null, plain.id(), plain.id(), null, by));
        memberGroupRepo.delete(granting.id());
        memberGroupRepo.delete(plain.id());
    }

    private static int permissionId(StationPermission permission) {
        return stationMemberRepo.findPermissionByName(permission).orElseThrow().id();
    }

    /**
     * An invitation writes to the person and changes the entry. It does not touch the station: no
     * account, no member, no group, nothing to clear up if the answer is no.
     */
    @Test
    void invitingCreatesNothingOnTheStation() {
        var testingGroup = memberGroupRepo.create(station.id(), "WL Invite Nothing");
        var list = service.create(
                station.id(),
                "InviteNothing " + UUID.randomUUID(),
                "",
                null,
                180,
                testingGroup.id(),
                null,
                5,
                false,
                true,
                null,
                null);
        var entry =
                service.createEntry(list.id(), "Nobody", "Yet", guardians("Parent", "nothing@test.com"), Map.of(), "");
        int membersBefore = stationMemberRepo.findByStation(station.id()).size();

        var invited = invite(entry.id());

        assertEquals(WaitingListEntryStatus.INVITED, invited.status());
        assertNull(invited.memberId());
        assertEquals(
                membersBefore, stationMemberRepo.findByStation(station.id()).size());
        assertTrue(memberGroupRepo.findMembers(testingGroup.id()).isEmpty());

        memberGroupRepo.delete(testingGroup.id());
    }

    /**
     * The trial period is where everything is written, and it is written exactly once: one account,
     * one membership, the trial type, the permission and the testing group, plus the guardian.
     */
    @Test
    void startingTheTrialPeriodCreatesTheMemberOnce() {
        var testingGroup = memberGroupRepo.create(station.id(), "WL Testing Once");
        var list = service.create(
                station.id(),
                "TestingOnce " + UUID.randomUUID(),
                "",
                null,
                180,
                testingGroup.id(),
                null,
                5,
                false,
                true,
                null,
                null);
        var entry =
                service.createEntry(list.id(), "Arriving", "Once", guardians("Parent", "once@test.com"), Map.of(), "");
        int membersBefore = stationMemberRepo.findByStation(station.id()).size();

        var testing = service.moveToTesting(invite(entry.id()).id(), "");

        assertEquals(WaitingListEntryStatus.TESTING, testing.status());
        assertNotNull(testing.memberId());
        assertEquals(
                membersBefore + 2,
                stationMemberRepo.findByStation(station.id()).size(),
                "the child and the one guardian");
        var member = stationMemberRepo.findById(testing.memberId()).orElseThrow();
        assertEquals(StationUserType.TRIAL, member.userType());
        assertTrue(stationMemberRepo.hasPermission(member.id(), StationPermission.USER));
        assertEquals(
                List.of(testing.memberId()),
                memberGroupRepo.findMembers(testingGroup.id()).stream()
                        .map(StationMember::id)
                        .toList());

        memberGroupRepo.delete(testingGroup.id());
    }

    /**
     * An entry invited before the account moved to the arrival already carries a member. Its trial
     * period still has to put it in the group the list names today, and the group it was put in back
     * then must not be written a second time: that row has no room for a duplicate.
     */
    @Test
    void aLegacyInvitedEntryGainsTheCurrentGroupWithoutDuplicatingTheOldOne() {
        var oldGroup = memberGroupRepo.create(station.id(), "WL Old Testing");
        var currentGroup = memberGroupRepo.create(station.id(), "WL Current Testing");
        var list = service.create(
                station.id(),
                "Legacy " + UUID.randomUUID(),
                "",
                null,
                180,
                oldGroup.id(),
                null,
                5,
                false,
                true,
                null,
                null);
        var entry = service.createEntry(
                list.id(), "Invited", "Earlier", guardians("Parent", "legacy@test.com"), Map.of(), "");
        var invited = invite(entry.id());

        var account = accountRepo.create(null, "Invited", "Earlier", station.id());
        var member = stationMemberRepo.create(station.id(), account.id());
        waitingListRepo.linkMember(invited.id(), member.id());
        memberGroupRepo.addMember(oldGroup.id(), member.id());
        service.update(list.id(), list.name(), "", null, 180, currentGroup.id(), null, 5, false, true, null, null);

        var testing = service.moveToTesting(invited.id(), "");

        assertEquals(member.id(), testing.memberId(), "the member it already had is the one it keeps");
        assertEquals(
                List.of(member.id()),
                memberGroupRepo.findMembers(currentGroup.id()).stream()
                        .map(StationMember::id)
                        .toList());
        assertEquals(
                List.of(member.id()),
                memberGroupRepo.findMembers(oldGroup.id()).stream()
                        .map(StationMember::id)
                        .toList());
        waitingListRepo.updateEntryStatus(testing.id(), WaitingListEntryStatus.INVITED);
        assertDoesNotThrow(() -> service.moveToTesting(testing.id(), ""));
        assertEquals(1, memberGroupRepo.findMembers(currentGroup.id()).size());

        memberGroupRepo.delete(oldGroup.id());
        memberGroupRepo.delete(currentGroup.id());
    }

    /**
     * The access token never rotates and never expires, so a link years old still names its entry.
     * Once somebody has joined there is a member behind it, and a mail nobody has to prove they hold
     * must not be able to take that away.
     */
    @Test
    void removalByTokenIsRefusedOnceTheEntryHasJoined() {
        var list = service.create(station.id(), "Token Joined", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(
                list.id(), "Joined", "Already", guardians("Parent", "joinedtoken@test.com"), Map.of(), "");
        var joined = service.moveToJoined(
                service.moveToTesting(invite(entry.id()).id(), "").id());

        assertEquals(
                WaitingListRefusal.WAITING_LIST_ENTRY_NO_LONGER_REMOVABLE,
                assertThrows(RefusalResponse.class, () -> service.removeByToken(joined.accessToken()))
                        .refusal());

        assertTrue(service.findEntryById(joined.id()).isPresent());
        assertTrue(stationMemberRepo.findById(joined.memberId()).isPresent());
    }

    @Test
    void moveToJoinedCreatesGuardianAccounts() {
        var list = service.create(
                station.id(),
                "GuardianAcct " + UUID.randomUUID(),
                "",
                null,
                180,
                null,
                null,
                5,
                false,
                true,
                null,
                null);
        var entry = service.createEntry(
                list.id(),
                "Child",
                "Name",
                List.of(new GuardianInput(
                        "Max", "Mustermann", "guardian-new-" + UUID.randomUUID() + "@test.com", "123")),
                Map.of(),
                "");

        var invited = invite(entry.id());
        var testing = service.moveToTesting(invited.id(), "");
        var joined = service.moveToJoined(testing.id());
        assertEquals(WaitingListEntryStatus.JOINED, joined.status());
    }

    @Test
    void moveToJoinedWithExistingGuardianAccount() {
        var existingAccount = accountRepo.create("existing-guardian@test.com", "Existing", "Guardian");
        var existingMember = stationMemberRepo.create(station.id(), existingAccount.id());

        var list = service.create(
                station.id(),
                "ExistGuardian " + UUID.randomUUID(),
                "",
                null,
                180,
                null,
                null,
                5,
                false,
                true,
                null,
                null);
        var entry = service.createEntry(
                list.id(),
                "Child2",
                "Name",
                List.of(new GuardianInput("Existing", "Guardian", "existing-guardian@test.com", "")),
                Map.of(),
                "");

        var invited = invite(entry.id());
        var testing = service.moveToTesting(invited.id(), "");
        var joined = service.moveToJoined(testing.id());
        assertEquals(WaitingListEntryStatus.JOINED, joined.status());

        stationMemberRepo.delete(existingMember.id());
        accountRepo.delete(existingAccount.id());
    }

    @Test
    void moveToJoinedGuardianWithBlankEmail() {
        var list = service.create(
                station.id(),
                "BlankGuardian " + UUID.randomUUID(),
                "",
                null,
                180,
                null,
                null,
                5,
                false,
                true,
                null,
                null);
        var entry = service.createEntry(
                list.id(), "Child3", "Name", List.of(new GuardianInput("NoEmail", "Guardian", "", "")), Map.of(), "");

        var invited = invite(entry.id());
        var testing = service.moveToTesting(invited.id(), "");
        var joined = service.moveToJoined(testing.id());
        assertEquals(WaitingListEntryStatus.JOINED, joined.status());
    }

    @Test
    void withdrawWithdrawnEntryThrows() {
        var entry = service.createEntry(listId, "WD2", "", guardians("", "wd2@test.com"), Map.of(), "");
        service.updateEntryStatus(entry.id(), WaitingListEntryStatus.WITHDRAWN);
        assertThrows(IllegalStateException.class, () -> service.withdrawEntry(entry.id()));
    }

    /**
     * An answer the service would refuse today, written straight into the row. Such answers are the
     * ones stored before anything checked them, and reading one still has to work.
     */
    private static void writePastTheService(int entryId, int fieldId, String value) {
        waitingListRepo.upsertEntryValue(entryId, fieldId, StringNode.valueOf(value));
    }

    @Test
    void scoreEvaluationWithInvalidDateField() {
        var dobField = service.createField(
                listId, "BadDate", FieldType.DATE, WaitingListFieldConfig.parse("{}"), 0, false, true);
        var list = service.update(
                        listId, "BadDateScored", "", "age([BadDate])", 180, null, null, 5, false, true, null, null)
                .orElseThrow();
        var entry = service.createEntry(listId, "A", "", guardians("", "t@t.com"), Map.of(), "");
        writePastTheService(entry.id(), dobField.id(), "not-a-date");
        var values = service.findEntryValues(entry.id());
        var fields = service.findFieldsByList(listId);
        double score = service.evaluateScore(entry, values, fields, list.scoringFormula());
        assertEquals(0.0, score);
    }

    /**
     * A list holds what it asked for. A date field that took "irgendwann" carried it into the age it
     * works out and into every export of the list, and nothing between the form and the row flagged it.
     */
    @Test
    void anAnswerTheQuestionDoesNotTakeIsRefused() {
        var dateField = service.createField(
                listId, "Geburtstag", FieldType.DATE, WaitingListFieldConfig.parse("{}"), 0, false, true);
        var choiceField = service.createField(
                listId,
                "Gruppe",
                FieldType.CHOICE,
                WaitingListFieldConfig.parse("{\"options\":[\"A\",\"B\"]}"),
                1,
                false,
                true);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.createEntry(
                        listId,
                        "Falsch",
                        "",
                        guardians("", "falsch@test.com"),
                        Map.of(dateField.id(), StringNode.valueOf("irgendwann")),
                        ""));
        assertEquals(WaitingListRefusal.WAITING_LIST_ANSWER_NOT_ACCEPTED_ON_CREATE, refused.refusal());
        assertThrows(
                RefusalResponse.class,
                () -> service.createEntry(
                        listId,
                        "Falsch",
                        "",
                        guardians("", "falsch@test.com"),
                        Map.of(choiceField.id(), StringNode.valueOf("C")),
                        ""));

        var fine = service.createEntry(
                listId,
                "Richtig",
                "",
                guardians("", "richtig@test.com"),
                Map.of(dateField.id(), StringNode.valueOf("2011-09-01"), choiceField.id(), StringNode.valueOf("B")),
                "");
        assertEquals(2, service.findEntryValues(fine.id()).size());
    }

    /** The entry is set to testing by hand rather than invited, so it never gained a member. */
    @Test
    void moveToJoinedWithNullMemberId() {
        var list = service.create(
                station.id(), "NullMember " + UUID.randomUUID(), "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "NoMem", "X", guardians("", "nomem@test.com"), Map.of(), "");
        service.updateEntryStatus(entry.id(), WaitingListEntryStatus.TESTING);
        var joined = service.moveToJoined(entry.id());
        assertEquals(WaitingListEntryStatus.JOINED, joined.status());
    }

    @Test
    void findPublicByStation() {
        var publicList = service.create(
                station.id(), "Public " + UUID.randomUUID(), "", null, 180, null, null, 5, true, true, null, null);
        var publicLists = service.findPublicByStation(station.id());
        assertTrue(publicLists.stream().anyMatch(l -> l.id() == publicList.id()));
        assertTrue(publicLists.stream().noneMatch(l -> l.id() == listId), "the list from the setup is not public");
    }

    @Test
    void hasPublicWaitlists() {
        var freshStation = stationRepo.create("HasPublicTest " + UUID.randomUUID());
        assertFalse(service.hasPublicWaitlists(freshStation.id()));
        service.create(
                freshStation.id(),
                "PublicHas " + UUID.randomUUID(),
                "",
                null,
                180,
                null,
                null,
                5,
                true,
                true,
                null,
                null);
        assertTrue(service.hasPublicWaitlists(freshStation.id()));
    }

    @Test
    void findPublicFieldsByList() {
        var publicField = service.createField(
                listId, "PubField", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 0, false, true);
        var privateField = service.createField(
                listId, "PrivField", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 1, false, false);
        var publicFields = service.findPublicFieldsByList(listId);
        assertTrue(publicFields.stream().anyMatch(f -> f.id() == publicField.id()));
        assertTrue(publicFields.stream().noneMatch(f -> f.id() == privateField.id()));
    }

    @Test
    void submitAndVerifyPublicRegistration() {
        var publicList = service.create(
                station.id(), "PubReg " + UUID.randomUUID(), "", null, 180, null, null, 5, true, true, null, null);
        service.createField(
                publicList.id(), "Age", FieldType.NUMBER, WaitingListFieldConfig.parse("{}"), 0, true, true);

        service.submitPublicRegistration(
                publicList.id(),
                "TestChild",
                "Last",
                "verify-test@test.com",
                List.of(new GuardianInput("Parent", "Last", "parent@test.com", "")),
                Map.of(),
                "notes",
                TEST_CONSENT);

        var tokens = Query.query("SELECT token FROM waitlist_verification_token WHERE list_id = :list_id")
                .single(Call.of().bind("list_id", publicList.id()))
                .map(row -> row.getString("token"))
                .all();
        assertFalse(tokens.isEmpty());

        boolean verified = service.verifyPublicRegistration(tokens.getFirst());
        assertTrue(verified);

        var entries = service.findEntriesByStatus(publicList.id(), WaitingListEntryStatus.PENDING);
        assertEquals(1, entries.size());
        assertEquals("TestChild", entries.getFirst().firstname());
    }

    @Test
    void approvePendingEntry() {
        var publicList = service.create(
                station.id(), "Approve " + UUID.randomUUID(), "", null, 180, null, null, 5, true, true, null, null);
        var entry = waitingListRepo.createEntryWithStatus(
                publicList.id(),
                "Pending",
                "Child",
                "",
                "pending@test.com",
                UUID.randomUUID().toString(),
                "",
                WaitingListEntryStatus.PENDING,
                null);

        var approved = service.approvePendingEntry(entry.id());
        assertEquals(WaitingListEntryStatus.WAITING, approved.status());
    }

    @Test
    void rejectPendingEntry() {
        var publicList = service.create(
                station.id(), "Reject " + UUID.randomUUID(), "", null, 180, null, null, 5, true, true, null, null);
        var entry = waitingListRepo.createEntryWithStatus(
                publicList.id(),
                "Reject",
                "Child",
                "",
                "reject@test.com",
                UUID.randomUUID().toString(),
                "",
                WaitingListEntryStatus.PENDING,
                null);

        service.rejectPendingEntry(entry.id());
        assertTrue(service.findEntryById(entry.id()).isEmpty());
    }

    @Test
    void submitPublicRegistrationNonPublicListThrows() {
        assertThrows(
                IllegalStateException.class,
                () -> service.submitPublicRegistration(
                        listId, "Test", "", "t@t.com", List.of(), Map.of(), "", TEST_CONSENT));
    }

    @Test
    void verifyPublicRegistrationInvalidToken() {
        assertFalse(service.verifyPublicRegistration("nonexistent-token"));
    }

    @Test
    void submitPublicRegistrationListNotFoundThrows() {
        assertThrows(
                IllegalArgumentException.class,
                () -> service.submitPublicRegistration(
                        99999, "A", "", "a@a.com", List.of(), Map.of(), "", TEST_CONSENT));
    }

    @Test
    void findPublicFieldsByListReturnsOnlyPublic() {
        var pub = service.createField(
                listId, "PubF2", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 10, false, true);
        var priv = service.createField(
                listId, "PrivF2", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 11, false, false);
        var pubFields = service.findPublicFieldsByList(listId);
        assertTrue(pubFields.stream().anyMatch(f -> f.id() == pub.id()));
        assertFalse(pubFields.stream().anyMatch(f -> f.id() == priv.id()));
    }

    @Test
    void approveNonPendingThrows() {
        var entry = service.createEntry(listId, "NotPending", "", guardians("", "np@test.com"), Map.of(), "");
        assertThrows(IllegalStateException.class, () -> service.approvePendingEntry(entry.id()));
    }

    @Test
    void rejectNonPendingThrows() {
        var entry = service.createEntry(listId, "NotPending2", "", guardians("", "np2@test.com"), Map.of(), "");
        assertThrows(IllegalStateException.class, () -> service.rejectPendingEntry(entry.id()));
    }

    /**
     * Edits aimed at a list or field that no longer exists change nothing and report the miss
     * rather than inventing a row.
     */
    @Test
    void editsToVanishedListsAndFieldsChangeNothing() {
        int gone = 99_999_999;

        assertTrue(service.update(gone, "Ghost", "", null, 180, null, null, 5, false, true, null, null)
                .isEmpty());
        assertTrue(service.updateVisibleFields(gone, "[]").isEmpty());
        assertTrue(
                service.updateField(gone, "Ghost", FieldType.TEXT, WaitingListFieldConfig.parse("{}"), 0, false, true)
                        .isEmpty());
    }

    /**
     * The public queue position is driven by the list's scoring formula, not by arrival order:
     * the highest scoring entry is first even when it registered last.
     */
    @Test
    void waitingPositionRanksByScoreHighestFirst() {
        var ageField = service.createField(
                listId, "Alter", FieldType.NUMBER, WaitingListFieldConfig.parse("{}"), 0, true, true);
        service.update(listId, "Ranked", "", "[Alter]", 180, null, null, 5, false, true, null, null)
                .orElseThrow();

        var youngest = service.createEntry(
                listId, "Young", "", guardians("", "young@test.com"), Map.of(ageField.id(), IntNode.valueOf(5)), "");
        var middle = service.createEntry(
                listId, "Middle", "", guardians("", "middle@test.com"), Map.of(ageField.id(), IntNode.valueOf(12)), "");
        var oldest = service.createEntry(
                listId, "Old", "", guardians("", "old@test.com"), Map.of(ageField.id(), IntNode.valueOf(20)), "");

        assertEquals(1, service.findWaitingPositionByScore(oldest));
        assertEquals(2, service.findWaitingPositionByScore(middle));
        assertEquals(3, service.findWaitingPositionByScore(youngest));
    }

    /**
     * Without a formula every entry scores the same, so the queue falls back to registration
     * order and stays stable.
     */
    @Test
    void waitingPositionFallsBackToRegistrationOrderOnATie() {
        var first = service.createEntry(listId, "First", "", guardians("", "first@test.com"), Map.of(), "");
        var second = service.createEntry(listId, "Second", "", guardians("", "second@test.com"), Map.of(), "");

        assertEquals(1, service.findWaitingPositionByScore(first));
        assertEquals(2, service.findWaitingPositionByScore(second));
    }

    /**
     * Only entries still waiting have a position; once an entry has been invited it has left the
     * queue and reports no position at all.
     */
    @Test
    void waitingPositionIsZeroOnceAnEntryLeavesTheQueue() {
        var list = service.create(station.id(), "Position Exit", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Leaver", "", guardians("Parent", "leaver@test.com"), Map.of(), "");
        assertEquals(1, service.findWaitingPositionByScore(entry));

        var invited = invite(entry.id());

        assertEquals(0, service.findWaitingPositionByScore(invited));
    }

    /**
     * The scheduled confirmation sweep. It reminds entries whose confirmation has gone stale,
     * warns the ones approaching removal, and withdraws the ones past the grace period - the last
     * of which takes a place away from an applicant, so it is asserted directly rather than
     * through the absence of a reminder.
     */
    @Test
    void expiredConfirmationSweepRemindsWarnsAndWithdraws() {
        var list = service.create(station.id(), "Sweep", "", null, 0, null, null, 5, false, true, null, null);

        var stale = service.createEntry(list.id(), "Stale", "", guardians("P", "stale@test.com"), Map.of(), "");
        waitingListRepo.updateConfirmedAt(stale.id(), Instant.now().minus(Duration.ofDays(2)));

        var warned = service.createEntry(list.id(), "Warned", "", guardians("P", "warn@test.com"), Map.of(), "");
        waitingListRepo.updateReminderSentAt(warned.id(), Instant.now().minus(Duration.ofHours(16 * 24 + 12)));

        var abandoned = service.createEntry(list.id(), "Gone", "", guardians("P", "gone@test.com"), Map.of(), "");
        waitingListRepo.updateReminderSentAt(abandoned.id(), Instant.now().minus(Duration.ofDays(31)));

        service.checkExpiredConfirmations(service.findById(list.id()).orElseThrow());

        assertNotNull(
                service.findEntryById(stale.id()).orElseThrow().reminderSentAt(),
                "a stale confirmation should have been reminded and stamped");
        assertEquals(
                WaitingListEntryStatus.WITHDRAWN,
                service.findEntryById(abandoned.id()).orElseThrow().status(),
                "an entry past the grace period should have been withdrawn");
        assertEquals(
                WaitingListEntryStatus.WAITING,
                service.findEntryById(warned.id()).orElseThrow().status(),
                "an entry only due a warning must keep its place");
    }

    /**
     * The same sweep on a list with nothing due must not touch any entry.
     */
    @Test
    void expiredConfirmationSweepLeavesAFreshListAlone() {
        var list = service.create(station.id(), "Quiet Sweep", "", null, 180, null, null, 5, false, true, null, null);
        var entry = service.createEntry(list.id(), "Fresh", "", guardians("P", "fresh@test.com"), Map.of(), "");

        service.checkExpiredConfirmations(service.findById(list.id()).orElseThrow());

        var after = service.findEntryById(entry.id()).orElseThrow();
        assertEquals(WaitingListEntryStatus.WAITING, after.status());
        assertNull(after.reminderSentAt());
    }

    /** A public list nobody is written to, which is what a station behind its own network keeps. */
    /** Invites a new entry to the given dates of one appointment, as the station's dialog would. */
    private WaitingListEntry invitedTo(String surname, String email, LocalDate... dates) {
        var event = appointment("Erinnerung " + surname);
        var entry = service.createEntry(listId, "Neu", surname, guardians("", email), Map.of(), "");
        var options = new ArrayList<WaitingListInvitation.OfferedDate>();
        for (int i = 0; i < dates.length; i++) {
            options.add(new WaitingListInvitation.OfferedDate(i, event.id(), dates[i], null));
        }
        return invitedEarlier(entry.id(), new WaitingListInvitation("", options));
    }

    private void verifyReminders(String email, int times) {
        verify(emailService, times(times))
                .sendWaitlistInvitationReminderEmail(
                        eq(email), anyString(), anyString(), anyString(), anyString(), any(), any());
    }

    private WaitingList currentList() {
        return service.findById(listId).orElseThrow();
    }

    /**
     * An unanswered invitation is brought back once a week, counted from its last mail, and not before.
     * A reminder counts as a mail itself, so the next one waits another week.
     */
    @Test
    void anUnansweredInvitationIsRemindedOnceAWeek() {
        invitedTo("Woche", "woche@test.com", LocalDate.of(2099, 5, 12));
        var now = Instant.now();

        service.remindOpenInvitations(currentList(), now.plus(Duration.ofDays(6)));
        verifyReminders("woche@test.com", 0);

        service.remindOpenInvitations(currentList(), now.plus(Duration.ofDays(8)));
        verifyReminders("woche@test.com", 1);

        service.remindOpenInvitations(currentList(), now.plus(Duration.ofDays(9)));
        verifyReminders("woche@test.com", 1);

        service.remindOpenInvitations(currentList(), now.plus(Duration.ofDays(16)));
        verifyReminders("woche@test.com", 2);
    }

    /** A reminder names only the dates still ahead. */
    @Test
    void aReminderNamesOnlyTheDatesStillAhead() {
        invitedTo("Rest", "rest@test.com", LocalDate.of(2020, 5, 12), LocalDate.of(2099, 5, 19));

        service.remindOpenInvitations(currentList(), Instant.now().plus(Duration.ofDays(8)));

        var details = ArgumentCaptor.forClass(WaitlistInvitationDetails.class);
        verify(emailService)
                .sendWaitlistInvitationReminderEmail(
                        eq("rest@test.com"),
                        anyString(),
                        anyString(),
                        anyString(),
                        anyString(),
                        any(),
                        details.capture());
        assertEquals(1, details.getValue().appointments().size());
        assertEquals(1, details.getValue().appointments().getFirst().position());
    }

    /** Any answer ends the reminders, and so does an invitation whose dates are all over. */
    @Test
    void anAnsweredOrPastInvitationIsNotReminded() {
        var answered = invitedTo("Antwort", "antwort@test.com", LocalDate.of(2099, 5, 12));
        service.answerInvitation(
                answered.accessToken(), answered.invitationRound(), WaitingListAnswer.DATE_DOES_NOT_SUIT, null, null);
        invitedTo("Vorbei", "vorbei-erinnerung@test.com", LocalDate.of(2020, 5, 12));

        service.remindOpenInvitations(currentList(), Instant.now().plus(Duration.ofDays(8)));

        verifyReminders("antwort@test.com", 0);
        verifyReminders("vorbei-erinnerung@test.com", 0);
    }

    /** Other dates start the week again, so the family is not reminded of dates they were sent today. */
    @Test
    void otherDatesStartTheWeekAgain() {
        var invited = invitedTo("Neu", "neu-erinnerung@test.com", LocalDate.of(2099, 5, 12));
        var start = Instant.now();
        service.remindOpenInvitations(currentList(), start.plus(Duration.ofDays(8)));
        verifyReminders("neu-erinnerung@test.com", 1);

        var event = appointment("Andere");
        service.reofferEntry(invited.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 6, 2), null));

        service.remindOpenInvitations(currentList(), Instant.now().plus(Duration.ofDays(6)));
        verifyReminders("neu-erinnerung@test.com", 1);
        service.remindOpenInvitations(currentList(), Instant.now().plus(Duration.ofDays(8)));
        verifyReminders("neu-erinnerung@test.com", 2);
    }

    /** A station whose waiting list is switched off reminds nobody, by itself or by its cluster. */
    @Test
    void aSwitchedOffWaitingListRemindsNobody() {
        invitedTo("Aus", "aus@test.com", LocalDate.of(2099, 5, 12));
        when(modules.disabledAt(station.id())).thenReturn(Set.of(StationModule.WAITING_LIST));
        try {
            service.remindOpenInvitations(currentList(), Instant.now().plus(Duration.ofDays(8)));
        } finally {
            when(modules.disabledAt(station.id())).thenReturn(Set.of());
        }

        verifyReminders("aus@test.com", 0);
    }

    /**
     * Once every offered date has begun without an answer, the station is notified, and only once. Other
     * dates make it count again.
     */
    @Test
    void theStationIsToldOnceWhenAnInvitationHasNoDateLeft() {
        var invited = invitedTo("Leer", "leer@test.com", LocalDate.of(2020, 5, 12));
        datesGone.clear();

        service.reportInvitationsWithoutDates(currentList(), Instant.now());
        service.reportInvitationsWithoutDates(currentList(), Instant.now());
        assertEquals(
                List.of("Neu Leer"),
                datesGone.stream()
                        .map(WaitlistInvitationDatesGone::applicantName)
                        .toList());
        assertNotNull(service.findEntryById(invited.id()).orElseThrow().invitationDatesGoneAt());

        var event = appointment("Wieder vorbei");
        waitingListRepo.updateInvitation(
                invited.id(), new WaitingListInvitation(event.id(), LocalDate.of(2021, 5, 12), null));
        service.reportInvitationsWithoutDates(currentList(), Instant.now());
        assertEquals(2, datesGone.size(), "other dates that ran out too are reported again");
    }

    /** An invitation with a date still ahead, an answered one and one without dates are not reported. */
    @Test
    void anInvitationWithADateAheadOrAnAnswerIsNotReported() {
        invitedTo("Offen", "offen@test.com", LocalDate.of(2020, 5, 12), LocalDate.of(2099, 5, 12));
        var answered = invitedTo("Beantwortet", "beantwortet@test.com", LocalDate.of(2020, 5, 12));
        service.answerInvitation(
                answered.accessToken(), answered.invitationRound(), WaitingListAnswer.NOT_INTERESTED, null, null);
        var entry =
                service.createEntry(listId, "Neu", "Ohne Termin", guardians("", "ohne-termin@test.com"), Map.of(), "");
        invite(entry.id());
        datesGone.clear();

        service.reportInvitationsWithoutDates(currentList(), Instant.now());

        assertEquals(List.of(), datesGone);
    }

    /** A list that writes to nobody and a switched-off waiting list notify the station of nothing either. */
    @Test
    void aQuietOrSwitchedOffListReportsNothing() {
        invitedTo("Still", "still-leer@test.com", LocalDate.of(2020, 5, 12));
        datesGone.clear();
        when(modules.disabledAt(station.id())).thenReturn(Set.of(StationModule.WAITING_LIST));
        try {
            service.reportInvitationsWithoutDates(currentList(), Instant.now());
        } finally {
            when(modules.disabledAt(station.id())).thenReturn(Set.of());
        }
        assertEquals(List.of(), datesGone, "not while the waiting list is switched off");

        var quiet = service.create(station.id(), "Still leer", "", null, 180, null, null, 5, false, false, null, null);
        listId = quiet.id();
        invitedTo("Leise", "leise-leer@test.com", LocalDate.of(2020, 5, 12));
        service.reportInvitationsWithoutDates(currentList(), Instant.now());
        assertEquals(List.of(), datesGone, "not for a list that writes to nobody");
    }

    /**
     * Nobody is invited to a date that has already begun, neither at first nor with other dates: the
     * family could not come along, and its answer page would not even show the date.
     */
    @Test
    void aDateThatHasBegunCannotBeOffered() {
        var event = appointment("Schon vorbei");
        var entry = service.createEntry(listId, "Neu", "Zu spaet", guardians("", "zu-spaet@test.com"), Map.of(), "");
        var past = new WaitingListInvitation(event.id(), LocalDate.of(2020, 5, 12), null);

        var refused = assertThrows(RefusalResponse.class, () -> service.inviteEntry(entry.id(), past));
        assertEquals(WaitingListRefusal.WAITING_LIST_INVITE_DATE_PASSED, refused.refusal());
        assertEquals(
                WaitingListEntryStatus.WAITING,
                service.findEntryById(entry.id()).orElseThrow().status());

        service.inviteEntry(entry.id(), new WaitingListInvitation(event.id(), LocalDate.of(2099, 5, 12), null));
        var other = assertThrows(RefusalResponse.class, () -> service.reofferEntry(entry.id(), past));
        assertEquals(WaitingListRefusal.WAITING_LIST_INVITE_DATE_PASSED, other.refusal());
        assertEquals(
                LocalDate.of(2099, 5, 12),
                service.findEntryById(entry.id())
                        .orElseThrow()
                        .invitation()
                        .options()
                        .getFirst()
                        .date());
    }

    /** A list that writes to nobody reminds nobody. */
    @Test
    void aListWithoutMailRemindsNobody() {
        var quiet = service.create(station.id(), "Leise", "", null, 180, null, null, 5, false, false, null, null);
        listId = quiet.id();
        invitedTo("Leise", "leise@test.com", LocalDate.of(2099, 5, 12));

        service.remindOpenInvitations(currentList(), Instant.now().plus(Duration.ofDays(8)));

        verifyReminders("leise@test.com", 0);
    }

    private WaitingList silentList(String name) {
        return service.create(
                station.id(), name + " " + UUID.randomUUID(), "", null, 0, null, null, 5, true, false, null, null);
    }

    /**
     * Nothing at all leaves for a list that writes to nobody, whichever of the five letters it would
     * have been.
     */
    private void assertNothingWasWritten() {
        verify(emailService, never()).sendWaitlistVerifyEmail(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendWaitlistRegistrationEmail(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendWaitlistConfirmReminderEmail(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendWaitlistRemovalWarningEmail(any(), any(), any(), any(), any(), any());
        verify(emailService, never()).sendWaitlistInvitationEmail(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void aRegistrationOnAListThatWritesToNobodyLandsWithoutBeingConfirmed() {
        reset(emailService);
        var list = silentList("Silent Public");

        service.submitPublicRegistration(
                list.id(), "Local", "Child", "", guardians("Parent", ""), Map.of(), "in person", TEST_CONSENT);

        var pending = service.findEntriesByStatus(list.id(), WaitingListEntryStatus.PENDING);
        assertEquals(1, pending.size(), "the registration is on the list at once, with nothing to confirm");
        assertEquals("Local", pending.getFirst().firstname());
        assertNothingWasWritten();
    }

    @Test
    void approvingOnAListThatWritesToNobodyTellsNobody() {
        reset(emailService);
        var list = silentList("Silent Approve");
        var entry = waitingListRepo.createEntryWithStatus(
                list.id(),
                "Approved",
                "Locally",
                "Parent",
                "silent-approve@test.com",
                UUID.randomUUID().toString(),
                "",
                WaitingListEntryStatus.PENDING,
                null);

        var approved = service.approvePendingEntry(entry.id());

        assertEquals(WaitingListEntryStatus.WAITING, approved.status());
        assertNothingWasWritten();
    }

    @Test
    void invitingOnAListThatWritesToNobodyStillInvites() {
        reset(emailService);
        var list = silentList("Silent Invite");
        var entry = service.createEntry(
                list.id(), "Invited", "Locally", guardians("Parent", "silent@test.com"), Map.of(), "");

        var invited = service.inviteEntry(entry.id(), null);

        assertEquals(WaitingListEntryStatus.INVITED, invited.status(), "the station has invited them by other means");
        assertNothingWasWritten();
    }

    /**
     * The sweep is the reminder, the warning and the removal that follows them, and a list that
     * writes to nobody gets none of the three: dropping somebody who was never asked loses them.
     */
    @Test
    void theConfirmationSweepPassesOverAListThatWritesToNobody() {
        reset(emailService);
        var list = silentList("Silent Sweep");

        var stale = service.createEntry(list.id(), "Stale", "", guardians("P", "silent-stale@test.com"), Map.of(), "");
        waitingListRepo.updateConfirmedAt(stale.id(), Instant.now().minus(Duration.ofDays(2)));
        var abandoned =
                service.createEntry(list.id(), "Gone", "", guardians("P", "silent-gone@test.com"), Map.of(), "");
        waitingListRepo.updateReminderSentAt(abandoned.id(), Instant.now().minus(Duration.ofDays(31)));

        service.checkExpiredConfirmations(service.findById(list.id()).orElseThrow());

        assertNull(
                service.findEntryById(stale.id()).orElseThrow().reminderSentAt(),
                "nobody was reminded, so nothing was stamped");
        assertEquals(
                WaitingListEntryStatus.WAITING,
                service.findEntryById(abandoned.id()).orElseThrow().status(),
                "an entry past a grace period nobody was told about keeps its place");
        assertNothingWasWritten();
    }

    @Test
    void registeringWithACodeOnAListThatWritesToNobodyTellsNobody() {
        reset(emailService);
        var list = silentList("Silent Code");
        var invite = service.createInvite(list.id(), 5, null);

        var entry = service.registerViaInvite(
                invite.code(),
                "Code",
                "Child",
                guardians("Parent", "silent-code@test.com"),
                Map.of(),
                "",
                TEST_CONSENT);

        assertEquals(WaitingListEntryStatus.WAITING, entry.status());
        assertNothingWasWritten();
    }

    private int birthDateListWith(Integer minRegister, Integer minJoin) {
        return service.create(
                        station.id(),
                        "Ages " + UUID.randomUUID(),
                        "",
                        null,
                        180,
                        null,
                        null,
                        5,
                        true,
                        true,
                        minRegister,
                        minJoin)
                .id();
    }

    private static java.util.Map<Integer, tools.jackson.databind.JsonNode> bornYearsAgo(int fieldId, int years) {
        var born = java.time.LocalDate.now().minusYears(years).plusDays(1);
        return java.util.Map.of(fieldId, tools.jackson.databind.node.StringNode.valueOf(born.toString()));
    }

    @Test
    void aListReadsTheAgeFromWhicheverFieldIsTheBirthDate() {
        int list = birthDateListWith(null, null);
        var field = service.createField(
                list, "Wann geboren", FieldType.BIRTH_DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);

        var age = service.ageFromSubmitted(list, bornYearsAgo(field.id(), 11));

        assertEquals(10, age.orElseThrow(), "eleven years minus a day is still ten");
    }

    @Test
    void aListWithoutABirthDateFieldWorksOutNoAge() {
        int list = birthDateListWith(null, null);
        var field = service.createField(
                list, "Irgendein Datum", FieldType.DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);

        assertTrue(service.ageFromSubmitted(list, bornYearsAgo(field.id(), 11)).isEmpty());
    }

    @Test
    void aSecondBirthDateFieldIsRefused() {
        int list = birthDateListWith(null, null);
        service.createField(
                list, "Geburtstag", FieldType.BIRTH_DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);

        var refused = assertThrows(
                RefusalResponse.class,
                () -> service.createField(
                        list,
                        "Noch ein Geburtstag",
                        FieldType.BIRTH_DATE,
                        WaitingListFieldConfig.parse("{}"),
                        1,
                        true,
                        true));
        assertEquals(WaitingListRefusal.WAITING_LIST_SECOND_BIRTH_DATE_ON_CREATE, refused.refusal());
    }

    /** Declaring the one that is already the birth date to be the birth date is not a clash. */
    @Test
    void theBirthDateFieldMayBeUpdatedWithoutClashingWithItself() {
        int list = birthDateListWith(null, null);
        var field = service.createField(
                list, "Geburtstag", FieldType.BIRTH_DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);

        assertDoesNotThrow(() -> service.updateField(
                field.id(), "Geburtsdatum", FieldType.BIRTH_DATE, WaitingListFieldConfig.parse("{}"), 0, true, true));
    }

    @Test
    void somebodyTooYoungIsTurnedAwayAtRegistration() {
        int list = birthDateListWith(12, null);
        var field = service.createField(
                list, "Geburtstag", FieldType.BIRTH_DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);
        var actual = service.findById(list).orElseThrow();

        var refused = assertThrows(
                RefusalResponse.class, () -> service.requireOldEnoughToRegister(actual, bornYearsAgo(field.id(), 10)));
        assertEquals(WaitingListRefusal.WAITING_LIST_REGISTRANT_TOO_YOUNG, refused.refusal());
        assertDoesNotThrow(() -> service.requireOldEnoughToRegister(actual, bornYearsAgo(field.id(), 13)));
    }

    /** A form that asks for a birth date and does not get one is a gap, not a person to turn away. */
    @Test
    void anUnansweredBirthDateDoesNotTurnAnybodyAway() {
        int list = birthDateListWith(12, null);
        service.createField(
                list, "Geburtstag", FieldType.BIRTH_DATE, WaitingListFieldConfig.parse("{}"), 0, true, true);
        var actual = service.findById(list).orElseThrow();

        assertDoesNotThrow(() -> service.requireOldEnoughToRegister(actual, java.util.Map.of()));
    }

    @Test
    void anEntryUnderTheJoiningAgeIsMarked() {
        int list = birthDateListWith(null, 12);
        var actual = service.findById(list).orElseThrow();

        assertTrue(service.belowJoinAge(actual, java.util.Optional.of(10)));
        assertFalse(service.belowJoinAge(actual, java.util.Optional.of(12)));
        assertFalse(service.belowJoinAge(actual, java.util.Optional.empty()), "an unknown age is not held back");
    }

    @Test
    void aListWithoutAJoiningAgeMarksNobody() {
        int list = birthDateListWith(null, null);
        var actual = service.findById(list).orElseThrow();

        assertFalse(service.belowJoinAge(actual, java.util.Optional.of(3)));
    }

    /**
     * The membership is created when the trial begins and dated that day. Joining dates it anew to the day of
     * joining, so the trial does not count as time in the station.
     */
    @Test
    void joiningDatesTheMembershipToThatDay() {
        var list = service.create(station.id(), "Join Date", "", null, 180, null, null, 5, false, true, null, null);
        var entry =
                service.createEntry(list.id(), "Dated", "Trial", guardians("Parent", "dated@test.com"), Map.of(), "");
        var testing = service.moveToTesting(invite(entry.id()).id(), "");
        stationMemberRepo.setJoinDate(testing.memberId(), LocalDate.of(2020, 1, 1));

        var joined = service.moveToJoined(testing.id());

        var today = LocalDate.now(
                StationFormat.timezoneOf(stationRepo.findById(station.id()).orElseThrow()));
        assertEquals(
                today,
                stationMemberRepo.findById(joined.memberId()).orElseThrow().joinDate());
    }
}
