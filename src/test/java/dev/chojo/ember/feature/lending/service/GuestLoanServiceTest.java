/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Lending;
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
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.service.GuestLoanService.GuestLine;
import dev.chojo.ember.feature.lending.service.GuestLoanService.GuestLoanAsk;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Loans the management enters for a guest, the mails a guest gets and how long a guest is kept. */
class GuestLoanServiceTest extends RepositoryTestBase {

    private static GuestLoanService guestLoans;
    private static LendingTermsService prices;
    private static GuestLoanMails mails;
    private static LoanService loans;
    private static LendingRepository loanRepository;
    private static LendingGuestRepository guests;
    private static EmailService mail;
    private static Station lender;
    private static int tents;
    private static int tentKind;
    private static int hiddenInventory;

    @BeforeAll
    static void setup() {
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        loans = newLoanService(new DomainEventBus(Set.of()), availability);
        loanRepository = new LendingRepository();
        guests = new LendingGuestRepository();
        mail = mock(EmailService.class);
        when(mail.canStationSend(anyInt())).thenReturn(true);
        var shares = new InventoryShareService(
                new InventoryShareRepository(),
                TestFederationServices.of(new FederationRepository(), stationRepo),
                inventoryRepo,
                artRepo,
                new ShareGroupTargets());
        var terms = new LendingTermsService(new LendingTermsRepository(), shares);
        prices = terms;
        guestLoans = new GuestLoanService(
                loans,
                loanRepository,
                guests,
                shares,
                terms,
                inventoryRepo,
                stationRepo,
                mail,
                new Api(),
                new LendingPeriods(new LendingSettingsRepository()),
                TestLending.deposits());
        mails = new GuestLoanMails(loanRepository, guests, stationRepo, mail);

        lender = stationRepo.create("GuestLender");
        onTheTestClock(lender);
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        tentKind = artRepo.create(tents, "Zelt", "", 0).id();
        for (int n = 1; n <= 3; n++) {
            inventoryRepo.createItem(tents, "GZ-" + n, "Zelt " + n, null, tentKind, null, ItemOwner.STATION, null);
        }
        hiddenInventory = inventoryRepo
                .create(lender.id(), "Intern", InventoryType.INTERNAL, false, false)
                .id();
        inventoryRepo.createItem(hiddenInventory, "GI-1", "Funk", null, null, null, ItemOwner.STATION, null);
        shares.setInventoryShare(
                lender.id(), LendingAudience.PUBLIC, tents, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of(), null);
        terms.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                tentKind,
                new TermsChange(null, null, null, 2500, "Pfand 50 EUR", null, null, null, null));
    }

    @BeforeEach
    void forgetMails() {
        clearInvocations(mail);
        when(mail.canStationSend(anyInt())).thenReturn(true);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
    }

    private static GuestLoanAsk ask(String name, String address, int day, List<GuestLine> lines) {
        LocalDate first = LocalDate.now().plusDays(day);
        return new GuestLoanAsk(name, address, "0123", first, first.plusDays(1), "Hochzeit", lines);
    }

    @Test
    void aGuestLoanIsAgreedPricedAndItsLinkMailedOnce() {
        var loan = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Familie Muster", "muster@example.test", 10, List.of(new GuestLine(tents, tentKind, null, 2))));

        assertEquals(BorrowerKind.GUEST, loan.borrowerKind());
        assertEquals(
                LendingStatus.APPROVED,
                loans.findRequest(loan.id()).orElseThrow().status());
        assertEquals("Familie Muster", loan.borrowerName());
        assertEquals(5000, loan.estimateCents());
        var line = loanRepository.findItemsByRequest(loan.id()).getFirst();
        assertEquals(2, loanRepository.findAssignedItems(line.id()).size());
        assertEquals(
                2500,
                query("SELECT price_rental_cents FROM lending_request_item WHERE id = :id;")
                        .single(call().bind("id", line.id()))
                        .map(row -> row.getInt("price_rental_cents"))
                        .first()
                        .orElseThrow());
        var guest = guests.findById(loan.borrowerGuestId()).orElseThrow();
        assertNotNull(guest.mailConfirmedAt(), "a guest entered by the management counts as confirmed");

        var url = ArgumentCaptor.forClass(String.class);
        verify(mail)
                .sendLendingGuestEmail(
                        eq(lender.id()),
                        eq("muster@example.test"),
                        eq("Familie Muster"),
                        eq("created"),
                        eq("GuestLender"),
                        anyString(),
                        url.capture(),
                        isNull(),
                        anyString());
        String token = url.getValue().substring(url.getValue().lastIndexOf('/') + 1);
        assertEquals(
                loan.id(),
                loanRepository
                        .findByGuestTokenHash(Sha256.hex(token))
                        .orElseThrow()
                        .id());
        verify(mail, never())
                .sendLendingGuestEmail(
                        anyInt(),
                        anyString(),
                        anyString(),
                        eq("approved"),
                        anyString(),
                        anyString(),
                        any(),
                        any(),
                        anyString());
    }

    @Test
    void aPieceIsPricedByItsKind() {
        int piece = inventoryRepo.findItems(tents).stream()
                .filter(item -> Integer.valueOf(tentKind).equals(item.artId()))
                .findFirst()
                .orElseThrow()
                .id();
        var loan = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Einzeln", "einzeln@example.test", 60, List.of(new GuestLine(tents, null, piece, 1))));

        assertEquals(2500, loan.estimateCents(), "the kind's price stands for its piece");
    }

    @Test
    void theSameAddressIsTheSameGuest() {
        var first = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Verein A", "verein@example.test", 20, List.of(new GuestLine(tents, tentKind, null, 1))));
        var second = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Verein Alt", "VEREIN@example.test", 25, List.of(new GuestLine(tents, tentKind, null, 1))));

        assertEquals(first.borrowerGuestId(), second.borrowerGuestId());
        assertEquals(
                "Verein Alt",
                guests.findById(second.borrowerGuestId()).orElseThrow().name());
    }

    /**
     * A loan lasts no longer than the station lets one last, fourteen days while it set nothing, and an offer setting
     * a longer bound of its own lets its gear go for longer.
     */
    @Test
    void aLoanLastsNoLongerThanTheStationOrItsOfferLets() {
        LocalDate first = LocalDate.now().plusDays(40);
        var fifteenDays = new GuestLoanAsk(
                "Lange Miete",
                "lang@example.test",
                null,
                first,
                first.plusDays(14),
                "Zeltlager",
                List.of(new GuestLine(tents, tentKind, null, 1)));
        var refused = assertThrows(RefusalResponse.class, () -> guestLoans.lendToGuest(lender.id(), null, fifteenDays));
        assertEquals(FederationRefusal.LENDING_PERIOD_TOO_LONG, refused.refusal());

        prices.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                tentKind,
                new TermsChange(null, null, null, 2500, "Pfand 50 EUR", null, 21, null, null));
        try {
            assertEquals(
                    first,
                    guestLoans.lendToGuest(lender.id(), null, fifteenDays).requestedDateFrom());
        } finally {
            prices.set(
                    lender.id(),
                    LendingAudience.PUBLIC,
                    ShareLevel.ART,
                    tentKind,
                    new TermsChange(null, null, null, 2500, "Pfand 50 EUR", null, null, null, null));
        }
    }

    @Test
    void gearNotOfferedToThePublicIsRefused() {
        var refused = assertThrows(
                RefusalResponse.class,
                () -> guestLoans.lendToGuest(
                        lender.id(),
                        null,
                        ask("X", "x@example.test", 30, List.of(new GuestLine(hiddenInventory, null, null, 1)))));
        assertEquals(FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR, refused.refusal());
        var incomplete = assertThrows(
                RefusalResponse.class,
                () -> guestLoans.lendToGuest(
                        lender.id(),
                        null,
                        ask("X", "no-address", 30, List.of(new GuestLine(tents, tentKind, null, 1)))));
        assertEquals(FederationRefusal.LENDING_GUEST_INCOMPLETE, incomplete.refusal());
    }

    @Test
    void theGuestIsWrittenWhenTheLoanMovesOnAndWhenTheStationWrites() {
        var loan = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Hans", "hans@example.test", 40, List.of(new GuestLine(tents, tentKind, null, 1))));
        clearInvocations(mail);

        loans.markLent(loan.id(), lender.id());
        mails.statusChanged(loan.id(), LendingStatus.LENT, lender.id(), null);
        mails.stationWrote(loan.id(), lender.id());
        mails.stationWrote(loan.id(), 0);
        mails.statusChanged(loan.id(), LendingStatus.CLOSED, lender.id(), null);

        verify(mail)
                .sendLendingGuestEmail(
                        eq(lender.id()),
                        eq("hans@example.test"),
                        eq("Hans"),
                        eq("lent"),
                        anyString(),
                        anyString(),
                        isNull(),
                        any(),
                        anyString());
        verify(mail)
                .sendLendingGuestEmail(
                        eq(lender.id()),
                        eq("hans@example.test"),
                        eq("Hans"),
                        eq("message"),
                        anyString(),
                        anyString(),
                        isNull(),
                        any(),
                        anyString());
        verify(mail, never())
                .sendLendingGuestEmail(
                        anyInt(),
                        anyString(),
                        anyString(),
                        eq("approved"),
                        anyString(),
                        anyString(),
                        any(),
                        any(),
                        anyString());
    }

    @Test
    void aGuestIsForgottenOnceTheirLastLoanEndedLongEnoughAgo() {
        var done = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Alt", "alt@example.test", 50, List.of(new GuestLine(tents, tentKind, null, 1))));
        loans.declineRequest(done.id(), lender.id(), null);
        var running = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Neu", "neu@example.test", 55, List.of(new GuestLine(tents, tentKind, null, 1))));
        for (var table : List.of("lending_request", "lending_guest")) {
            query("UPDATE " + table + " SET " + ("lending_request".equals(table) ? "updated_at" : "last_used_at")
                            + " = now() - INTERVAL '400 days';")
                    .single(call())
                    .update();
        }
        query("""
                INSERT INTO lending_guest_pending(station_id, name, mail, lines, date_from, date_to, consent_at, token_hash, created_at)
                VALUES (:station_id, 'Spät', 'spaet@example.test', '[]', now()::DATE, now()::DATE, now(), 'old-hash', now() - INTERVAL '3 days'),
                       (:station_id, 'Früh', 'frueh@example.test', '[]', now()::DATE, now()::DATE, now(), 'new-hash', now());""").single(call().bind("station_id", lender.id())).insert();

        var config = new Lending();
        new LendingGuestSweeper(guests, config).sweep();

        assertTrue(guests.findById(done.borrowerGuestId()).isEmpty(), "the guest of the ended loan is gone");
        var kept = loans.findRequest(done.id()).orElseThrow();
        assertEquals("Alt", kept.borrowerName(), "the loan keeps the name");
        assertFalse(loanRepository.hasGuestToken(done.id()), "and loses the link");
        assertTrue(guests.findById(running.borrowerGuestId()).isPresent(), "a guest with a running loan stays");
        assertEquals(
                1,
                query("SELECT count(*) AS c FROM lending_guest_pending WHERE station_id = :s;")
                        .single(call().bind("s", lender.id()))
                        .map(row -> row.getInt("c"))
                        .first()
                        .orElseThrow());
    }

    @Test
    void aPieceNamedUnderAnotherKindIsRefused() {
        int otherKind = artRepo.create(tents, "Pavillon", "", 0).id();
        int pavilion = inventoryRepo
                .createItem(tents, "GP-1", "Pavillon", null, otherKind, null, ItemOwner.STATION, null)
                .id();
        var mismatched = assertThrows(
                RefusalResponse.class,
                () -> guestLoans.lendToGuest(
                        lender.id(),
                        null,
                        ask("X", "x@example.test", 70, List.of(new GuestLine(tents, tentKind, pavilion, 1)))));
        assertEquals(FederationRefusal.LENDING_LINE_NAMES_FOREIGN_GEAR, mismatched.refusal());
    }

    @Test
    void aReturningGuestKeepsWhatTheyGaveBefore() {
        var first = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Erna", "erna@example.test", 80, List.of(new GuestLine(tents, tentKind, null, 1))));
        query("UPDATE lending_guest SET answers = '{\"zweck\": \"Fest\"}' WHERE id = :id;")
                .single(call().bind("id", first.borrowerGuestId()))
                .update();
        guestLoans.lendToGuest(
                lender.id(),
                null,
                new GuestLoanAsk(
                        "Erna",
                        "erna@example.test",
                        null,
                        LocalDate.now().plusDays(85),
                        null,
                        null,
                        List.of(new GuestLine(tents, tentKind, null, 1))));

        var guest = guests.findById(first.borrowerGuestId()).orElseThrow();
        assertEquals("0123", guest.phone());
        assertTrue(guest.answers().contains("Fest"));
    }

    @Test
    void aDeclineNamesTheReasonAndAWithdrawalIsTheGuests() {
        var loan = guestLoans.lendToGuest(
                lender.id(),
                null,
                ask("Ida", "ida@example.test", 90, List.of(new GuestLine(tents, tentKind, null, 1))));
        clearInvocations(mail);

        mails.statusChanged(loan.id(), LendingStatus.DECLINED, lender.id(), "Zelt ist kaputt");
        mails.statusChanged(loan.id(), LendingStatus.DECLINED, 0, "egal");

        verify(mail)
                .sendLendingGuestEmail(
                        eq(lender.id()),
                        anyString(),
                        anyString(),
                        eq("declined"),
                        anyString(),
                        anyString(),
                        isNull(),
                        eq("Zelt ist kaputt"),
                        anyString());
        verify(mail)
                .sendLendingGuestEmail(
                        eq(lender.id()),
                        anyString(),
                        anyString(),
                        eq("withdrawn"),
                        anyString(),
                        anyString(),
                        isNull(),
                        isNull(),
                        anyString());
    }

    @Test
    void noLoanIsEnteredWithoutAFirstDayOrAWayToWriteTheGuest() {
        var noDay = assertThrows(
                RefusalResponse.class,
                () -> guestLoans.lendToGuest(
                        lender.id(),
                        null,
                        new GuestLoanAsk(
                                "X",
                                "x@example.test",
                                null,
                                null,
                                null,
                                null,
                                List.of(new GuestLine(tents, tentKind, null, 1)))));
        assertEquals(FederationRefusal.LENDING_FIRST_DAY_MISSING, noDay.refusal());
        when(mail.canStationSend(lender.id())).thenReturn(false);
        var silent = assertThrows(
                RefusalResponse.class,
                () -> guestLoans.lendToGuest(
                        lender.id(),
                        null,
                        ask("X", "x@example.test", 95, List.of(new GuestLine(tents, tentKind, null, 1)))));
        assertEquals(FederationRefusal.LENDING_GUEST_CANNOT_BE_WRITTEN, silent.refusal());
    }
}
