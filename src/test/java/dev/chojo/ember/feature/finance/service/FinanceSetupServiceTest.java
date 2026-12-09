/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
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

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/** Setting up holders and accounts, and what each member may then do on an account. */
class FinanceSetupServiceTest extends RepositoryTestBase {
    private static final FinanceAccountRepository financeAccounts = new FinanceAccountRepository();
    private static FinanceSetupService setup;
    private static FinanceAccessService access;

    private static Station station;
    private static Station otherStation;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account strangerAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember stranger;
    private static FinanceHolder holder;

    @BeforeAll
    static void setup() {
        setup = new FinanceSetupService(
                new FinanceHolderRepository(),
                financeAccounts,
                new FinanceBookingRepository(),
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        access = new FinanceAccessService(
                financeAccounts, new FinanceFundRepository(), restrictionService, new FinanceBudgetRepository());
        station = stationRepo.create("Finance Setup Station");
        otherStation = stationRepo.create("Finance Other Station");
        keeperAccount = accountRepo.create("setup-keeper@test.com", "Kai", "Keeper");
        viewerAccount = accountRepo.create("setup-viewer@test.com", "Vera", "Viewer");
        strangerAccount = accountRepo.create("setup-stranger@test.com", "Sam", "Stranger");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        stranger = stationMemberRepo.create(otherStation.id(), strangerAccount.id());
        holder = setup.createHolder(
                station.id(),
                new HolderDraft("  Förderverein  ", " ", null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(strangerAccount.id());
    }

    /** A holder's name and texts are trimmed, and blank texts are stored as missing. */
    @Test
    void aHolderIsTrimmed() {
        assertEquals("Förderverein", holder.name());
        assertEquals("", holder.address());
        assertNull(holder.taxNumber());
        assertEquals(List.of(holder), setup.holders(station.id()));
        assertEquals(holder, setup.findHolder(holder.id()).orElseThrow());
    }

    /**
     * Whether a holder is liable to VAT: a new one is not unless the draft says so, a change that sets it is stored,
     * and a change that leaves it out keeps what is stored.
     */
    @Test
    void aChangeLeavingOutTheVatLiabilityKeepsIt() {
        var created = setup.createHolder(
                station.id(),
                new HolderDraft("Kegelkasse", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        try {
            assertFalse(created.vatLiable());
            var liable = setup.updateHolder(
                    created.id(),
                    new HolderDraft("Kegelkasse", null, null, null, null, null, null, null, null, null, null, true),
                    SYSTEM_ACTOR);
            assertTrue(liable.vatLiable());
            var kept = setup.updateHolder(
                    created.id(),
                    new HolderDraft("Kegelkasse", null, null, null, null, null, null, null, null, null, null),
                    SYSTEM_ACTOR);
            assertTrue(kept.vatLiable());
            assertFalse(setup.updateHolder(
                            created.id(),
                            new HolderDraft(
                                    "Kegelkasse", null, null, null, null, null, null, null, null, null, null, false),
                            SYSTEM_ACTOR)
                    .vatLiable());
        } finally {
            setup.deleteHolder(created.id(), SYSTEM_ACTOR);
        }
    }

    /** A holder needs a name. */
    @Test
    void aHolderWithoutANameIsRefused() {
        assertRefused(
                FinanceRefusal.HOLDER_NAME_MISSING,
                () -> setup.createHolder(
                        station.id(),
                        new HolderDraft(" ", null, null, null, null, null, null, null, null, null, null),
                        SYSTEM_ACTOR));
    }

    /**
     * An assessment period is saved with both years, a single year as the same first and last year; one year alone
     * or a last year before the first is refused before anything is stored.
     */
    @Test
    void anAssessmentPeriodNeedsBothYearsInOrder() {
        assertRefused(
                FinanceRefusal.EXEMPTION_PERIOD_INVALID,
                () -> setup.createHolder(
                        station.id(),
                        new HolderDraft("Nur von", null, null, null, null, null, 2022, null, null, null, null),
                        SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.EXEMPTION_PERIOD_INVALID,
                () -> setup.createHolder(
                        station.id(),
                        new HolderDraft("Nur bis", null, null, null, null, null, null, 2024, null, null, null),
                        SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.EXEMPTION_PERIOD_INVALID,
                () -> setup.updateHolder(
                        holder.id(),
                        new HolderDraft("Förderverein", null, null, null, null, null, 2024, 2022, null, null, null),
                        SYSTEM_ACTOR));

        var period = setup.createHolder(
                station.id(),
                new HolderDraft("Zeitraum", null, null, null, null, null, 2022, 2024, null, null, null),
                SYSTEM_ACTOR);
        assertEquals(2022, period.exemptionPeriodFrom());
        assertEquals(2024, period.exemptionPeriodTo());
        setup.deleteHolder(period.id(), SYSTEM_ACTOR);
    }

    /**
     * A notice date needs the kind of notice, a finding under § 60a AO takes no assessment period, and a kind without
     * a date is not kept.
     */
    @Test
    void aNoticeDateNeedsItsKind() {
        var day = LocalDate.of(2025, 3, 1);
        assertRefused(
                FinanceRefusal.EXEMPTION_KIND_MISSING,
                () -> setup.createHolder(
                        station.id(),
                        new HolderDraft("Ohne Art", null, null, null, null, day, null, null, null, null, null),
                        SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.EXEMPTION_PERIOD_NOT_FOR_FINDING,
                () -> setup.createHolder(
                        station.id(),
                        new HolderDraft(
                                "Feststellung mit Zeitraum",
                                null,
                                null,
                                null,
                                ExemptionKind.SEPARATE_FINDING_60A,
                                day,
                                2022,
                                2024,
                                null,
                                null,
                                null),
                        SYSTEM_ACTOR));

        var withoutDate = setup.createHolder(
                station.id(),
                new HolderDraft(
                        "Art ohne Datum",
                        null,
                        null,
                        null,
                        ExemptionKind.TAX_ASSESSMENT_ANNEX,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null),
                SYSTEM_ACTOR);
        assertNull(withoutDate.exemptionKind());
        setup.deleteHolder(withoutDate.id(), SYSTEM_ACTOR);
    }

    /** A holder is changed, and one with accounts is not removed. */
    @Test
    void aHolderWithAccountsStays() {
        var other = setup.createHolder(
                station.id(),
                new HolderDraft("Jugend", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        var renamed = setup.updateHolder(
                other.id(),
                new HolderDraft("Jugendfeuerwehr", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        assertEquals("Jugendfeuerwehr", renamed.name());
        var account =
                setup.createAccount(station.id(), cash(other.id(), "Jugendkasse"), nobody(), nobody(), SYSTEM_ACTOR);

        assertRefused(FinanceRefusal.HOLDER_STILL_HOLDS_ACCOUNTS, () -> setup.deleteHolder(other.id(), SYSTEM_ACTOR));

        setup.deleteAccount(account.account().id(), SYSTEM_ACTOR);
        setup.deleteHolder(other.id(), SYSTEM_ACTOR);
        assertTrue(setup.findHolder(other.id()).isEmpty());
        assertRefused(
                FinanceRefusal.HOLDER_NOT_HERE,
                () -> setup.updateHolder(
                        other.id(),
                        new HolderDraft("x", null, null, null, null, null, null, null, null, null, null),
                        SYSTEM_ACTOR));
    }

    /** A bank account keeps its IBAN compact; a cash box drops the bank values it was sent. */
    @Test
    void bankValuesBelongToBankAccountsOnly() {
        var bank = setup.createAccount(
                station.id(),
                new AccountDraft(
                        holder.id(),
                        "Giro",
                        AccountKind.BANK,
                        "DE89 3704 0044 0532 0130 00",
                        " COBADEFFXXX ",
                        " ",
                        false),
                nobody(),
                nobody(),
                SYSTEM_ACTOR);
        assertEquals("DE89370400440532013000", bank.account().iban());
        assertEquals("COBADEFFXXX", bank.account().bic());
        assertNull(bank.account().bankName());

        var cash = setup.updateAccount(
                station.id(),
                bank.account().id(),
                new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, "DE89370400440532013000", "X", "Y", false),
                nobody(),
                nobody(),
                SYSTEM_ACTOR);
        assertNull(cash.account().iban());
        assertNull(cash.account().bic());
        setup.deleteAccount(bank.account().id(), SYSTEM_ACTOR);
    }

    /** A mistyped IBAN, a blank name and a holder of another station are refused. */
    @Test
    void wrongAccountValuesAreRefused() {
        var foreign = setup.createHolder(
                otherStation.id(),
                new HolderDraft("Fremd", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);

        assertRefused(
                FinanceRefusal.IBAN_NOT_VALID,
                () -> setup.createAccount(
                        station.id(),
                        new AccountDraft(
                                holder.id(), "Giro", AccountKind.BANK, "DE89370400440532013001", null, null, false),
                        nobody(),
                        nobody(),
                        SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.ACCOUNT_NAME_MISSING,
                () -> setup.createAccount(station.id(), cash(holder.id(), " "), nobody(), nobody(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.ACCOUNT_HOLDER_NOT_HERE,
                () -> setup.createAccount(station.id(), cash(foreign.id(), "Kasse"), nobody(), nobody(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.ACCOUNT_AUDIENCE_ELSEWHERE,
                () -> setup.createAccount(
                        station.id(), cash(holder.id(), "Kasse"), only(stranger), nobody(), SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> setup.updateAccount(
                        station.id(), Integer.MAX_VALUE, cash(holder.id(), "Kasse"), nobody(), nobody(), SYSTEM_ACTOR));
    }

    /**
     * Bookkeepers book and read, viewers read, everybody else sees nothing; an account naming nobody is closed
     * to everybody.
     */
    @Test
    void accessFollowsTheAccountsAudiences() {
        var shared = setup.createAccount(
                station.id(), cash(holder.id(), "Shared"), only(keeper), only(viewer), SYSTEM_ACTOR);
        var closed = setup.createAccount(station.id(), cash(holder.id(), "Closed"), nobody(), nobody(), SYSTEM_ACTOR);
        int sharedId = shared.account().id();

        assertEquals(List.of(keeper.id()), shared.bookkeepers().memberIds());
        assertEquals(AccountAccess.BOOKKEEPER, access.accessOf(shared.account(), keeper.id()));
        assertEquals(AccountAccess.VIEWER, access.accessOf(shared.account(), viewer.id()));
        assertEquals(AccountAccess.NONE, access.accessOf(closed.account(), keeper.id()));

        var keeperSession = stationSession(keeper);
        var viewerSession = stationSession(viewer);
        assertEquals(
                List.of(sharedId),
                access.readable(keeperSession).stream()
                        .map(r -> r.account().id())
                        .toList());
        assertEquals(sharedId, access.requireBookkeeper(keeperSession, sharedId).id());
        assertEquals(
                AccountAccess.VIEWER,
                access.requireReadable(viewerSession, sharedId).access());
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU, () -> access.requireBookkeeper(viewerSession, sharedId));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> access.requireReadable(keeperSession, closed.account().id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE, () -> access.requireReadable(stationSession(stranger), sharedId));

        setup.deleteAccount(sharedId, SYSTEM_ACTOR);
        setup.deleteAccount(closed.account().id(), SYSTEM_ACTOR);
    }

    /**
     * Groups and tags reach an account the same way in the list and for one account: a group alone lets its
     * members in, and an AND of a group and a tag only those in both.
     */
    @Test
    void groupAndTagAudiencesAgreeBetweenListAndAccount() {
        var group = memberGroupRepo.create(station.id(), "Kassenprüfer");
        var tag = userTagRepo.create(station.id(), "Vorstand");
        memberGroupRepo.addMember(group.id(), keeper.id());
        memberGroupRepo.addMember(group.id(), viewer.id());
        userTagRepo.addMember(tag.id(), keeper.id());
        var byGroup =
                new RestrictionAudience(List.of(), List.of(group.id()), List.of(), List.of(), RestrictionMode.AND);
        var groupAndTag = new RestrictionAudience(
                List.of(), List.of(group.id()), List.of(tag.id()), List.of(), RestrictionMode.AND);
        var groupBooks =
                setup.createAccount(station.id(), cash(holder.id(), "Group books"), byGroup, nobody(), SYSTEM_ACTOR);
        var bothBooks =
                setup.createAccount(station.id(), cash(holder.id(), "Both books"), groupAndTag, nobody(), SYSTEM_ACTOR);

        var keeperReads = access.readable(stationSession(keeper)).stream()
                .map(r -> r.account().id())
                .toList();
        var viewerReads = access.readable(stationSession(viewer)).stream()
                .map(r -> r.account().id())
                .toList();
        assertTrue(keeperReads.containsAll(
                List.of(groupBooks.account().id(), bothBooks.account().id())));
        assertTrue(viewerReads.contains(groupBooks.account().id()));
        for (var member : List.of(keeper, viewer)) {
            var session = stationSession(member);
            for (var readable : access.readable(session)) {
                assertEquals(
                        readable.access(),
                        access.requireReadable(session, readable.account().id()).access());
            }
        }
        assertEquals(AccountAccess.BOOKKEEPER, access.accessOf(bothBooks.account(), keeper.id()));
        assertEquals(AccountAccess.NONE, access.accessOf(bothBooks.account(), viewer.id()));
        assertEquals(AccountAccess.BOOKKEEPER, access.accessOf(groupBooks.account(), viewer.id()));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE,
                () -> access.requireReadable(
                        stationSession(viewer), bothBooks.account().id()));
        assertTrue(access.readable(stationSession(viewer)).stream()
                .noneMatch(r -> r.account().id() == bothBooks.account().id()));

        setup.deleteAccount(groupBooks.account().id(), SYSTEM_ACTOR);
        setup.deleteAccount(bothBooks.account().id(), SYSTEM_ACTOR);
    }

    /** An account open to every member is read by every member of its station as a viewer, and by nobody elsewhere. */
    @Test
    void anOpenAccountIsReadByEveryMember() {
        var open = setup.createAccount(
                station.id(),
                new AccountDraft(holder.id(), "Open", AccountKind.CASH, null, null, null, true),
                only(keeper),
                nobody(),
                SYSTEM_ACTOR);
        int id = open.account().id();

        assertTrue(open.account().openToMembers());
        assertEquals(
                AccountAccess.BOOKKEEPER,
                access.requireReadable(stationSession(keeper), id).access());
        assertEquals(
                AccountAccess.VIEWER,
                access.requireReadable(stationSession(viewer), id).access());
        assertTrue(access.readable(stationSession(viewer)).stream()
                .anyMatch(r -> r.account().id() == id));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> access.requireReadable(stationSession(stranger), id));
        setup.deleteAccount(id, SYSTEM_ACTOR);
    }

    /** A body that names no account kind or no name is refused rather than failing. */
    @Test
    void missingNameOrKindIsRefused() {
        assertRefused(
                FinanceRefusal.ACCOUNT_KIND_MISSING,
                () -> setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), "Kasse", null, null, null, null, false),
                        nobody(),
                        nobody(),
                        SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.ACCOUNT_NAME_MISSING,
                () -> setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), null, AccountKind.CASH, null, null, null, false),
                        nobody(),
                        nobody(),
                        SYSTEM_ACTOR));
        assertRefused(
                FinanceRefusal.HOLDER_NAME_MISSING,
                () -> setup.createHolder(
                        station.id(),
                        new HolderDraft(null, null, null, null, null, null, null, null, null, null, null),
                        SYSTEM_ACTOR));
    }

    /** An archived account keeps its audiences and can be taken back into use. */
    @Test
    void anAccountIsArchivedAndRestored() {
        var account = setup.createAccount(station.id(), cash(holder.id(), "Alt"), only(keeper), nobody(), SYSTEM_ACTOR);
        int id = account.account().id();

        assertTrue(setup.setArchived(id, true, SYSTEM_ACTOR).account().archived());
        assertEquals(
                List.of(keeper.id()),
                setup.accounts(station.id()).stream()
                        .filter(found -> found.account().id() == id)
                        .findFirst()
                        .orElseThrow()
                        .bookkeepers()
                        .memberIds());
        assertFalse(setup.setArchived(id, false, SYSTEM_ACTOR).account().archived());
        assertEquals(id, setup.findAccount(id).orElseThrow().id());
        setup.deleteAccount(id, SYSTEM_ACTOR);
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> setup.setArchived(id, true, SYSTEM_ACTOR));
    }

    private static AccountDraft cash(int holderId, String name) {
        return new AccountDraft(holderId, name, AccountKind.CASH, null, null, null, false);
    }

    private static RestrictionAudience nobody() {
        return RestrictionAudience.empty();
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
