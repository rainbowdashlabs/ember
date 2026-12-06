/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Holders and accounts as they are stored, and who reads which account. */
class FinanceRepositoryTest extends RepositoryTestBase {
    private static final FinanceHolderRepository holders = new FinanceHolderRepository();
    private static final FinanceAccountRepository accounts = new FinanceAccountRepository();
    private static final FinanceFundRepository funds = new FinanceFundRepository();

    private static Station station;
    private static Account bookkeeperAccount;
    private static Account outsiderAccount;
    private static StationMember bookkeeper;
    private static StationMember outsider;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("Finance Repository Station");
        bookkeeperAccount = accountRepo.create("finance-keeper@test.com", "Kim", "Keeper");
        outsiderAccount = accountRepo.create("finance-outsider@test.com", "Otto", "Outsider");
        bookkeeper = stationMemberRepo.create(station.id(), bookkeeperAccount.id());
        outsider = stationMemberRepo.create(station.id(), outsiderAccount.id());
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        accountRepo.delete(bookkeeperAccount.id());
        accountRepo.delete(outsiderAccount.id());
    }

    /** A holder keeps every value it was given, and an address left out is stored empty. */
    @Test
    void aHolderIsStoredAndChanged() {
        var created = holders.create(
                station.id(),
                new HolderDraft(
                        "Förderverein",
                        null,
                        "12/345",
                        "Finanzamt Musterstadt",
                        ExemptionKind.EXEMPTION_NOTICE,
                        LocalDate.of(2025, 3, 1),
                        2021,
                        2023,
                        "Feuerwehr",
                        "Kassenwart",
                        null,
                        null));
        assertEquals("", created.address());
        assertEquals(2021, created.exemptionPeriodFrom());
        assertEquals(2023, created.exemptionPeriodTo());
        assertTrue(created.mayIssueDonationReceipts());

        var changed = holders.update(
                        created.id(),
                        new HolderDraft(
                                "Förderverein e.V.",
                                "Hauptstraße 1",
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                null,
                                "Kein Ausweis der Umsatzsteuer",
                                null))
                .orElseThrow();
        assertEquals("Förderverein e.V.", changed.name());
        assertFalse(changed.mayIssueDonationReceipts());
        assertEquals("Kein Ausweis der Umsatzsteuer", changed.vatNote());
        assertTrue(holders.findById(created.id()).isPresent());
        assertTrue(holders.findByStation(station.id()).stream().anyMatch(holder -> holder.id() == created.id()));
        assertTrue(holders.update(
                        Integer.MAX_VALUE,
                        new HolderDraft("x", null, null, null, null, null, null, null, null, null, null, null))
                .isEmpty());

        assertFalse(holders.delete(created.id(), Integer.MAX_VALUE), "a holder is not removed through another station");
        assertTrue(holders.delete(created.id(), station.id()));
        assertTrue(holders.findById(created.id()).isEmpty());
    }

    /** The schema keeps an assessment period whole: both years or none, and the last not before the first. */
    @Test
    void anAssessmentPeriodIsWhole() {
        assertThrows(
                RuntimeException.class,
                () -> holders.create(
                        station.id(),
                        new HolderDraft("Halb", null, null, null, null, null, 2022, null, null, null, null, null)));
        assertThrows(
                RuntimeException.class,
                () -> holders.create(
                        station.id(),
                        new HolderDraft(
                                "Rückwärts", null, null, null, null, null, 2024, 2022, null, null, null, null)));
        var single = holders.create(
                station.id(),
                new HolderDraft("Ein Jahr", null, null, null, null, null, 2024, 2024, null, null, null, null));
        assertEquals(2024, single.exemptionPeriodFrom());
        holders.delete(single.id(), station.id());
    }

    /**
     * The schema keeps the kind of notice with its date: a date needs a kind, and a finding under § 60a AO carries no
     * assessment period.
     */
    @Test
    void aNoticeDateNeedsItsKind() {
        var day = LocalDate.of(2025, 3, 1);
        assertThrows(
                RuntimeException.class,
                () -> holders.create(
                        station.id(),
                        new HolderDraft("Ohne Art", null, null, null, null, day, null, null, null, null, null, null)));
        assertThrows(
                RuntimeException.class,
                () -> holders.create(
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
                                null,
                                null)));
        var finding = holders.create(
                station.id(),
                new HolderDraft(
                        "Feststellung",
                        null,
                        null,
                        null,
                        ExemptionKind.SEPARATE_FINDING_60A,
                        day,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null));
        assertEquals(ExemptionKind.SEPARATE_FINDING_60A, finding.exemptionKind());
        holders.delete(finding.id(), station.id());
    }

    /**
     * An account starts with one fund named after it and held by its holder, and that fund follows the account's name
     * and holder while it is the only one; once there are two, they keep their own.
     */
    @Test
    void theOnlyFundFollowsItsAccount() {
        var association = holders.create(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null, null));
        var youth = holders.create(
                station.id(),
                new HolderDraft("Jugend", null, null, null, null, null, null, null, null, null, null, null));
        var account = accounts.create(
                station.id(),
                new AccountDraft(association.id(), "Handkasse", AccountKind.CASH, null, null, null, false));
        var started = funds.findByAccount(account.id());
        assertEquals(1, started.size());
        assertEquals("Handkasse", started.getFirst().name());
        assertEquals(association.id(), started.getFirst().holderId());

        accounts.update(
                account.id(), new AccountDraft(youth.id(), "Jugendkasse", AccountKind.CASH, null, null, null, false));
        var followed = funds.findByAccount(account.id()).getFirst();
        assertEquals("Jugendkasse", followed.name());
        assertEquals(youth.id(), followed.holderId());

        var second = funds.create(account.id(), association.id(), "Zeltlager", 0);
        accounts.update(
                account.id(), new AccountDraft(association.id(), "Kasse", AccountKind.CASH, null, null, null, false));
        var kept = funds.findByAccount(account.id());
        assertEquals(
                List.of("Jugendkasse", "Zeltlager"),
                kept.stream().map(FinanceFund::name).toList());
        assertEquals(youth.id(), kept.getFirst().holderId());

        funds.delete(second.id());
        assertTrue(accounts.delete(account.id(), station.id()));
        holders.delete(association.id(), station.id());
        holders.delete(youth.id(), station.id());
    }

    /** An account belongs to a holder, which counts it and its first fund, and can be archived and removed. */
    @Test
    void anAccountIsStoredArchivedAndRemoved() {
        var holder = holders.create(
                station.id(),
                new HolderDraft("Jugendfeuerwehr", null, null, null, null, null, null, null, null, null, null, null));
        var account = accounts.create(
                station.id(),
                new AccountDraft(
                        holder.id(),
                        "Girokonto",
                        AccountKind.BANK,
                        "DE89370400440532013000",
                        null,
                        "Sparkasse",
                        false));
        assertEquals(AccountKind.BANK, account.kind());
        assertEquals(2, accounts.countByHolder(holder.id()));

        var changed = accounts.update(
                        account.id(), new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false))
                .orElseThrow();
        assertEquals("Kasse", changed.name());
        assertNull(changed.iban());
        assertTrue(accounts.update(
                        Integer.MAX_VALUE,
                        new AccountDraft(holder.id(), "x", AccountKind.CASH, null, null, null, false))
                .isEmpty());

        assertTrue(accounts.setArchived(account.id(), true));
        assertTrue(accounts.findById(account.id()).orElseThrow().archived());
        assertEquals(
                account.id(), accounts.findByStation(station.id()).getLast().id());

        assertTrue(accounts.delete(account.id(), station.id()));
        assertEquals(0, accounts.countByHolder(holder.id()));
        holders.delete(holder.id(), station.id());
    }

    /** An account is read by those named among its bookkeepers or viewers, and by nobody when it names nobody. */
    @Test
    void anAccountIsReadByItsAudiencesOnly() {
        var holder = holders.create(
                station.id(),
                new HolderDraft("Station", null, null, null, null, null, null, null, null, null, null, null));
        var kept = accounts.create(
                station.id(), new AccountDraft(holder.id(), "Kept", AccountKind.CASH, null, null, null, false));
        var viewed = accounts.create(
                station.id(), new AccountDraft(holder.id(), "Viewed", AccountKind.CASH, null, null, null, false));
        var closed = accounts.create(
                station.id(), new AccountDraft(holder.id(), "Closed", AccountKind.CASH, null, null, null, false));
        restrictionService.setAudience(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, kept.id(), only(bookkeeper));
        restrictionService.setAudience(RestrictionType.FINANCE_ACCOUNT_VIEWERS, viewed.id(), only(bookkeeper));

        var readable = accounts.findReadableBy(station.id(), bookkeeper.id());

        assertEquals(
                List.of("Kept", "Viewed"),
                readable.stream().map(r -> r.account().name()).toList());
        assertEquals(
                List.of(AccountAccess.BOOKKEEPER, AccountAccess.VIEWER),
                readable.stream().map(r -> r.access()).toList());
        assertTrue(accounts.findReadableBy(station.id(), outsider.id()).isEmpty());
        accounts.delete(kept.id(), station.id());
        accounts.delete(viewed.id(), station.id());
        accounts.delete(closed.id(), station.id());
        holders.delete(holder.id(), station.id());
    }

    private static RestrictionAudience only(StationMember member) {
        return new RestrictionAudience(List.of(), List.of(), List.of(), List.of(member.id()), RestrictionMode.AND);
    }
}
