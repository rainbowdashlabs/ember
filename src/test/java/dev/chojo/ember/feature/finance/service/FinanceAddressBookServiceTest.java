/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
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

import java.util.List;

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
                new FinanceAddressBookRepository(), access, new PaymentCodeService(), financeChanges());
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
        assertTrue(book.counterparties(session).stream().anyMatch(entry -> entry.id() == supplier.id()));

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
            assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> book.counterparties(outsider));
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
        assertEquals(IBAN, book.bankOfMember(checked).orElseThrow().iban());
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
                book.memberBanks(stationSession(keeper)).stream()
                        .map(b -> b.memberId())
                        .toList());
        assertRefused(FinanceRefusal.KEEPS_NO_BOOKS, () -> book.memberBanks(stationSession(viewer)));
        book.deleteMemberBank(stationSession(keeper), checked);
        assertTrue(book.bankOfMember(checked).isEmpty());
    }

    private static RestrictionAudience only(StationMember who) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(who.id()), RestrictionMode.AND);
    }
}
