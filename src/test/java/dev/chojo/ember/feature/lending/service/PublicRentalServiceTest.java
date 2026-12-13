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
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingInvoicing;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceCover;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.TermsChange;
import dev.chojo.ember.feature.lending.service.PublicRentalService.RentalAsk;
import dev.chojo.ember.feature.lending.service.PublicRentalService.RentalLine;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.repository.RepositoryTestBase;
import dev.chojo.ember.util.TestFederationServices;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** A guest's request through the public rental: checked, kept until confirmed, then a requested loan. */
class PublicRentalServiceTest extends RepositoryTestBase {

    private static PublicRentalService requests;
    private static GuestRentalService links;
    private static LendingTermsService prices;
    private static LoanService loanService;
    private static LendingGuestRepository guests;
    private static RentalSettingsRepository settings;
    private static EmailService mail;
    private static Notifier notifier;
    private static final LendingInvoicingService invoicing = mock(LendingInvoicingService.class);
    private static Station lender;
    private static int tentKind;
    private static LocalDate today;

    @BeforeAll
    static void setup() {
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        var loans = newLoanService(new DomainEventBus(Set.of()), availability);
        loanService = loans;
        var loanRepository = new LendingRepository();
        guests = new LendingGuestRepository();
        settings = new RentalSettingsRepository();
        mail = mock(EmailService.class);
        notifier = mock(Notifier.class);
        var shares = new InventoryShareService(
                new InventoryShareRepository(),
                TestFederationServices.of(new FederationRepository(), stationRepo),
                inventoryRepo,
                artRepo,
                new ShareGroupTargets());
        var terms = new LendingTermsService(new LendingTermsRepository(), shares);
        prices = terms;
        var guestLoans = new GuestLoanService(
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
        var rental = new RentalSettingsService(
                settings, stationMemberRepo, mail, new Lending(), new LendingPeriods(new LendingSettingsRepository()));
        var modules = mock(ModuleAvailability.class);
        when(modules.disabledAt(anyInt())).thenReturn(Set.of());
        var catalog = new PublicCatalogService(
                new LendingCatalog(
                        loans,
                        inventoryRepo,
                        artRepo,
                        stationRepo,
                        availability,
                        new InventorySetRepository(),
                        fieldDefinitionService),
                shares,
                terms,
                stationRepo,
                mock(InventoryPictureService.class),
                mock(LendingCatalogDocuments.class),
                mock(MediaLibraryService.class),
                inventoryRepo,
                rental,
                new RentalOpenness(settings, modules),
                new LendingPeriods(new LendingSettingsRepository()));
        var submitters = mock(SubmitterHashService.class);
        when(submitters.hash(any(), anyInt())).thenReturn(new byte[] {1, 2, 3});
        requests = new PublicRentalService(
                catalog,
                rental,
                guestLoans,
                loans,
                guests,
                loanRepository,
                stationRepo,
                stationMemberRepo,
                inventoryRepo,
                artRepo,
                submitters,
                mail,
                notifier,
                new RentalOpenness(settings, modules),
                invoicing);
        links = new GuestRentalService(
                requests,
                catalog,
                guestLoans,
                loans,
                mock(LoanDocuments.class),
                guests,
                loanRepository,
                stationRepo,
                rental,
                mock(MediaLibraryService.class),
                TestLending.deposits());

        lender = stationRepo.create("PublicRequestLender");
        today = StationFormat.today(lender);
        int tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        tentKind = artRepo.create(tents, "Zelt", "", 0).id();
        for (int n = 1; n <= 3; n++) {
            inventoryRepo.createItem(tents, "PRZ-" + n, "Zelt " + n, null, tentKind, null, ItemOwner.STATION, null);
        }
        shares.setInventoryShare(
                lender.id(), LendingAudience.PUBLIC, tents, ShareScope.ALL_PARTNERS, ShareGrant.GRANT, List.of(), null);
        terms.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                tentKind,
                new TermsChange(null, null, null, 2500, null, null, null, null, null));
    }

