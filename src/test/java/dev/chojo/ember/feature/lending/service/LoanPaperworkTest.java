/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.documents.entity.DocumentKind;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.GeneratorTestBase;
import dev.chojo.ember.feature.generator.service.TemplateLibrary;
import dev.chojo.ember.feature.generator.service.TemplateRequestBuilder;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.entity.ItemOwner;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.entity.LoanDocumentKind;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.repository.LendingAgreementRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.station.entity.Station;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The rental agreement of a loan is drawn from the station's template, filed bound to no member as a document kept
 * apart from every document list, and read by the lending managers through the loan only.
 */
class LoanPaperworkTest extends GeneratorTestBase {
    private static Wiring wiring;
    private static LoanPaperwork paperwork;
    private static LoanService loans;
    private static LendingRepository loanRepository;
    private static Station lender;
    private static StationMember manager;
    private static int guestId;
    private static int tents;
    private static int tentKind;
    private static int tent;
    private static int agreementTemplate;

    @BeforeAll
    static void setup() {
        lender = stationRepo.create("Paperwork Lender");
        onTheTestClock(lender);
        wiring = wire(lender);
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        loans = newLoanService(new DomainEventBus(Set.of()), availability);
        loanRepository = new LendingRepository();
        var guests = new LendingGuestRepository();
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
        paperwork = new LoanPaperwork(
                loanRepository,
                guests,
                views,
                new LoanDocumentRepository(),
                new LendingAgreementRepository(),
                stationRepo,
                wiring.templates(),
                wiring.generator(),
                wiring.generation(),
                memberDocumentRepo,
                wiring.documents(),
                new LoanChargeRepository(),
                new LoanDepositRepository());

        manager = stationMemberRepo.create(
                lender.id(),
                accountRepo
                        .create("paperwork-manager@test.com", "Nora", "Fülling")
                        .id());
        guestId = guests.saveConfirmed(lender.id(), "Kegelclub Musterstadt", "kegel@test.com", "0171 1234", "[]")
                .id();
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        tentKind = artRepo.create(tents, "Zelt", "", 0).id();
        tent = inventoryRepo
                .createItem(tents, "PZ-1", "Zelt 1", null, tentKind, null, ItemOwner.STATION, null)
                .id();
        agreementTemplate = agreement(
                "Mietvertrag",
                "Vertrag mit {{loan.borrowerName}}, Telefon {{loan.phone}}, {{loan.period}}: {{loan.pieces}}");
    }

    /**
     * The agreement prints the loan and is filed with it: a document of its own kind, bound to nobody, its log entry
     * recording the guest instead of a member and left out of the station's generation log. The lending managers list
     * it and download it through the loan.
     */
    @Test
    void anAgreementIsFiledWithTheLoanBoundToNobody() {
        var loan = guestLoan();
        int line = loanRepository.findItemsByRequest(loan.id()).getFirst().id();
        loanRepository.assignItem(line, tent);

        var filed = paperwork.fileAgreement(lender.id(), loan.id(), agreementTemplate, manager.id());

        assertEquals(LoanDocumentKind.RENTAL_AGREEMENT, filed.kind());
        assertEquals(List.of(filed), paperwork.documentsOf(lender.id(), loan.id()));
        var document = memberDocumentRepo.findById(filed.documentId()).orElseThrow();
        assertEquals(DocumentKind.RENTAL_AGREEMENT, document.kind());
        assertTrue(document.keptApart());
        assertTrue(memberDocumentRepo.hasNoMembers(document.id()));
        String text = wiring.textOf(document.id());
        assertTrue(text.contains("Kegelclub Musterstadt"), text);
        assertTrue(text.contains("0171 1234"), text);
        assertTrue(text.contains("Zelt 1 (PZ-1)"), text);
        assertTrue(filed.fileName().contains("Kegelclub Musterstadt"), filed.fileName());

        int generationId = query("SELECT id FROM document_generation WHERE document_id = :id;")
                .single(call().bind("id", document.id()))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
        var entry = wiring.log().findById(generationId).orElseThrow();
        assertNull(entry.memberId());
        assertEquals("Kegelclub Musterstadt", entry.subjectName());
        assertEquals(manager.id(), entry.generatedBy());
        assertTrue(wiring.log().forStation(lender.id(), 50, 0).stream()
                .noneMatch(logged -> Integer.valueOf(document.id()).equals(logged.documentId())));

        var file = paperwork.fileOf(lender.id(), loan.id(), document.id());
        assertEquals("application/pdf", file.content().contentType());
        assertEquals(document.fileName(), file.fileName());
    }

