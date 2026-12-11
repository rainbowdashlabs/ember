/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.StorageRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.DomainEventHandler;
import dev.chojo.ember.event.events.MemberBankChanged;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** The address book and members' bank details, and who reads and changes them. */
class FinanceAddressBookServiceTest extends RepositoryTestBase {
    private static final String IBAN = "DE89370400440532013000";
    private static FinanceAddressBookService book;
    private static FinanceAddressBookGuards guards;
    private static FinanceBankReads reads;
    private static final List<MemberBankChanged> noticed = new ArrayList<>();
    private static FinanceAccount fundAccount;
    private static FinanceFund youth;
    private static FinanceCategory gear;
    private static Account fundKeeperAccount;
    private static Account otherKeeperAccount;
    private static StationMember fundKeeper;
    private static StationMember otherKeeper;

    private static Station station;
    private static Station otherStation;
    private static Account keeperAccount;
    private static Account memberAccount;
    private static Account viewerAccount;
    private static Account strangerAccount;
    private static StationMember keeper;
    private static StationMember member;
    private static StationMember viewer;
    private static StationMember stranger;
    private static StationMember strangerKeeper;

    @BeforeAll
    static void setup() {
        var accounts = new FinanceAccountRepository();
        var access = new FinanceAccessService(
                accounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        book = new FinanceAddressBookService(
                new FinanceAddressBookRepository(),
                access,
                new PaymentCodeService(),
                financeChanges(),
                new DomainEventBus(Set.of(new DomainEventHandler<MemberBankChanged>() {
                    @Override
                    public Class<MemberBankChanged> eventType() {
                        return MemberBankChanged.class;
                    }

                    @Override
                    public void handle(MemberBankChanged event) {
                        noticed.add(event);
                    }
                })));
        reads = financeBankReads();
        guards = new FinanceAddressBookGuards(financeAccess(), new FinanceAddressBookRepository(), stationMemberRepo);
        var setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                accounts,
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        station = stationRepo.create("Finance Address Book Station");
        otherStation = stationRepo.create("Finance Address Book Other");
        keeperAccount = accountRepo.create("book-keeper@test.com", "Karla", "Keeper");
        memberAccount = accountRepo.create("book-member@test.com", "Mia", "Member");
        viewerAccount = accountRepo.create("book-viewer@test.com", "Vic", "Viewer");
        strangerAccount = accountRepo.create("book-stranger@test.com", "Stan", "Stranger");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        member = stationMemberRepo.create(station.id(), memberAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        stranger = stationMemberRepo.create(otherStation.id(), strangerAccount.id());
        strangerKeeper = stranger;
        fundKeeperAccount = accountRepo.create("book-fund@test.com", "Fiona", "Fund");
        otherKeeperAccount = accountRepo.create("book-other@test.com", "Otto", "Other");
        fundKeeper = stationMemberRepo.create(station.id(), fundKeeperAccount.id());
        otherKeeper = stationMemberRepo.create(station.id(), otherKeeperAccount.id());
        var holder = setup.createHolder(
                station.id(),
                new HolderDraft("Verein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        setup.createAccount(
                station.id(),
                new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false),
                only(keeper),
                only(viewer),
                SYSTEM_ACTOR);
        fundAccount = setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Giro", AccountKind.BANK, null, null, null, false),
                        only(otherKeeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .account();
        gear = new FinanceCategoryRepository()
                .create(station.id(), new CategoryDraft(null, "Material", CategoryDirection.EXPENSE));
        var fundRepo = new FinanceFundRepository();
        youth = new FinanceFundService(
                        fundRepo,
                        accounts,
                        new FinanceHolderRepository(),
                        new FinanceBookingRepository(),
                        access,
                        restrictionService,
                        financeChanges())
                .create(
                        fundAccount,
                        new FundDraft("Jugend", holder.id(), null),
                        only(fundKeeper),
                        RestrictionAudience.empty(),
                        SYSTEM_ACTOR)
                .fund();
        var otherHolder = setup.createHolder(
                otherStation.id(),
                new HolderDraft("Fremd", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        setup.createAccount(
                otherStation.id(),
                new AccountDraft(otherHolder.id(), "Fremd", AccountKind.CASH, null, null, null, false),
                only(strangerKeeper),
                RestrictionAudience.empty(),
                SYSTEM_ACTOR);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(memberAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(strangerAccount.id());
        accountRepo.delete(fundKeeperAccount.id());
        accountRepo.delete(otherKeeperAccount.id());
    }

    /** A bookkeeper keeps the address book; IBAN and BIC are checked and stored compact. */
    @Test
    void aBookkeeperKeepsTheAddressBook() {
        var session = stationSession(keeper);
        var supplier = book.create(
                session,
                new CounterpartyDraft(" Ausrüster ", "de89 3704 0044 0532 0130 00", "cobadeff xxx", null, " ", null));

        assertEquals("Ausrüster", supplier.name());
        assertEquals(IBAN, supplier.iban());
        assertEquals("COBADEFFXXX", supplier.bic());
        assertNull(supplier.email());
        var changed = book.update(
                guards.requireCounterparty(session, supplier.id()),
                new CounterpartyDraft("Ausrüster GmbH", null, null, "Weg 1", "a@b.de", "Rabatt"),
                SYSTEM_ACTOR);
        assertNull(changed.iban());
        assertEquals("Rabatt", changed.note());
        assertTrue(book.setArchived(changed, true, SYSTEM_ACTOR).archived());
        assertTrue(reads.counterparties(session).stream().anyMatch(entry -> entry.id() == supplier.id()));

        assertRefused(FinanceRefusal.PAYEE_WITHOUT_IBAN, () -> book.counterpartyCode(changed, null, null));
        book.delete(changed, SYSTEM_ACTOR);
        assertRefused(FinanceRefusal.COUNTERPARTY_NOT_HERE, () -> guards.requireCounterparty(session, supplier.id()));
    }

    /** Missing, overlong and malformed values are refused rather than failing. */
    @Test
    void wrongEntriesAreRefused() {
        var session = stationSession(keeper);

        assertRefused(
                FinanceRefusal.COUNTERPARTY_NAME_MISSING,
                () -> book.create(session, new CounterpartyDraft(null, null, null, null, null, null)));
        assertRefused(
                FinanceRefusal.COUNTERPARTY_NAME_MISSING,
                () -> book.create(session, new CounterpartyDraft(" ", null, null, null, null, null)));
        assertRefused(
                FinanceRefusal.FINANCE_TEXT_TOO_LONG,
                () -> book.create(session, new CounterpartyDraft("x".repeat(201), null, null, null, null, null)));
        assertRefused(
                FinanceRefusal.IBAN_NOT_VALID,
                () -> book.create(session, new CounterpartyDraft("X", "DE00", null, null, null, null)));
        assertRefused(
                FinanceRefusal.BIC_NOT_VALID,
                () -> book.create(session, new CounterpartyDraft("X", null, "COBADEFFXXXX", null, null, null)));
        assertRefused(
                FinanceRefusal.BANK_HOLDER_MISSING, () -> book.saveOwnBank(stationSession(member), null, IBAN, null));
        assertRefused(FinanceRefusal.IBAN_NOT_VALID, () -> book.saveOwnBank(stationSession(member), "Mia", null, null));
    }

    /**
     * Nobody but the people who keep the books of an account reaches the address book: not a viewer, not a
     * finance manager keeping no books, not a member; and an entry of another station is not here.
     */
    @Test
    void onlyBookkeepersReachTheAddressBook() {
        var entry =
                book.create(stationSession(keeper), new CounterpartyDraft("Lieferant", IBAN, null, null, null, null));
        var foreign = book.create(
                stationSession(strangerKeeper), new CounterpartyDraft("Fremd", IBAN, null, null, null, null));

        for (var outsider :
                List.of(stationSession(viewer), stationSession(member, StationPermission.FINANCE_MANAGER))) {
            assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> reads.counterparties(outsider));
            assertRefused(
                    FinanceRefusal.KEEPS_NO_BOOKS,
                    () -> book.create(outsider, new CounterpartyDraft("X", null, null, null, null, null)));
            assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> guards.requireCounterparty(outsider, entry.id()));
            assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> guards.requireMember(outsider, member.id()));
        }
        assertRefused(
                FinanceRefusal.COUNTERPARTY_NOT_HERE,
                () -> guards.requireCounterparty(stationSession(keeper), foreign.id()));
        assertRefused(
                FinanceRefusal.MEMBER_NOT_HERE, () -> guards.requireMember(stationSession(keeper), stranger.id()));
        book.delete(entry, SYSTEM_ACTOR);
        book.delete(foreign, SYSTEM_ACTOR);
    }

    /** A payment code is a PNG; an amount of zero or beyond what a transfer carries is refused. */
    @Test
    void aPaymentCodeIsDrawn() {
        var supplier =
                book.create(stationSession(keeper), new CounterpartyDraft("Lieferant", IBAN, null, null, null, null));

        var png = book.counterpartyCode(supplier, 1999L, "Rechnung 42");

        assertEquals('P', png[1]);
        assertEquals('N', png[2]);
        assertRefused(FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE, () -> book.counterpartyCode(supplier, 0L, null));
        assertRefused(
                FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH, () -> book.counterpartyCode(supplier, 100_000_000_000L, null));
        book.delete(supplier, SYSTEM_ACTOR);
    }

    /**
     * A member enters their own bank details, a bookkeeper reads them and draws a code, and a bookkeeper may
     * also enter and remove them for a member.
     */
    @Test
    void bankDetailsAreKeptByTheMemberOrForThem() {
        var memberSession = stationSession(member);
        assertTrue(book.ownBank(memberSession).isEmpty());

        var saved = book.saveOwnBank(memberSession, "Mia Member", "DE89 3704 0044 0532 0130 00", " ");

        assertNull(saved.bic());
        int checked = guards.requireMember(stationSession(keeper), member.id());
        assertEquals(
                IBAN,
                reads.memberBank(stationSession(keeper), checked).orElseThrow().iban());
        assertEquals((byte) 0x89, book.memberCode(checked, null, null)[0]);
        book.deleteOwnBank(memberSession);
        assertFalse(book.ownBank(memberSession).isPresent());
        assertRefused(FinanceRefusal.PAYEE_WITHOUT_IBAN, () -> book.memberCode(checked, null, null));

        assertEquals(
                "Mutter",
                book.saveMemberBank(stationSession(keeper), checked, "Mutter", IBAN, "COBADEFF")
                        .accountHolder());
        assertEquals("COBADEFF", book.ownBank(memberSession).orElseThrow().bic());
        assertEquals(
                List.of(member.id()),
                reads.memberBanks(stationSession(keeper)).stream()
                        .map(b -> b.memberId())
                        .toList());
        assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> reads.memberBanks(stationSession(viewer)));
        book.deleteMemberBank(stationSession(keeper), checked);
        assertTrue(reads.memberBank(stationSession(keeper), checked).isEmpty());
    }

    /**
     * Whoever keeps the books of a fund reads the names of the address book and changes none of it; the bank details,
     * address and payment code of an entry come to them only for a payee of their fund, and each such read is
     * recorded, also the payment code of an invoice, while a bookkeeper of a whole account reads unrecorded. While the
     * station is being moved, a read that would be recorded is refused.
     */
    @Test
    void aFundBookkeeperReadsTheBankDetailsOfPayeesOnly() {
        var keeperSession = stationSession(keeper);
        var payee =
                book.create(keeperSession, new CounterpartyDraft("Zeltverleih", IBAN, null, "Weg 2", null, "Rabatt"));
        var other = book.create(keeperSession, new CounterpartyDraft("Bäckerei", IBAN, null, null, null, null));
        payOn(payee.id(), null);
        var fundSession = stationSession(fundKeeper);

        var listed = reads.counterparties(fundSession).stream()
                .filter(entry -> entry.id() == payee.id())
                .findFirst()
                .orElseThrow();
        var read = reads.counterparty(fundSession, guards.requireCounterparty(fundSession, payee.id()));

        assertEquals("", listed.iban(), "a payee's IBAN reads empty in the list");
        assertNull(
                reads.counterparties(fundSession).stream()
                        .filter(entry -> entry.id() == other.id())
                        .findFirst()
                        .orElseThrow()
                        .iban(),
                "anybody else's reads as none");
        assertEquals("", listed.address());
        assertEquals("", listed.note());
        assertEquals(IBAN, read.iban());
        assertEquals("Rabatt", read.note());
        assertRefused(
                FinanceRefusal.COUNTERPARTY_NOT_HERE,
                () -> reads.counterparty(fundSession, guards.requireCounterparty(fundSession, other.id())));
        assertRefused(
                FinanceRefusal.COUNTERPARTY_NOT_HERE,
                () -> reads.requireCounterpartyCode(fundSession, guards.requireCounterparty(fundSession, other.id())));
        var bare = book.create(keeperSession, new CounterpartyDraft("Ohne Konto", null, null, null, null, null));
        assertRefused(FinanceRefusal.COUNTERPARTY_NOT_HERE, () -> reads.requireCounterpartyCode(fundSession, bare));
        book.delete(bare, SYSTEM_ACTOR);
        assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> guards.requireCounterpartyToChange(fundSession, payee.id()));
        assertRefused(
                FinanceRefusal.KEEPS_NO_BOOKS,
                () -> book.create(fundSession, new CounterpartyDraft("X", null, null, null, null, null)));
        var viewed = new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.COUNTERPARTY, payee.id()).stream()
                        .filter(change -> change.action() == ChangeAction.VIEWED)
                        .toList();
        assertEquals(1, viewed.size(), viewed::toString);
        assertTrue(reads.counterparty(keeperSession, payee).iban() != null);
        assertEquals(
                1,
                new FinanceChangeRepository()
                        .ofSubject(station.id(), ChangeSubject.COUNTERPARTY, payee.id()).stream()
                                .filter(change -> change.action() == ChangeAction.VIEWED)
                                .count(),
                "a whole account's bookkeeper reads without a record");
        reads.invoiceCodeRead(fundSession, payee.id(), null, payee.name());
        reads.invoiceCodeRead(keeperSession, payee.id(), null, payee.name());
        assertEquals(
                2, viewedCounterparty(payee.id()), "the fund bookkeeper's invoice code is recorded, not the keeper's");
        stationRepo.markReadOnlyForTransfer(station.id());
        try {
            assertRefused(StorageRefusal.STATION_READ_ONLY_FOR_TRANSFER, () -> reads.counterparty(fundSession, payee));
            assertEquals(IBAN, reads.counterparty(keeperSession, payee).iban(), "an unrecorded read stays open");
        } finally {
            stationRepo.clearReadOnlyForTransfer(station.id());
        }
        assertEquals(2, viewedCounterparty(payee.id()));
        book.delete(payee, SYSTEM_ACTOR);
        book.delete(other, SYSTEM_ACTOR);
    }