    @BeforeEach
    void open() {
        clearInvocations(mail, notifier);
        when(mail.canStationSend(anyInt())).thenReturn(true);
        when(invoicing.invoicing(anyInt())).thenReturn(Optional.empty());
        settings.save(settingsWith(0, 10));
        new LendingSettingsRepository().saveLongestDays(lender.id(), 3);
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(lender.id());
    }

    private static RentalSettings settingsWith(int noticeDays, int defaultMax) {
        return new RentalSettings(
                lender.id(),
                true,
                "Sauber zurückgeben",
                null,
                noticeDays,
                3,
                12,
                defaultMax,
                List.of(),
                List.of(),
                null,
                null);
    }

    private static RentalAsk ask(
            String mailAddress, int firstDay, int lastDay, int tents, Boolean consent, String website) {
        return new RentalAsk(
                "Erika Gast",
                mailAddress,
                null,
                "Sommerfest",
                today.plusDays(firstDay),
                today.plusDays(lastDay),
                List.of(new RentalLine("art-" + tentKind, tents)),
                Map.of(),
                null,
                consent,
                website);
    }

    private static String mailedToken() {
        var url = ArgumentCaptor.forClass(String.class);
        verify(mail)
                .sendLendingGuestEmail(
                        eq(lender.id()),
                        anyString(),
                        anyString(),
                        eq("confirm"),
                        anyString(),
                        anyString(),
                        url.capture(),
                        isNull(),
                        anyString());
        return url.getValue().substring(url.getValue().lastIndexOf('/') + 1);
    }