    /** Another station's loan, or another loan's document, reads as though there were none. */
    @Test
    void theAgreementIsReadThroughItsOwnLoanAtItsOwnStationOnly() {
        var loan = guestLoan();
        var other = guestLoan();
        var filed = paperwork.fileAgreement(lender.id(), loan.id(), agreementTemplate, null);
        var stranger = stationRepo.create("Paperwork Stranger");

        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> paperwork.documentsOf(stranger.id(), loan.id()));
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> paperwork.fileOf(stranger.id(), loan.id(), filed.documentId()));
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> paperwork.fileAgreement(stranger.id(), loan.id(), agreementTemplate, null));
        refused(
                FederationRefusal.LENDING_LOAN_DOCUMENT_UNKNOWN,
                () -> paperwork.fileOf(lender.id(), other.id(), filed.documentId()));
        assertEquals(List.of(), paperwork.documentsOf(lender.id(), other.id()));
    }

    /**
     * Only a rental agreement template of the station draws an agreement, and one whose values the loan does not have
     * is refused before anything is filed.
     */
    @Test
    void onlyACompleteRentalAgreementIsFiled() {
        var loan = guestLoan();
        int memberTemplate = wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateRequestBuilder.letter("Kein Vertrag", "x").build(),
                        manager.id())
                .id();
        int withoutAddress =
                agreement("Vertrag mit Anschrift", "{{loan.billingAddress}}: {{loan.lines}} für {{loan.period}}");

        refused(
                FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNFIT,
                () -> paperwork.fileAgreement(lender.id(), loan.id(), memberTemplate, manager.id()));
        refused(
                FederationRefusal.LENDING_AGREEMENT_INCOMPLETE,
                () -> paperwork.fileAgreement(lender.id(), loan.id(), withoutAddress, manager.id()));
        assertEquals(List.of(), paperwork.documentsOf(lender.id(), loan.id()));
    }

    /**
     * A loan to a member gets no rental agreement, and an archived template or another station's draws none either.
     */
    @Test
    void onlyAGuestsLoanGetsAnAgreementFromATemplateInUseHere() {
        var member = stationMemberRepo.create(
                lender.id(),
                accountRepo.create("paperwork-member@test.com", "Mia", "Muster").id());
        LocalDate first = LocalDate.now().plusDays(20);
        var memberLoan = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Member(member.id(), "Mia Muster"),
                first,
                first.plusDays(1),
                "",
                manager.id(),
                List.of(new LoanLine(tents, null, tentKind, 1, null, null)),
                null,
                true);
        refused(
                FederationRefusal.LENDING_AGREEMENT_GUESTS_ONLY,
                () -> paperwork.fileAgreement(lender.id(), memberLoan.id(), agreementTemplate, manager.id()));
        assertEquals(List.of(), paperwork.documentsOf(lender.id(), memberLoan.id()));

        var loan = guestLoan();
        int archived = agreement("Alter Mietvertrag", "{{loan.borrowerName}}: {{loan.lines}} für {{loan.period}}");
        wiring.templates().setArchived(wiring.owner(), archived, true, manager.id(), false);
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_ARCHIVED,
                () -> paperwork.fileAgreement(lender.id(), loan.id(), archived, manager.id()));
        var elsewhere = wire(stationRepo.create("Paperwork Elsewhere"));
        int foreign = elsewhere
                .templates()
                .create(
                        elsewhere.owner(),
                        TemplateRequestBuilder.letter("Fremder Mietvertrag", "{{loan.borrowerName}}")
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        manager.id())
                .id();
        refused(
                DocumentRefusal.DOCUMENT_TEMPLATE_NOT_HERE,
                () -> paperwork.fileAgreement(lender.id(), loan.id(), foreign, manager.id()));
        assertEquals(List.of(), paperwork.documentsOf(lender.id(), loan.id()));
    }

    /** The billing address the loan keeps is what an agreement or an invoice prints. */
    @Test
    void theFactsCarryTheBillingAddressTheLoanKeeps() {
        var loan = guestLoan();
        new LendingRepository().setBillingAddress(loan.id(), "Kegelclub Musterstadt\nAm Markt 2");

        assertEquals(
                "Kegelclub Musterstadt\nAm Markt 2", paperwork.factsOf(loan).billingAddress());
    }

    /** What a loan states: the borrower as the loan keeps them, the guest's phone, the days, the lines and the deposit. */
    @Test
    void theFactsOfALoanComeFromTheLoanAndItsGuest() {
        var loan = guestLoan();

        var facts = paperwork.factsOf(loan);

        assertEquals("Kegelclub Musterstadt", facts.borrowerName());
        assertEquals("0171 1234", facts.phone());
        assertNull(facts.billingAddress(), "no address until the guest or a manager gives one");
        assertEquals(loan.requestedDateFrom(), facts.dateFrom());
        assertEquals(loan.requestedDateTo(), facts.dateTo());
        assertEquals("Sommerfest", facts.occasion());
        assertEquals(1, facts.lines().size());
        assertEquals(2, facts.lines().getFirst().quantity());
        assertEquals(List.of(), facts.pieces());
        assertNull(facts.depositCents(), "no deposit where the loan asks none");

        new LoanDepositRepository().fix(loan.id(), 3000);
        assertEquals(3000, paperwork.factsOf(loan).depositCents());
    }

    /** The items table of the agreement lists what the loan charges with the total, and before any charge only how many. */
    @Test
    void theItemsTablePrintsTheChargesOnceThereAreAny() {
        int template = wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateRequestBuilder.letter("Mietvertrag Gegenstände")
                                .body(List.of(
                                        TemplateRequestBuilder.row(
                                                TemplateRequestBuilder.text("{{loan.borrowerName}}, {{loan.period}}")),
                                        TemplateRequestBuilder.row(TemplateRequestBuilder.loanLines())))
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        manager.id())
                .id();
        var priced = guestLoan();
        new LoanChargeRepository()
                .replace(
                        priced.id(),
                        List.of(
                                new LoanCharge("Zelt Wochenende", BigDecimal.valueOf(2), "Stück", 2500, 0),
                                new LoanCharge("Reinigung", BigDecimal.ONE, null, 1000, 0)));
        var unpriced = guestLoan();

        String withCharges = wiring.textOf(paperwork
                .fileAgreement(lender.id(), priced.id(), template, manager.id())
                .documentId());
        String withoutCharges = wiring.textOf(paperwork
                .fileAgreement(lender.id(), unpriced.id(), template, manager.id())
                .documentId());

        assertTrue(withCharges.contains("Zelt Wochenende"), withCharges);
        assertTrue(withCharges.contains("Reinigung"), withCharges);
        assertTrue(withCharges.contains("Gesamtbetrag"), withCharges);
        assertTrue(withCharges.contains("60,00"), withCharges);
        assertTrue(withoutCharges.contains("Gegenstand"), withoutCharges);
        assertTrue(withoutCharges.contains("Zelt"), withoutCharges);
        assertFalse(withoutCharges.contains("Gesamtbetrag"), withoutCharges);
    }

    /**
     * The library's rental agreement is drawn for a guest who gave no billing address: the guest's name stands in for
     * it, the phone and the occasion are printed, and the items stand in their table.
     */
    @Test
    void theLibrarysRentalAgreementIsDrawnForAGuestWithoutAddress() {
        int template = wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateLibrary.require(TemplateLibrary.RENTAL_AGREEMENT)
                                .template()
                                .named("Mietvertrag aus der Bibliothek"),
                        manager.id())
                .id();
        var loan = guestLoan();

        String text = wiring.textOf(paperwork
                .fileAgreement(lender.id(), loan.id(), template, manager.id())
                .documentId());

        assertTrue(text.contains("Kegelclub Musterstadt"), text);
        assertTrue(text.contains("Telefon: 0171 1234"), text);
        assertTrue(text.contains("Anlass: Sommerfest."), text);
        assertTrue(text.contains("Mietgegenstände"), text);
        assertTrue(text.contains("Zelt"), text);
        assertTrue(text.contains("Miete und Zahlung"), text);
    }

    /** A guest who gave neither a phone nor an occasion gets the agreement without those lines. */
    @Test
    void theLibrarysRentalAgreementLeavesOutWhatTheGuestDidNotGive() {
        int template = wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateLibrary.require(TemplateLibrary.RENTAL_AGREEMENT)
                                .template()
                                .named("Mietvertrag ohne Angaben"),
                        manager.id())
                .id();
        int quiet = new LendingGuestRepository()
                .saveConfirmed(lender.id(), "Skatrunde Musterstadt", "skat@test.com", null, "[]")
                .id();
        LocalDate first = LocalDate.now().plusDays(12);
        var loan = loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Guest(quiet, "Skatrunde Musterstadt"),
                first,
                first.plusDays(1),
                "",
                manager.id(),
                List.of(new LoanLine(tents, null, tentKind, 1, null, null)),
                null,
                true);

        String text = wiring.textOf(paperwork
                .fileAgreement(lender.id(), loan.id(), template, manager.id())
                .documentId());

        assertTrue(text.contains("Skatrunde Musterstadt"), text);
        assertFalse(text.contains("Telefon:"), text);
        assertFalse(text.contains("Anlass:"), text);
        assertTrue(text.contains("Mietgegenstände"), text);
    }

    private static LendingRequest guestLoan() {
        LocalDate first = LocalDate.now().plusDays(10);
        return loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Guest(guestId, "Kegelclub Musterstadt"),
                first,
                first.plusDays(2),
                "Sommerfest",
                manager.id(),
                List.of(new LoanLine(tents, null, tentKind, 2, null, null)),
                null,
                true);
    }

    private static int agreement(String name, String body) {
        return wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateRequestBuilder.letter(name, body)
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        manager.id())
                .id();
    }

    private static void refused(Refusal refusal, Executable action) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, action).refusal());
    }
}