    private static long viewedCounterparty(int counterpartyId) {
        return new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.COUNTERPARTY, counterpartyId).stream()
                        .filter(change -> change.action() == ChangeAction.VIEWED)
                        .count();
    }

    /**
     * Whoever keeps the books of a fund lists the bank details of their payees by name only and reads a payee's in
     * full, recorded; a member who is no payee stays out of reach, and changing a member's bank details takes the
     * books of a whole account. A recorded read goes once its time is up, the changes stay.
     */
    @Test
    void aFundBookkeeperReadsMembersBankDetailsOfPayeesOnly() {
        book.saveOwnBank(stationSession(member), "Mia Member", IBAN, null);
        book.saveOwnBank(stationSession(viewer), "Vic Viewer", IBAN, null);
        payOn(null, member.id());
        var fundSession = stationSession(fundKeeper);

        var listed = reads.memberBanks(fundSession);

        assertEquals(
                List.of(member.id()),
                listed.stream().map(MemberBankDetails::memberId).toList());
        assertEquals("", listed.getFirst().iban());
        assertEquals(
                IBAN, reads.memberBank(fundSession, member.id()).orElseThrow().iban());
        assertRefused(FinanceRefusal.MEMBER_NOT_HERE, () -> reads.memberBank(fundSession, viewer.id()));
        assertRefused(FinanceRefusal.MEMBER_NOT_HERE, () -> reads.requireMemberCode(fundSession, viewer.id()));
        assertRefused(FinanceRefusal.MEMBER_NOT_HERE, () -> reads.requireMemberCode(fundSession, keeper.id()));
        assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> guards.requireMemberToChange(fundSession, member.id()));
        var viewed = new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.MEMBER_BANK, member.id()).stream()
                        .filter(change -> change.action() == ChangeAction.VIEWED)
                        .toList();
        assertEquals(1, viewed.size(), viewed::toString);
        assertEquals(member.id(), viewed.getFirst().subjectMemberId());
        reads.forgetOldReads();
        assertEquals(1, viewedOf(member.id()), "a read of today is kept");
        financeChanges().forgetReadsBefore(Instant.now().plusSeconds(60));
        assertEquals(0, viewedOf(member.id()), "a read past its time is removed");
        assertFalse(
                new FinanceChangeRepository()
                        .ofSubject(station.id(), ChangeSubject.MEMBER_BANK, member.id())
                        .isEmpty(),
                "the changes of the bank details stay");
        book.deleteOwnBank(stationSession(member));
        book.deleteOwnBank(stationSession(viewer));
    }

    /**
     * Changing a member's bank details for them notifies, with the new IBAN masked; the member's own change does
     * not.
     */
    @Test
    void aBankChangeForAMemberIsNoticed() {
        noticed.clear();
        book.saveOwnBank(stationSession(member), "Mia Member", IBAN, null);
        assertTrue(noticed.isEmpty());

        book.saveMemberBank(stationSession(keeper), member.id(), "Mutter", IBAN, null);
        book.deleteMemberBank(stationSession(keeper), member.id());

        assertEquals(2, noticed.size(), noticed::toString);
        assertEquals(member.id(), noticed.getFirst().memberId());
        assertEquals(keeper.id(), noticed.getFirst().actorMemberId());
        assertEquals(FinanceChangeLog.masked(IBAN), noticed.getFirst().maskedIban());
        assertNull(noticed.get(1).maskedIban());
        book.deleteMemberBank(stationSession(keeper), member.id());
        assertEquals(2, noticed.size(), "removing nothing notifies nobody");
    }

    private static long viewedOf(int memberId) {
        return new FinanceChangeRepository()
                .ofSubject(station.id(), ChangeSubject.MEMBER_BANK, memberId).stream()
                        .filter(change -> change.action() == ChangeAction.VIEWED)
                        .count();
    }

    private static void payOn(Integer counterpartyId, Integer memberId) {
        new FinanceBookingRepository()
                .create(new FinanceBooking(
                        0,
                        station.id(),
                        fundAccount.id(),
                        youth.id(),
                        2026,
                        new FinanceBookingRepository().nextNumber(fundAccount.id(), 2026),
                        LocalDate.of(2026, 3, 1),
                        -500,
                        gear.id(),
                        counterpartyId,
                        memberId,
                        "",
                        "",
                        null,
                        null,
                        Instant.EPOCH,
                        Instant.EPOCH));
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}