    private static void refused(FederationRefusal refusal, Executable call) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, call).refusal());
    }

    @Test
    void aRequestWaitsForItsConfirmationAndThenIsARequestedLoan() {
        requests.request(lender.id(), ask("erika@example.test", 1, 2, 2, true, ""), "198.51.100.7");
        String token = mailedToken();
        assertEquals(1, guests.countPending(lender.id(), "ERIKA@example.test", 48));
        verify(notifier, never()).notify(any(), any(), any(), any());

        var loan = requests.confirm(token);

        assertEquals(LendingStatus.REQUESTED, loan.status());
        assertEquals(BorrowerKind.GUEST, loan.borrowerKind());
        assertEquals(5000, loan.estimateCents());
        var guest = new GuestDetails(guests, new LendingRepository()).of(loan);
        assertEquals("erika@example.test", guest.mail());
        assertEquals("Erika Gast", guest.name());
        assertNotNull(guest.consentAt(), "the managers read when the guest agreed");
        assertEquals(0, guests.countPending(lender.id(), "erika@example.test", 48));
        verify(notifier).notify(any(), eq(NotificationType.LENDING_GUEST_REQUEST), any(), any());
        assertEquals(loan.id(), requests.confirm(token).id(), "confirming twice leads to the same loan");
        verify(notifier, times(1)).notify(any(), any(), any(), any());
    }

    /**
     * While the station invoices its rentals, a guest gives the address the invoice goes to, and the confirmed loan
     * carries it.
     */
    @Test
    void anInvoicingStationAsksForTheBillingAddressAndTheLoanKeepsIt() {
        when(invoicing.invoicing(anyInt())).thenReturn(Optional.of(new LendingInvoicing(lender.id(), 1, 1, 1)));
        assertTrue(requests.terms(lender.id()).asksBillingAddress());
        refused(
                FederationRefusal.LENDING_RENTAL_BILLING_ADDRESS_MISSING,
                () -> requests.request(lender.id(), ask("bill@example.test", 1, 2, 1, true, ""), "198.51.100.20"));

        var withAddress = ask("bill@example.test", 1, 2, 1, true, "");
        requests.request(
                lender.id(),
                new RentalAsk(
                        withAddress.name(),
                        withAddress.mail(),
                        withAddress.phone(),
                        withAddress.occasion(),
                        withAddress.dateFrom(),
                        withAddress.dateTo(),
                        withAddress.lines(),
                        withAddress.answers(),
                        "  Erika Gast\nGartenweg 3\n12345 Beispielstadt  ",
                        true,
                        ""),
                "198.51.100.20");
        var loan = requests.confirm(mailedToken());

        assertEquals(
                "Erika Gast\nGartenweg 3\n12345 Beispielstadt",
                new LendingRepository().billingAddress(loan.id()).orElseThrow());
    }

    @Test
    void aFilledHiddenFieldOrTooManyWaitingRequestsKeepNothing() {
        requests.request(lender.id(), ask("bot@example.test", 1, 1, 1, true, "https://spam.test"), "198.51.100.8");
        assertEquals(0, guests.countPending(lender.id(), "bot@example.test", 48));

        for (int n = 0; n < PublicRentalService.MAX_WAITING_PER_MAIL + 1; n++) {
            requests.request(lender.id(), ask("eager@example.test", 1, 1, 1, true, ""), "198.51.100.9");
        }
        assertEquals(
                PublicRentalService.MAX_WAITING_PER_MAIL, guests.countPending(lender.id(), "eager@example.test", 48));
        verify(mail, times(PublicRentalService.MAX_WAITING_PER_MAIL))
                .sendLendingGuestEmail(
                        anyInt(),
                        anyString(),
                        anyString(),
                        eq("confirm"),
                        anyString(),
                        anyString(),
                        anyString(),
                        isNull(),
                        anyString());
    }

    @Test
    void requestsThatCanNoLongerBeConfirmedDoNotCountAgainstTheAddress() {
        for (int n = 0; n < PublicRentalService.MAX_WAITING_PER_MAIL; n++) {
            requests.request(lender.id(), ask("late@example.test", 1, 1, 1, true, ""), "198.51.100.11");
        }
        query(
                        "UPDATE lending_guest_pending SET created_at = now() - INTERVAL '49 hours' WHERE lower(mail) = 'late@example.test';")
                .single()
                .update();

        requests.request(lender.id(), ask("late@example.test", 1, 1, 1, true, ""), "198.51.100.11");

        assertEquals(1, guests.countPending(lender.id(), "late@example.test", 48));
    }

    @Test
    void aRequestIsNotConfirmedOnceTheStationClosedItsRental() {
        requests.request(lender.id(), ask("closed@example.test", 1, 1, 1, true, ""), "198.51.100.12");
        String token = mailedToken();
        settings.save(new RentalSettings(lender.id(), false, "", null, 0, 3, 12, 10, List.of(), List.of(), null, null));

        refused(FederationRefusal.LENDING_RENTAL_NOT_OPEN, () -> requests.confirm(token));
        assertEquals(1, guests.countPending(lender.id(), "closed@example.test", 48));
        verify(notifier, never()).notify(any(), any(), any(), any());
    }

    @Test
    void aGuestReadsTheTermsAndThePriceToExpectBeforeAsking() {
        var terms = requests.terms(lender.id());
        assertEquals("Sauber zurückgeben", terms.termsText());
        assertEquals(today, terms.firstDay());
        assertEquals(today.plusMonths(12), terms.lastDay());
        assertEquals(3, terms.longestDays());

        var estimate = requests.estimate(lender.id(), today.plusDays(1), today.plusDays(2), "art-" + tentKind + ":2");
        assertEquals(5000, estimate.estimateCents());
        assertEquals("art-" + tentKind, estimate.lines().getFirst().target());
        assertEquals(
                LinePrice.of(PriceUnit.PER_RENTAL, 2500, null),
                estimate.lines().getFirst().price());
        refused(
                FederationRefusal.LENDING_RENTAL_WINDOW_OUTSIDE,
                () -> requests.estimate(lender.id(), today.plusDays(1), today.plusYears(5), "art-" + tentKind + ":1"));
        refused(
                FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST,
                () -> requests.estimate(
                        lender.id(), today.plusDays(1), today.plusDays(1), "art-" + tentKind + ":99999"));
        refused(
                FederationRefusal.LENDING_PERIOD_TOO_LONG,
                () -> requests.estimate(lender.id(), today.plusDays(1), today.plusDays(4), "art-" + tentKind + ":1"));
    }

    /**
     * The estimate of a row priced per day, weekend and week shows the cheapest cover of the days for one piece, and
     * its total is that cover for every piece asked for.
     */
    @Test
    void theEstimateShowsTheCheapestCover() {
        var mixed = new LinePrice(300, 700, 1500, null, null);
        prices.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                tentKind,
                new TermsChange(300, 700, 1500, null, null, null, null, null, null));
        try {
            LocalDate from = today.plusDays(1);
            LocalDate to = today.plusDays(3);
            var estimate = requests.estimate(lender.id(), from, to, "art-" + tentKind + ":2");

            var cover = LendingTermsService.cheapest(mixed, from, to).orElseThrow();
            assertEquals(mixed, estimate.lines().getFirst().price());
            assertEquals(cover, estimate.lines().getFirst().cover());
            assertEquals((int) cover.cents() * 2, estimate.estimateCents());
            assertEquals(
                    cover.cents(),
                    cover.parts().stream()
                            .mapToLong(part -> (long) part.count() * part.cents())
                            .sum());
        } finally {
            prices.set(
                    lender.id(),
                    LendingAudience.PUBLIC,
                    ShareLevel.ART,
                    tentKind,
                    new TermsChange(null, null, null, 2500, null, null, null, null, null));
        }
    }

    /**
     * A guest sees the deposit their rows ask before asking; confirming the request fixes it on the loan, and changing
     * the waiting request fixes it anew with the lines.
     */
    @Test
    void theDepositIsShownFixedOnConfirmationAndFixedAnewOnAChange() {
        prices.set(
                lender.id(),
                LendingAudience.PUBLIC,
                ShareLevel.ART,
                tentKind,
                new TermsChange(null, null, null, 2500, null, null, null, null, 1500));
        try {
            var estimate =
                    requests.estimate(lender.id(), today.plusDays(1), today.plusDays(1), "art-" + tentKind + ":2");
            assertEquals(3000, estimate.depositCents());

            settings.save(withDepositCap(settings.find(lender.id()).orElseThrow(), 2000));
            assertEquals(
                    2000,
                    requests.estimate(lender.id(), today.plusDays(1), today.plusDays(1), "art-" + tentKind + ":2")
                            .depositCents(),
                    "the guest sees the capped deposit");
            settings.save(withDepositCap(settings.find(lender.id()).orElseThrow(), null));

            requests.request(lender.id(), ask("deposit@example.test", 1, 1, 2, true, ""), "198.51.100.14");
            String token = mailedToken();
            var waiting = Objects.requireNonNull(links.view(token).deposit());
            assertEquals(3000, waiting.cents(), "a waiting request shows what its lines ask");
            assertFalse(waiting.received());
            int loanId = requests.confirm(token).id();
            var deposits = TestLending.deposits();
            assertEquals(3000, deposits.of(loanId).orElseThrow().cents());
            assertEquals(
                    3000, Objects.requireNonNull(links.view(token).deposit()).cents());

            links.change(
                    token,
                    new GuestRentalService.GuestChange(
                            today.plusDays(1), today.plusDays(1), List.of(new RentalLine("art-" + tentKind, 1))));
            assertEquals(1500, deposits.of(loanId).orElseThrow().cents());
            assertEquals(
                    1500, Objects.requireNonNull(links.view(token).deposit()).cents());
            links.withdraw(token);
        } finally {
            settings.save(withDepositCap(settings.find(lender.id()).orElseThrow(), null));
            prices.set(
                    lender.id(),
                    LendingAudience.PUBLIC,
                    ShareLevel.ART,
                    tentKind,
                    new TermsChange(null, null, null, 2500, null, null, null, null, null));
        }
    }

    @Test
    void theLinkReadsChangesWritesWithdrawsAndDeletes() {
        requests.request(lender.id(), ask("link@example.test", 1, 2, 2, true, ""), "198.51.100.13");
        String token = mailedToken();
        var waiting = links.view(token);
        assertEquals(GuestRentalService.GuestRentalState.WAITING, waiting.state());
        assertEquals(
                new PriceCover(2500, List.of(new PriceCover.CoverPart(PriceUnit.PER_RENTAL, 1, 2500))),
                waiting.lines().getFirst().cover());
        assertTrue(waiting.canConfirm());
        refused(FederationRefusal.LENDING_RENTAL_NOT_CONFIRMED, () -> links.sendMessage(token, "Hallo"));

        int loanId = requests.confirm(token).id();
        var asked = links.view(token);
        assertEquals(GuestRentalService.GuestRentalState.REQUESTED, asked.state());
        assertEquals("art-" + tentKind, asked.lines().getFirst().target());
        assertEquals(2, asked.lines().getFirst().quantity());
        assertEquals(
                new PriceCover(2500, List.of(new PriceCover.CoverPart(PriceUnit.PER_RENTAL, 1, 2500))),
                asked.lines().getFirst().cover());
        assertTrue(asked.canChange());
        refused(FederationRefusal.LENDING_GUEST_DATA_IN_USE, () -> links.deleteData(token));

        refused(
                FederationRefusal.LENDING_LOAN_NOT_FREE,
                () -> links.change(
                        token,
                        new GuestRentalService.GuestChange(
                                today.plusDays(2), today.plusDays(2), List.of(new RentalLine("art-" + tentKind, 4)))));
        refused(
                FederationRefusal.LENDING_PERIOD_TOO_LONG,
                () -> links.change(
                        token,
                        new GuestRentalService.GuestChange(
                                today.plusDays(2), today.plusDays(5), List.of(new RentalLine("art-" + tentKind, 1)))));
        links.change(
                token,
                new GuestRentalService.GuestChange(
                        today.plusDays(2), today.plusDays(2), List.of(new RentalLine("art-" + tentKind, 3))));
        assertEquals(
                3, links.view(token).lines().getFirst().quantity(), "a request that is only asked for claims nothing");
        links.change(
                token,
                new GuestRentalService.GuestChange(
                        today.plusDays(2), today.plusDays(2), List.of(new RentalLine("art-" + tentKind, 1))));
        var changed = links.view(token);
        assertEquals(today.plusDays(2), changed.dateFrom());
        assertEquals(1, changed.lines().getFirst().quantity());
        assertEquals(2500, changed.estimateCents());

        links.sendMessage(token, "Wir holen am Morgen ab");
        var messages = links.messages(token);
        assertTrue(messages.stream().allMatch(GuestRentalService.GuestMessage::fromGuest));
        assertEquals("Wir holen am Morgen ab", messages.getLast().text());

        links.withdraw(token);
        var withdrawn = links.view(token);
        assertEquals(GuestRentalService.GuestRentalState.DECLINED, withdrawn.state());
        assertTrue(withdrawn.canDeleteData());

        requests.request(lender.id(), ask("link@example.test", 1, 1, 1, true, ""), "198.51.100.13");
        links.deleteData(token);
        refused(FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN, () -> links.view(token));
        assertEquals(0, guests.countPending(lender.id(), "link@example.test", 48), "other waiting requests go too");
        assertTrue(loanService.loanMessages(loanId).stream()
                .filter(message -> message.senderKind() == SenderKind.GUEST && !message.isSystem())
                .allMatch(message -> message.message().isEmpty()));
        assertEquals("", loanService.findRequest(loanId).orElseThrow().occasion());
        assertEquals("Erika Gast", loanService.findRequest(loanId).orElseThrow().borrowerName());
    }

    @Test
    void aLoanTheStationAgreedToIsNoLongerChangedButCanBeWithdrawn() {
        requests.request(lender.id(), ask("agreed@example.test", 1, 1, 1, true, ""), "198.51.100.14");
        String token = mailedToken();
        var loan = requests.confirm(token);
        loanService.approveRequest(loan.id(), lender.id());

        refused(
                FederationRefusal.LENDING_STEP_NOT_ALLOWED,
                () -> links.change(
                        token,
                        new GuestRentalService.GuestChange(
                                today.plusDays(1), today.plusDays(1), List.of(new RentalLine("art-" + tentKind, 2)))));
        links.withdraw(token);
        assertEquals(
                GuestRentalService.GuestRentalState.DECLINED, links.view(token).state());
    }

    @Test
    void theRetentionKeepsAFreshRequestOfAGuestItDeletes() {
        requests.request(lender.id(), ask("back@example.test", 1, 1, 1, true, ""), "198.51.100.16");
        String first = mailedToken();
        var loan = requests.confirm(first);
        links.withdraw(first);
        query(
                        "UPDATE lending_guest SET last_used_at = now() - INTERVAL '400 days' WHERE lower(mail) = 'back@example.test';")
                .single()
                .update();
        query("UPDATE lending_request SET updated_at = now() - INTERVAL '400 days' WHERE id = :id;")
                .single(call().bind("id", loan.id()))
                .update();
        clearInvocations(mail);
        requests.request(lender.id(), ask("back@example.test", 1, 1, 1, true, ""), "198.51.100.16");
        String second = mailedToken();

        assertTrue(guests.deleteExpired(180) >= 1);

        assertEquals(1, guests.countPending(lender.id(), "back@example.test", 48));
        assertEquals(LendingStatus.REQUESTED, requests.confirm(second).status());
    }

    @Test
    void aWaitingRequestIsDroppedByWithdrawingIt() {
        requests.request(lender.id(), ask("drop@example.test", 1, 1, 1, true, ""), "198.51.100.15");
        String token = mailedToken();
        links.withdraw(token);
        refused(FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN, () -> links.view(token));
    }

    @Test
    void aRequestOutsideWhatTheStationTakesIsRefused() {
        refused(
                FederationRefusal.LENDING_RENTAL_CONSENT_MISSING,
                () -> requests.request(lender.id(), ask("a@example.test", 1, 1, 1, null, ""), "198.51.100.10"));
        refused(
                FederationRefusal.LENDING_PERIOD_TOO_LONG,
                () -> requests.request(lender.id(), ask("a@example.test", 1, 4, 1, true, ""), "198.51.100.10"));
        refused(
                FederationRefusal.LENDING_LOAN_NOT_FREE,
                () -> requests.request(lender.id(), ask("a@example.test", 1, 1, 4, true, ""), "198.51.100.10"));
        settings.save(settingsWith(2, 2));
        refused(
                FederationRefusal.LENDING_RENTAL_WINDOW_OUTSIDE,
                () -> requests.request(lender.id(), ask("a@example.test", 1, 1, 1, true, ""), "198.51.100.10"));
        refused(
                FederationRefusal.LENDING_OVER_MAXIMUM_PER_REQUEST,
                () -> requests.request(lender.id(), ask("a@example.test", 2, 2, 3, true, ""), "198.51.100.10"));
        when(mail.canStationSend(lender.id())).thenReturn(false);
        refused(
                FederationRefusal.LENDING_RENTAL_CANNOT_SEND,
                () -> requests.request(lender.id(), ask("a@example.test", 2, 2, 1, true, ""), "198.51.100.10"));
        refused(FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN, () -> requests.confirm("no-such-token"));
        when(mail.canStationSend(lender.id())).thenReturn(true);
        refused(
                FederationRefusal.LENDING_GUEST_INCOMPLETE,
                () -> requests.request(
                        lender.id(), ask("a@example.test?bcc=b@example.test", 2, 2, 1, true, ""), "198.51.100.10"));
        assertEquals(0, guests.countPending(lender.id(), "a@example.test", 48));
    }

    private static RentalSettings withDepositCap(RentalSettings current, @Nullable Integer capCents) {
        return new RentalSettings(
                current.stationId(),
                current.enabled(),
                current.termsText(),
                current.privacyLink(),
                current.noticeDays(),
                current.longestDays(),
                current.horizonMonths(),
                current.defaultMaxPerRequest(),
                current.notifyMemberIds(),
                current.embedOrigins(),
                current.guestRetentionDays(),
                capCents);
    }
}
