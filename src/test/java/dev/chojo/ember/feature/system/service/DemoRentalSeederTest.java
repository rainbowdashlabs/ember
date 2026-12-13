/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Lending;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.service.AvatarService;
import dev.chojo.ember.feature.content.entity.CellContentType;
import dev.chojo.ember.feature.content.service.CellDescriptions;
import dev.chojo.ember.feature.documents.repository.SealedVersionRepository;
import dev.chojo.ember.feature.documents.service.SealedDocumentService;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.federation.share.ShareGroupTargets;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.InvoiceClaimState;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.service.InvoicePaymentCodes;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.generator.repository.DocumentGenerationRepository;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.inventory.repository.InventorySetRepository;
import dev.chojo.ember.feature.inventory.service.InventoryPictureService;
import dev.chojo.ember.feature.lending.TestLending;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.entity.AgreementSigningWay;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LoanInvoice;
import dev.chojo.ember.feature.lending.handler.LoanChargeSeedHandler;
import dev.chojo.ember.feature.lending.handler.RentalAgreementApprovalHandler;
import dev.chojo.ember.feature.lending.repository.InventoryShareRepository;
import dev.chojo.ember.feature.lending.repository.LendingAgreementRepository;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingInvoicingRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingSettingsRepository;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.lending.repository.LoanInvoiceRepository;
import dev.chojo.ember.feature.lending.repository.RentalSettingsRepository;
import dev.chojo.ember.feature.lending.service.AgreementSignatures;
import dev.chojo.ember.feature.lending.service.BorrowerLoans;
import dev.chojo.ember.feature.lending.service.GuestLoanService;
import dev.chojo.ember.feature.lending.service.InventoryShareService;
import dev.chojo.ember.feature.lending.service.LendingCartService;
import dev.chojo.ember.feature.lending.service.LendingCatalog;
import dev.chojo.ember.feature.lending.service.LendingCatalogDocuments;
import dev.chojo.ember.feature.lending.service.LendingGuestSweeper;
import dev.chojo.ember.feature.lending.service.LendingInvoicingService;
import dev.chojo.ember.feature.lending.service.LendingPeriods;
import dev.chojo.ember.feature.lending.service.LendingRequestViewService;
import dev.chojo.ember.feature.lending.service.LendingTermsService;
import dev.chojo.ember.feature.lending.service.LoanChargeService;
import dev.chojo.ember.feature.lending.service.LoanDocuments;
import dev.chojo.ember.feature.lending.service.LoanInvoiceService;
import dev.chojo.ember.feature.lending.service.LoanPaperwork;
import dev.chojo.ember.feature.lending.service.LoanService;
import dev.chojo.ember.feature.lending.service.MemberCartService;
import dev.chojo.ember.feature.lending.service.MemberLoanService;
import dev.chojo.ember.feature.lending.service.OwnCatalogService;
import dev.chojo.ember.feature.lending.service.PublicCatalogService;
import dev.chojo.ember.feature.lending.service.PublicRentalService;
import dev.chojo.ember.feature.lending.service.RentalAgreements;
import dev.chojo.ember.feature.lending.service.RentalOpenness;
import dev.chojo.ember.feature.lending.service.RentalSettingsService;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.page.entity.PageVisibility;
import dev.chojo.ember.feature.page.service.PageService;
import dev.chojo.ember.feature.signing.repository.SigningKeyRepository;
import dev.chojo.ember.feature.signing.service.SigningCertificates;
import dev.chojo.ember.feature.signing.service.SigningKeyWrap;
import dev.chojo.ember.feature.signing.service.StationSigningKeys;
import dev.chojo.ember.feature.signing.service.TestSealing;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.TestFederationServices;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The beer bench rental of each demo station, seeded through the lending and finance services: the shelf offered to
 * members and the public at a price per week, the public rental open with a page showing its catalog, member loans
 * and guest rentals at every step with their charges, invoices issued, logged as sent, paid and cancelled, and rental
 * agreements signed by link and on site. No mail goes out, and seeding twice leaves one shelf.
 */
