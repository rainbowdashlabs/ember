/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.entity.ShareGrant;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.federation.entity.ShareScope;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceCover;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanDraft;
import dev.chojo.ember.feature.lending.service.MemberLoanService.MemberLoanLine;
import dev.chojo.ember.feature.lending.service.MemberLoanService.OwnLoanLine;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * Loans to members: a member's list sent as a request with the members' prices, the station lending to a member at
 * once, and a member reaching only their own loans and those of the people in their care.
 */
class MemberLoanServiceTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.now().plusDays(10);

    private static MemberLoanService service;
    private static LoanService loans;
    private static LendingCartRepository lists;
    private static LendingRepository requests;
    private static Station lender;
    private static Station elsewhere;
    private static StationMember mia;
    private static StationMember ben;
    private static StationMember ward;
    private static StationMember stranger;
    private static int benches;
    private static int radios;

    @BeforeAll
    static void setup() {
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        loans = newLoanService(new DomainEventBus(Set.of()), availability);
        var catalog = new LendingCatalog(
                loans,
                inventoryRepo,
                artRepo,
                stationRepo,
                availability,
                new InventorySetRepository(),
                fieldDefinitionService);
        var federation = TestFederationServices.of(new FederationRepository(), stationRepo);
        var shares = new InventoryShareService(
                new InventoryShareRepository(), federation, inventoryRepo, artRepo, new ShareGroupTargets());
        var terms = new LendingTermsService(new LendingTermsRepository(), shares);
        var own = new OwnCatalogService(
                catalog,
                shares,
                terms,
                stationRepo,
                mock(InventoryPictureService.class),
                mock(LendingCatalogDocuments.class),
                mock(MediaLibraryService.class),
                inventoryRepo,
                new LendingPeriods(new LendingSettingsRepository()));
        lists = new LendingCartRepository();
        requests = new LendingRepository();
        service = new MemberLoanService(
                lists,
                requests,
                loans,
                own,
                stationRepo,
                stationMemberRepo,
                mock(LoanDocuments.class),
                mock(MediaLibraryService.class),
                new LendingPeriods(new LendingSettingsRepository()),
                TestLending.deposits());

        lender = stationRepo.create("MemberLoanLender");
        elsewhere = stationRepo.create("MemberLoanElsewhere");
        onTheTestClock(lender, elsewhere);
        mia = member(lender, "member-loan-mia@test.com");
        ben = member(lender, "member-loan-ben@test.com");
        ward = member(lender, "member-loan-ward@test.com");
        stranger = member(elsewhere, "member-loan-stranger@test.com");
        stationMemberRepo.addManager(mia.id(), ward.id());

        benches = inventoryRepo
                .create(lender.id(), "Bierbänke", InventoryType.INTERNAL, true)
                .id();
        for (int i = 1; i <= 4; i++) inventoryRepo.createItem(benches, "MB-" + i, "Bank", null, null);
        radios = inventoryRepo
                .create(lender.id(), "Funk", InventoryType.INTERNAL, true)
                .id();
        inventoryRepo.createItem(radios, "MF-1", "Funkgerät", null, null);
        shares.setInventoryShare(
                lender.id(),
                LendingAudience.MEMBERS,
                benches,
                ShareScope.ALL_PARTNERS,
                ShareGrant.GRANT,
                List.of(),
                null);
        shares.setInventoryShare(lender.id(), radios, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of());
        terms.set(
                lender.id(),
                LendingAudience.MEMBERS,
                ShareLevel.INVENTORY,
                benches,
                new TermsChange(null, null, null, 200, "Abholung am Gerätehaus", 2, null, null, null));
    }

    @AfterAll
    static void cleanup() {
        query("DELETE FROM lending_request WHERE owning_station_uid = :uid::uuid;")
                .single(call().bind("uid", lender.uid().toString()))
                .delete();
        stationRepo.delete(lender.id());
        stationRepo.delete(elsewhere.id());
    }

    /** A loan stored without the member's name, as loans were before, shows the name the member is called by now. */
    @Test
    void aLoanStoredWithoutTheNameShowsTheMembersName() {
        var loan = service.checkout(listOf(ben, DAY.plusDays(40), benches, 1));
        query("UPDATE lending_request SET borrower_name = '' WHERE id = :id;")
                .single(call().bind("id", loan.id()))
                .update();
        var stored = requests.findRequestById(loan.id()).orElseThrow();

        assertEquals("", stored.borrowerName());
        assertEquals("Member Loan", loans.borrowerName(stored, lender.id()));
    }

    private static StationMember member(Station station, String mail) {
        var account = accountRepo.create(mail, "Member", "Loan");
        return stationMemberRepo.create(station.id(), account.id());
    }

    private static void refusedWith(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    /** A list of the member's own with the days given and the lines asked for, each line named as the member saw it. */
    private static CartOwner listOf(StationMember member, LocalDate first, int inventoryId, int quantity) {
        var owner = CartOwner.member(lender.id(), member.id());
        lists.clear(owner);
        lists.setDetails(owner, first, first.plusDays(1), "Zeltlager", "Bitte früh");
        lists.addLine(owner, lender.uid(), inventoryId, null, null, null, quantity, "Alter Name", "", null);
        return owner;
    }

    @Test
    void aSentListBecomesARequestWithTheMembersPricesAndTheStationsNames() {
        var owner = listOf(mia, DAY, benches, 2);

        var loan = service.checkout(owner);

        assertEquals(LendingStatus.REQUESTED, loan.status());
        assertEquals(BorrowerKind.MEMBER, loan.borrowerKind());
        assertEquals(mia.id(), loan.borrowerMemberId());
        assertEquals(
                "Member Loan", loan.borrowerName(), "the account's name, as the member keeps no name of their own");
        assertEquals("Member Loan", loans.borrowerName(loan, lender.id()));
        assertEquals(400, loan.estimateCents());
        assertEquals(
                List.of(new OwnLoanLine(
                        "Bierbänke",
                        2,
                        LinePrice.of(PriceUnit.PER_RENTAL, 200, "Abholung am Gerätehaus"),
                        new PriceCover(200, List.of(new PriceCover.CoverPart(PriceUnit.PER_RENTAL, 1, 200))))),
                service.lines(lender.id(), mia.id(), loan.id()));
        assertTrue(service.messages(lender.id(), mia.id(), loan.id()).stream()
                .anyMatch(message ->
                        message.message().equals("Bitte früh") && message.senderKind() == SenderKind.MEMBER));
        assertEquals(List.of(), lists.lines(owner));
    }

    @Test
    void sendingAsksAgainWhatTheMembersAreOfferedAndHowMuchOneRequestMay() {
        var tooMany = listOf(ben, DAY.plusDays(5), benches, 3);
        refusedWith(FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST, () -> service.checkout(tooMany));
        assertEquals(1, lists.lines(tooMany).size());
        assertTrue(lists.claimSending(tooMany));
        lists.releaseSending(tooMany);
        refusedWith(
                FederationRefusal.LENDING_NOT_OFFERED_TO_MEMBERS,
                () -> service.checkout(listOf(ben, DAY.plusDays(5), radios, 1)));
        var empty = CartOwner.member(lender.id(), ben.id());
        lists.clear(empty);
        refusedWith(FederationRefusal.LENDING_CART_EMPTY, () -> service.checkout(empty));
        lists.addLine(empty, lender.uid(), benches, null, null, null, 1, "Bank", "", null);
        refusedWith(FederationRefusal.LENDING_FIRST_DAY_MISSING, () -> service.checkout(empty));
        lists.clear(empty);
    }

    @Test
    void theStationLendsToAMemberApprovedWithPiecesSetAside() {
        var loan = service.lendToMember(
                lender.id(),
                ben.id(),
                new MemberLoanDraft(
                        ward.id(),
                        DAY.plusDays(10),
                        null,
                        "Ausflug",
                        List.of(new MemberLoanLine(benches, null, null, 2))));

        assertEquals(LendingStatus.APPROVED, loan.status());
        assertEquals("Member Loan", loan.borrowerName(), "the account's name, as the member keeps none of their own");
        var line = requests.findItemsByRequest(loan.id()).getFirst();
        assertEquals(2, requests.findAssignedItems(line.id()).size());
        refusedWith(
                FederationRefusal.LENDING_BORROWER_NOT_A_MEMBER_HERE,
                () -> service.lendToMember(
                        lender.id(),
                        ben.id(),
                        new MemberLoanDraft(
                                stranger.id(),
                                DAY.plusDays(10),
                                null,
                                null,
                                List.of(new MemberLoanLine(benches, null, null, 1)))));
        refusedWith(
                FederationRefusal.LENDING_PERIOD_TOO_LONG,
                () -> service.lendToMember(
                        lender.id(),
                        ben.id(),
                        new MemberLoanDraft(
                                ward.id(),
                                DAY.plusDays(40),
                                DAY.plusDays(54),
                                null,
                                List.of(new MemberLoanLine(benches, null, null, 1)))));
        refusedWith(
                FederationRefusal.LENDING_NOT_OFFERED_TO_MEMBERS,
                () -> service.lendToMember(
                        lender.id(),
                        ben.id(),
                        new MemberLoanDraft(
                                ward.id(),
                                DAY.plusDays(10),
                                null,
                                null,
                                List.of(new MemberLoanLine(radios, null, null, 1)))));
        refusedWith(
                FederationRefusal.LENDING_LOAN_NOT_FREE,
                () -> service.lendToMember(
                        lender.id(),
                        ben.id(),
                        new MemberLoanDraft(
                                mia.id(),
                                DAY.plusDays(10),
                                null,
                                null,
                                List.of(new MemberLoanLine(benches, null, null, 3)))));
    }

    @Test
    void aMemberReachesTheirOwnLoansAndThoseOfThePeopleInTheirCareOnly() {
        var mine = service.checkout(listOf(mia, DAY.plusDays(20), benches, 1));
        var wards = service.lendToMember(
                lender.id(),
                ben.id(),
                new MemberLoanDraft(
                        ward.id(), DAY.plusDays(21), null, null, List.of(new MemberLoanLine(benches, null, null, 1))));

        var reached = service.ownLoans(lender.id(), mia.id()).stream()
                .map(loan -> loan.id())
                .toList();
        assertTrue(reached.containsAll(List.of(mine.id(), wards.id())));
        assertEquals(
                wards.id(), service.ownLoan(lender.id(), mia.id(), wards.id()).id());
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> service.ownLoan(lender.id(), ben.id(), mine.id()));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> service.ownLoan(elsewhere.id(), mia.id(), mine.id()));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> service.withdraw(lender.id(), ben.id(), mine.id()));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> service.sendMessage(lender.id(), ben.id(), mine.id(), "Hallo"));
        refusedWith(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> service.ownLoan(lender.id(), ward.id(), mine.id()));
        for (Executable call : List.<Executable>of(
                () -> service.messages(lender.id(), ben.id(), mine.id()),
                () -> service.messages(elsewhere.id(), mia.id(), mine.id()),
                () -> service.documents(lender.id(), ben.id(), mine.id()),
                () -> service.documents(elsewhere.id(), mia.id(), mine.id()),
                () -> service.document(lender.id(), ben.id(), mine.id(), 1),
                () -> service.document(elsewhere.id(), mia.id(), mine.id(), 1),
                () -> service.lines(lender.id(), ben.id(), mine.id()))) {
            refusedWith(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS, call);
        }
    }

    @Test
    void aMemberWithdrawsWhileNobodyAnsweredAndWritesToTheStation() {
        var loan = service.checkout(listOf(mia, DAY.plusDays(30), benches, 1));

        refusedWith(
                FederationRefusal.LENDING_MESSAGE_NEEDS_TEXT,
                () -> service.sendMessage(lender.id(), mia.id(), loan.id(), " "));
        var written = service.sendMessage(lender.id(), mia.id(), loan.id(), " Wann kann ich abholen? ");
        assertEquals("Wann kann ich abholen?", written.message());
        assertEquals(SenderKind.MEMBER, written.senderKind());

        assertEquals(
                LendingStatus.DECLINED,
                service.withdraw(lender.id(), mia.id(), loan.id()).status());
        refusedWith(
                FederationRefusal.LENDING_STEP_NOT_ALLOWED, () -> service.withdraw(lender.id(), mia.id(), loan.id()));
        var approved = service.lendToMember(
                lender.id(),
                ben.id(),
                new MemberLoanDraft(
                        mia.id(), DAY.plusDays(31), null, null, List.of(new MemberLoanLine(benches, null, null, 1))));
        refusedWith(
                FederationRefusal.LENDING_STEP_NOT_ALLOWED,
                () -> service.withdraw(lender.id(), mia.id(), approved.id()));
    }
}