class DemoRentalSeederTest extends DemoTestBase {
    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);
    private static final LendingRepository loanRepository = new LendingRepository();

    private static final EmailService mail = mock(EmailService.class);

    private static DemoRunContext run;
    private static DemoRentalSeeder seeder;
    private static FinanceDemo finance;

    @BeforeAll
    static void seedTheRental() {
        run = seedDemoStations();
        finance = financeDemo(run.primaryStation().station(), Clock.systemUTC(), mail);
        finance.seeder().seed(run);
        seeder = rentalSeeder(finance);
        seeder.seed(run);
    }

    private static DemoRentalSeeder rentalSeeder(FinanceDemo finance) {
        var wiring = finance.wiring();
        var loanReference = new AtomicReference<LoanService>();
        var agreementReference = new AtomicReference<RentalAgreements>();
        var invoiceReference = new AtomicReference<LoanInvoiceService>();
        var guests = new LendingGuestRepository();
        var borrowerLoans = new BorrowerLoans(loanRepository, stationRepo);
        var invoicing = new LendingInvoicingService(
                new LendingInvoicingRepository(),
                finance.access(),
                new FinanceAccountRepository(),
                new FinanceFundRepository(),
                new FinanceCategoryRepository(),
                new FinanceHolderRepository());
        var charges = new LoanChargeService(
                new LoanChargeRepository(),
                loanRepository,
                stationRepo,
                invoicing,
                invoiceReference::get,
                borrowerLoans);
        var bus = new DomainEventBus(Set.of(
                new LoanChargeSeedHandler(loanRepository, loanReference::get, charges),
                new RentalAgreementApprovalHandler(agreementReference::get)));
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        var loans = newLoanService(bus, availability);
        loanReference.set(loans);

        var views = new LendingRequestViewService(
                loans,
                loanRepository,
                stationRepo,
                inventoryRepo,
                stationMemberRepo,
                accountRepo,
                mock(EventCrudService.class),
                new LoanDocumentRepository(),
                new LoanDepositRepository());
        var papers = new LoanDocumentRepository();
        var agreementRecords = new LendingAgreementRepository();
        var paperwork = new LoanPaperwork(
                loanRepository,
                guests,
                views,
                papers,
                agreementRecords,
                stationRepo,
                wiring.templates(),
                wiring.generator(),
                wiring.generation(),
                memberDocumentRepo,
                wiring.documents(),
                new LoanChargeRepository(),
                new LoanDepositRepository());
        var keys = new StationSigningKeys(
                new SigningKeyRepository(),
                new SigningCertificates(),
                new SigningKeyWrap(SECRET),
                stationRepo,
                new Api());
        var signatures = new AgreementSignatures(
                paperwork,
                papers,
                agreementRecords,
                memberDocumentRepo,
                wiring.documents(),
                new SealedDocumentService(memberDocumentRepo, new SealedVersionRepository(), wiring.documents()),
                new DocumentGenerationRepository(),
                new DocumentTemplateRepository(),
                keys,
                TestSealing.withoutTimestamps());
        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(anyInt(), eq(StationModule.INVENTORY_RENTAL))).thenReturn(true);
        when(modules.disabledAt(anyInt())).thenReturn(Set.of());
        var agreements = new RentalAgreements(
                agreementRecords,
                loanRepository,
                guests,
                stationRepo,
                wiring.templates(),
                wiring.generator(),
                paperwork,
                signatures,
                mock(SubmitterHashService.class),
                modules);
        agreementReference.set(agreements);
        var loanInvoices = new LoanInvoiceService(
                loanRepository,
                guests,
                stationRepo,
                new LoanChargeRepository(),
                new LoanInvoiceRepository(),
                invoicing,
                finance.documents(),
                new FinanceDocumentRepository(),
                finance.claims(),
                mock(InvoicePaymentCodes.class),
                newPlaceholderResolver(Clock.systemUTC()),
                paperwork,
                borrowerLoans);
        invoiceReference.set(loanInvoices);

        var shares = new InventoryShareService(
                new InventoryShareRepository(),
                TestFederationServices.of(new FederationRepository(), stationRepo),
                inventoryRepo,
                artRepo,
                new ShareGroupTargets());
        var terms = new LendingTermsService(new LendingTermsRepository(), shares);
        var periods = new LendingPeriods(new LendingSettingsRepository());
        var media = mock(MediaLibraryService.class);
        var pictures = mock(InventoryPictureService.class);
        var catalog = new OwnCatalogService(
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
                pictures,
                mock(LendingCatalogDocuments.class),
                media,
                inventoryRepo,
                periods);
        var lists = new LendingCartRepository();
        var carts = new LendingCartService(
                lists,
                loanRepository,
                loans,
                mock(FederatedLendingService.class),
                mock(LendingCatalogService.class),
                stationRepo,
                mock(FederationFanout.class));
        var rentalSettings = new RentalSettingsRepository();
        var rental = new RentalSettingsService(rentalSettings, stationMemberRepo, mail, new Lending(), periods);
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
                periods,
                TestLending.deposits());
        var openness = new RentalOpenness(rentalSettings, modules);
        var publicCatalog = new PublicCatalogService(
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
                pictures,
                mock(LendingCatalogDocuments.class),
                media,
                inventoryRepo,
                rental,
                openness,
                periods);
        var publicRental = new PublicRentalService(
                publicCatalog,
                rental,
                guestLoans,
                loans,
                guests,
                loanRepository,
                stationRepo,
                stationMemberRepo,
                inventoryRepo,
                artRepo,
                mock(SubmitterHashService.class),
                mail,
                mock(Notifier.class),
                openness,
                invoicing);
        var pages = new PageService(
                pageRepo,
                contentBlocks(),
                media,
                new CellDescriptions(media, (stationId, pageUid) -> Optional.empty()),
                stationMemberRepo,
                mock(AvatarService.class),
                stationRepo);
        return new DemoRentalSeeder(
                inventoryRepo,
                artRepo,
                pictures,
                shares,
                terms,
                periods,
                rentalSettings,
                rental,
                new MemberCartService(carts, catalog, stationRepo),
                new MemberLoanService(
                        lists,
                        loanRepository,
                        loans,
                        catalog,
                        stationRepo,
                        stationMemberRepo,
                        mock(LoanDocuments.class),
                        media,
                        periods,
                        TestLending.deposits()),
                loans,
                loanRepository,
                guests,
                guestLoans,
                publicRental,
                charges,
                invoicing,
                loanInvoices,
                new LoanInvoiceRepository(),
                agreements,
                signatures,
                wiring.templates(),
                new FinanceAccountRepository(),
                new FinanceCategoryRepository(),
                new FinanceDocumentRepository(),
                finance.access(),
                finance.invoices(),
                finance.payments(),
                pages,
                new DemoSessions(accountRepo, stationMemberRepo, memberPermissionResolver),
                new DemoClock(Clock.systemUTC()));
    }

    /** The station's own benches and tables go to its members and the public, a bench at 5 € per week. */
    @Test
    void theShelfIsOfferedAtAPricePerWeek() {
        for (var station : run.stations()) {
            var shelf = inventoryRepo.findByStation(station.stationId()).stream()
                    .filter(inventory -> DemoRentalSeeder.SHELF.equals(inventory.name()))
                    .toList();
            assertEquals(1, shelf.size());
            var bench = artRepo.findByName(shelf.getFirst().id(), DemoShelves.BEER_BENCH)
                    .orElseThrow();
            var publicTerms = new LendingTermsRepository()
                    .findByStation(station.stationId(), LendingAudience.PUBLIC).stream()
                            .filter(row -> bench.id()
                                    == Optional.ofNullable(row.artId()).orElse(0))
                            .findFirst()
                            .orElseThrow();
            assertEquals(DemoRentalSeeder.BENCH_WEEK_CENTS, publicTerms.price().weekCents());
            assertTrue(new RentalSettingsRepository()
                    .find(station.stationId())
                    .orElseThrow()
                    .enabled());
            var page = pageRepo.findBySlugAndStation("bierbaenke-mieten", station.stationId())
                    .orElseThrow();
            assertEquals(PageVisibility.PUBLIC, page.visibility());
            assertTrue(contentBlocks().loadRows(Objects.requireNonNull(page.containerId())).stream()
                    .flatMap(row -> row.cells().stream())
                    .anyMatch(cell -> cell.contentType() == CellContentType.RENTAL_CATALOG));
        }
    }

    /** Members borrow at every step, and guests wait to confirm, wait for an answer, are agreed, out and back. */
    @Test
    void loansStandAtEveryStep() {
        for (var station : run.stations()) {
            var loans = loanRepository.findRequestsByStation(station.station().uid());
            assertEquals(
                    List.of(
                            LendingStatus.REQUESTED,
                            LendingStatus.APPROVED,
                            LendingStatus.LENT,
                            LendingStatus.LENT,
                            LendingStatus.RETURNED),
                    statuses(loans, BorrowerKind.MEMBER));
            assertEquals(
                    List.of(
                            LendingStatus.REQUESTED,
                            LendingStatus.APPROVED,
                            LendingStatus.LENT,
                            LendingStatus.RETURNED,
                            LendingStatus.RETURNED),
                    statuses(loans, BorrowerKind.GUEST));
            assertEquals(
                    1,
                    new LendingGuestRepository()
                            .countPending(
                                    station.stationId(),
                                    "erika.mustermann@example.org",
                                    LendingGuestSweeper.UNCONFIRMED_HOURS));
            LocalDate today =
                    new DemoClock(Clock.systemUTC()).of(station.station()).today();
            assertTrue(
                    loans.stream()
                            .anyMatch(loan -> loan.borrowerKind() == BorrowerKind.MEMBER
                                    && loan.status() == LendingStatus.LENT
                                    && loan.requestedDateTo().isBefore(today)),
                    "a member's loan is overdue");
            var chargeRecords = new LoanChargeRepository();
            assertTrue(loans.stream()
                    .filter(loan -> loan.status() != LendingStatus.REQUESTED)
                    .allMatch(loan -> !chargeRecords.find(loan.id()).isEmpty()));
        }
    }

    /**
     * Every guest asked on the public page: the confirmed requests keep the guest's consent, their answer to the
     * station's question and their billing address, and the requests are invoiced on the association's giro account.
     */
    @Test
    void guestsAskedOnThePublicPage() {
        var guests = new LendingGuestRepository();
        for (var station : run.stations()) {
            assertEquals(
                    1,
                    new RentalSettingsRepository().fields(station.stationId()).size());
            var invoicing =
                    new LendingInvoicingRepository().find(station.stationId()).orElseThrow();
            assertEquals(
                    DemoFinanceSeeder.GIRO,
                    new FinanceAccountRepository()
                            .findById(invoicing.accountId())
                            .orElseThrow()
                            .name());
            var guestLoans = loanRepository
                    .findRequestsByStation(station.station().uid())
                    .stream()
                    .filter(loan -> loan.borrowerKind() == BorrowerKind.GUEST)
                    .toList();
            assertEquals(5, guestLoans.size());
            for (var loan : guestLoans) {
                assertNull(loan.createdBy(), "asked by the guest: " + loan.borrowerName());
                assertNotNull(loanRepository.findGuestConsentAt(loan.id()), "consent: " + loan.borrowerName());
                assertTrue(loanRepository.billingAddress(loan.id()).isPresent(), "billing: " + loan.borrowerName());
                var guest = guests.findById(Objects.requireNonNull(loan.borrowerGuestId()))
                        .orElseThrow();
                assertTrue(guest.answers().contains("Wie viele Gäste"), "answer: " + loan.borrowerName());
            }
        }
    }

    /**
     * The invoices stand issued, paid in full and cancelled with a second one issued, and the sealed agreements and
     * the mails are as the guests would find them, with no mail sent.
     */
    @Test
    void invoicesAreIssuedPaidAndCancelledWithoutAMail() {
        var invoiceRecords = new LoanInvoiceRepository();
        for (var station : run.stations()) {
            var byGuest = loanRepository.findRequestsByStation(station.station().uid()).stream()
                    .filter(loan -> loan.borrowerKind() == BorrowerKind.GUEST)
                    .collect(Collectors.toMap(LendingRequest::borrowerName, LendingRequest::id));
            var paid = invoiceRecords
                    .findByRequest(byGuest.get("Gartenfreunde Musterstadt"))
                    .getFirst();
            assertEquals(ClaimState.SETTLED, claimOf(station, paid).state());
            var reissued = invoiceRecords.findByRequest(byGuest.get("Musikverein Harmonie"));
            assertEquals(2, reissued.size());
            assertFalse(claimOf(station, reissued.getFirst()).cancelled());
            assertTrue(claimOf(station, reissued.getLast()).cancelled());
            var reissuedIds = reissued.stream().map(LoanInvoice::invoiceId).toList();
            assertEquals(
                    reissuedIds.stream().collect(Collectors.toMap(id -> id, id -> byGuest.get("Musikverein Harmonie"))),
                    invoiceRecords.requestsOf(reissuedIds),
                    "both invoices lead back to their loan");
            var issued = invoiceRecords
                    .findByRequest(byGuest.get("Sportverein Musterstadt"))
                    .getFirst();
            assertEquals(ClaimState.OPEN, claimOf(station, issued).state());
        }
        assertTrue(invoiceRecords.requestsOf(List.of()).isEmpty());
        verify(mail, never())
                .sendLendingGuestEmail(
                        anyInt(), anyString(), anyString(), anyString(), anyString(), anyString(), any(), any(), any());
        verify(mail, never()).sendFinanceDocument(anyInt(), any(), any(), any(), any(), any(), any(), any());
    }

    /**
     * An agreed guest loan carries charges per unit used and its agreement, signed by link or on site, and the
     * invoices stand issued, mailed, paid and cancelled with a second one issued.
     */
    @Test
    void guestLoansCarryChargesAgreementsAndInvoices() {
        var chargeRecords = new LoanChargeRepository();
        var invoiceRecords = new LoanInvoiceRepository();
        var agreementRecords = new LendingAgreementRepository();
        var loanDocuments = new LoanDocumentRepository();
        var documentRecords = new FinanceDocumentRepository();
        for (var station : run.stations()) {
            var guestLoans = loanRepository
                    .findRequestsByStation(station.station().uid())
                    .stream()
                    .filter(loan ->
                            loan.borrowerKind() == BorrowerKind.GUEST && loan.status() != LendingStatus.REQUESTED)
                    .toList();
            assertEquals(4, guestLoans.size());
            for (var loan : guestLoans) {
                var weeks = chargeRecords.find(loan.id()).stream()
                        .filter(charge -> "Wochen".equals(charge.unit()))
                        .toList();
                assertEquals(2, weeks.size(), "one charge per kind and unit: " + loan.borrowerName());
                assertTrue(
                        weeks.stream().anyMatch(charge -> charge.text().endsWith(DemoShelves.BEER_BENCH))
                                && weeks.stream()
                                        .anyMatch(charge -> charge.text().endsWith(DemoShelves.BEER_TABLE)),
                        "the charges name the benches and the tables: " + loan.borrowerName());
                var signature = signatureOf(loan, loanDocuments, agreementRecords);
                assertTrue(signature.isPresent(), "signed: " + loan.borrowerName());
                assertTrue(
                        memberDocumentRepo
                                .findById(signature.get().documentId())
                                .orElseThrow()
                                .sealed(),
                        "sealed: " + loan.borrowerName());
            }
            var ways = guestLoans.stream()
                    .map(loan -> signatureOf(loan, loanDocuments, agreementRecords)
                            .orElseThrow()
                            .way())
                    .distinct()
                    .toList();
            assertTrue(ways.containsAll(List.of(AgreementSigningWay.LINK, AgreementSigningWay.WITNESSED)));
            long mailed = guestLoans.stream()
                    .flatMap(loan -> invoiceRecords.findByRequest(loan.id()).stream())
                    .filter(invoice -> invoice.financeDocumentId() != null)
                    .filter(invoice -> !documentRecords
                            .mailsOf(invoice.financeDocumentId())
                            .isEmpty())
                    .count();
            assertEquals(1, mailed);
            assertTrue(guestLoans.stream()
                    .anyMatch(loan -> invoiceRecords.findByRequest(loan.id()).size() == 2));
        }
    }

    /** A station whose shelf is there keeps it as it is. */
    @Test
    void seedingTwiceLeavesOneShelf() {
        seeder.seed(run);
        for (var station : run.stations()) {
            assertEquals(
                    1,
                    inventoryRepo.findByStation(station.stationId()).stream()
                            .filter(inventory -> DemoRentalSeeder.SHELF.equals(inventory.name()))
                            .count());
        }
    }

    private static InvoiceClaimState claimOf(DemoStationContext station, LoanInvoice invoice) {
        return finance.claims()
                .stateOfInvoice(station.stationId(), Objects.requireNonNull(invoice.invoiceId()))
                .orElseThrow();
    }

    private static Optional<AgreementSignature> signatureOf(
            LendingRequest loan, LoanDocumentRepository loanDocuments, LendingAgreementRepository agreementRecords) {
        return loanDocuments.findByLoan(loan.id()).stream()
                .flatMap(document -> agreementRecords.findByDocument(document.documentId()).stream())
                .findFirst();
    }

    private static List<LendingStatus> statuses(List<LendingRequest> loans, BorrowerKind kind) {
        return loans.stream()
                .filter(loan -> loan.borrowerKind() == kind)
                .map(LendingRequest::status)
                .sorted()
                .toList();
    }
}
