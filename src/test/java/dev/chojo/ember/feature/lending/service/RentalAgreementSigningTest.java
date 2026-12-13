/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.conf.file.elements.Signing;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.documents.repository.SealedVersionRepository;
import dev.chojo.ember.feature.documents.service.SealedDocumentService;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.equipment.service.EquipmentAvailabilityService;
import dev.chojo.ember.feature.events.service.EventCrudService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.repository.DocumentGenerationRepository;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.service.GeneratorTestBase;
import dev.chojo.ember.feature.generator.service.TemplateRequestBuilder;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.lending.entity.AgreementSigningWay;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.repository.LendingAgreementRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.lending.service.RentalAgreements.AgreementSettingsChange;
import dev.chojo.ember.feature.lending.service.RentalAgreements.GuestSigning;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.signing.repository.SigningKeyRepository;
import dev.chojo.ember.feature.signing.service.PdfSealer;
import dev.chojo.ember.feature.signing.service.SigningCertificates;
import dev.chojo.ember.feature.signing.service.SigningKeyWrap;
import dev.chojo.ember.feature.signing.service.StationKeyRevocations;
import dev.chojo.ember.feature.signing.service.StationSigningKeys;
import dev.chojo.ember.feature.signing.service.TestSignatures;
import dev.chojo.ember.feature.signing.service.TimestampServices;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.util.Sha256;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.row;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.signature;
import static dev.chojo.ember.feature.generator.service.TemplateRequestBuilder.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The rental agreement of a guest loan: drawn on approval from the station's template, signed by the guest on their
 * page or in front of a witness, sealed with the station's key once, and waited for before the handout where the
 * station asks for it.
 */
class RentalAgreementSigningTest extends GeneratorTestBase {
    private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);

    private static final AtomicBoolean RENTING = new AtomicBoolean(true);

    private static Wiring wiring;
    private static LoanPaperwork paperwork;
    private static LendingRequestViewService views;
    private static LoanService loans;
    private static RentalAgreements agreements;
    private static AgreementSignatures signatures;
    private static LendingGuestRepository guests;
    private static SealedVersionRepository versions;
    private static Station lender;
    private static StationMember manager;
    private static StationSession session;
    private static int guestId;
    private static int tents;
    private static int tentKind;
    private static int agreementTemplate;

    @BeforeAll
    static void setup() {
        lender = stationRepo.create("Agreement Lender");
        onTheTestClock(lender);
        wiring = wire(lender);
        var availability = new EquipmentAvailabilityService(
                new EquipmentAvailabilityRepository(), new EquipmentNeedRepository(), eventRepo, occurrenceCalendar);
        loans = newLoanService(new DomainEventBus(Set.of()), availability);
        var loanRepository = new LendingRepository();
        guests = new LendingGuestRepository();
        views = new LendingRequestViewService(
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
        paperwork = new LoanPaperwork(
                loanRepository,
                guests,
                views,
                papers,
                new LendingAgreementRepository(),
                stationRepo,
                wiring.templates(),
                wiring.generator(),
                wiring.generation(),
                memberDocumentRepo,
                wiring.documents(),
                new LoanChargeRepository(),
                new LoanDepositRepository());
        versions = new SealedVersionRepository();
        var keyRepo = new SigningKeyRepository();
        var wrap = new SigningKeyWrap(SECRET);
        var keys = new StationSigningKeys(keyRepo, new SigningCertificates(), wrap, stationRepo, new Api());
        var sealer = new PdfSealer(withoutTimestamps(), mock(StationKeyRevocations.class));
        var agreementRepository = new LendingAgreementRepository();
        signatures = new AgreementSignatures(
                paperwork,
                papers,
                agreementRepository,
                memberDocumentRepo,
                wiring.documents(),
                new SealedDocumentService(memberDocumentRepo, versions, wiring.documents()),
                new DocumentGenerationRepository(),
                new DocumentTemplateRepository(),
                keys,
                sealer);
        agreements = new RentalAgreements(
                agreementRepository,
                loanRepository,
                guests,
                stationRepo,
                wiring.templates(),
                wiring.generator(),
                paperwork,
                signatures,
                submitters(),
                modulesOn());

        manager = stationMemberRepo.create(
                lender.id(),
                accountRepo
                        .create("agreement-manager@test.com", "Nora", "Fülling")
                        .id());
        session = stationSession(manager, StationPermission.INVENTORY_LENDING_MANAGER);
        guestId = guests.saveConfirmed(lender.id(), "Kegelclub Musterstadt", "kegel@test.com", null, "[]")
                .id();
        tents = inventoryRepo
                .create(lender.id(), "Zelte", InventoryType.INTERNAL, false, false)
                .id();
        tentKind = artRepo.create(tents, "Zelt", "", 0).id();
        agreementTemplate = template("Mietvertrag", true);
        agreements.set(session, new AgreementSettingsChange(agreementTemplate, true));
    }

    /**
     * The station chooses one of its rental agreement templates with a line for the borrower; any other template is
     * refused, and the choice comes back with the templates to choose from.
     */
    @Test
    void theStationChoosesARentalAgreementTemplateWithALineForTheBorrower() {
        int unsigned = template("Mietvertrag ohne Linie", false);
        int memberTemplate = wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateRequestBuilder.letter("Kein Vertrag", "x").build(),
                        manager.id())
                .id();

        refused(
                FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNSIGNED,
                () -> agreements.set(session, new AgreementSettingsChange(unsigned, true)));
        refused(
                FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNFIT,
                () -> agreements.set(session, new AgreementSettingsChange(memberTemplate, true)));

        var view = agreements.set(session, new AgreementSettingsChange(agreementTemplate, true));
        assertEquals(agreementTemplate, view.templateId());
        assertTrue(view.templates().stream()
                .anyMatch(choice -> choice.id() == agreementTemplate && choice.asksBorrowerToSign()));
        assertTrue(
                view.templates().stream().anyMatch(choice -> choice.id() == unsigned && !choice.asksBorrowerToSign()));
    }

    /**
     * The guest signs on their page: the confirmed mail address is the evidence, the agreement is sealed and filed as
     * its current version, and the handout waits for it. An agreement is signed once.
     */
    @Test
    void theGuestSignsByLinkAndTheHandoutWaitsForIt() {
        var loan = approvedGuestLoan();
        agreements.draftOnApproval(loan.id());
        agreements.draftOnApproval(loan.id());
        var before = signatures.stateOf(loan.id()).orElseThrow();
        assertFalse(before.signed());
        assertEquals("Ich habe diesen Mietvertrag gelesen und stimme seinem Inhalt zu.", before.statement());
        assertEquals(1, new LoanDocumentRepository().findByLoan(loan.id()).size());

        refused(
                FederationRefusal.LENDING_AGREEMENT_UNSIGNED,
                () -> agreements.requireSignedBeforeHandout(lender.id(), loan.id()));
        refused(
                FederationRefusal.LENDING_AGREEMENT_NOT_CONFIRMED,
                () -> agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", false), "203.0.113.7"));

        var signed = agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", true), "203.0.113.7");

        assertEquals(AgreementSigningWay.LINK, signed.way());
        assertEquals("kegel@test.com", signed.mail());
        assertEquals(Sha256.hex(new byte[] {1, 2, 3}), submitterHashOf(signed.documentId()));
        assertEquals("Erika Gast", signed.signerName());
        assertEquals(before.statement(), signed.statement());
        var document = memberDocumentRepo.findById(signed.documentId()).orElseThrow();
        assertTrue(document.sealed());
        var current = versions.current(document.id()).orElseThrow();
        assertEquals(signed.sealedSha256(), current.sha256());
        assertEquals(
                signed.sealedSha256(),
                Sha256.hex(wiring.documents().read(document).orElseThrow()));
        agreements.requireSignedBeforeHandout(lender.id(), loan.id());
        refused(
                FederationRefusal.LENDING_AGREEMENT_SIGNED_ALREADY,
                () -> agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", true), "203.0.113.7"));
        refused(
                FederationRefusal.LENDING_AGREEMENT_SIGNED_ALREADY,
                () -> agreements.redraw(lender.id(), loan.id(), manager.id()));

        var view = agreements.forGuest(loan);
        assertNotNull(view);
        assertEquals("Erika Gast", view.signerName());
        assertFalse(view.canSign());
        assertTrue(view.required());
        var ofLoan = agreements.ofLoan(lender.id(), loan.id());
        assertNotNull(ofLoan);
        assertNotNull(ofLoan.signature());
    }

    /**
     * A row of the lending station's list marks the guest loan's current agreement, unsigned and then signed, in one
     * read for the whole list; the borrowing side and a loan without an agreement carry none.
     */
    @Test
    void theListMarksTheAgreementOfAGuestLoan() {
        var loan = approvedGuestLoan();
        var bare = approvedGuestLoan();
        agreements.draftOnApproval(loan.id());

        var drawn = views.describeAll(List.of(loan, bare), lender.id(), true);
        var agreement = drawn.getFirst().agreement();
        assertNotNull(agreement);
        assertFalse(agreement.signed());
        assertEquals(signatures.stateOf(loan.id()).orElseThrow().agreement().documentId(), agreement.documentId());
        assertNull(drawn.get(1).agreement());

        agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", true), "203.0.113.7");
        assertTrue(views.describe(loan, lender.id(), true).agreement().signed());
        assertTrue(new LoanDocumentRepository().findAgreementMarks(List.of()).isEmpty());
    }

    /** A witness records the borrower's signature the same way, recording the member in front of whom it was given. */
    @Test
    void aWitnessRecordsTheSignatureTheSameWay() {
        var loan = approvedGuestLoan();
        agreements.draftOnApproval(loan.id());

        var signed = signatures.record(
                lender.id(),
                loan.id(),
                new AgreementSignatures.Signing(
                        currentAgreement(loan),
                        "Erika Gast",
                        TestSignatures.drawn(),
                        true,
                        new AgreementSignatures.Way.Witnessed(manager.id(), "hash")));

        assertEquals(AgreementSigningWay.WITNESSED, signed.way());
        assertEquals(manager.id(), signed.witnessMemberId());
        assertNull(signed.mail());
        assertTrue(
                memberDocumentRepo.findById(signed.documentId()).orElseThrow().sealed());
    }

    /**
     * Only an agreed or handed out guest loan of the station is signed, and only once it has an agreement; another
     * station reads it as not there.
     */
    @Test
    void onlyAnAgreedGuestLoanWithAnAgreementIsSigned() {
        var loan = approvedGuestLoan();
        var stranger = stationRepo.create("Agreement Stranger");

        refused(
                FederationRefusal.LENDING_AGREEMENT_MISSING,
                () -> agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", true), "203.0.113.7"));
        agreements.draftOnApproval(loan.id());
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> signatures.record(
                        stranger.id(),
                        loan.id(),
                        new AgreementSignatures.Signing(
                                currentAgreement(loan),
                                "Erika Gast",
                                TestSignatures.drawn(),
                                true,
                                new AgreementSignatures.Way.Witnessed(1, null))));
        loans.markLent(loan.id(), lender.id());
        loans.markReturned(loan.id(), lender.id());
        refused(
                FederationRefusal.LENDING_AGREEMENT_CLOSED,
                () -> agreements.signAsGuest(
                        loans.findRequest(loan.id()).orElseThrow(),
                        guestSigning(loan, "Erika Gast", true),
                        "203.0.113.7"));
    }

    /**
     * Without a template no agreement is drawn and the handout waits for nothing; with the setting off the handout
     * does not wait either, though the agreement is drawn.
     */
    @Test
    void theHandoutWaitsOnlyWhereTheStationAsksForIt() {
        try {
            agreements.set(session, new AgreementSettingsChange(agreementTemplate, false));
            var unasked = approvedGuestLoan();
            agreements.draftOnApproval(unasked.id());
            assertTrue(signatures.stateOf(unasked.id()).isPresent());
            agreements.requireSignedBeforeHandout(lender.id(), unasked.id());

            agreements.set(session, new AgreementSettingsChange(null, true));
            var without = approvedGuestLoan();
            agreements.draftOnApproval(without.id());
            assertTrue(signatures.stateOf(without.id()).isEmpty());
            agreements.requireSignedBeforeHandout(lender.id(), without.id());
            assertNull(agreements.forGuest(without));
        } finally {
            agreements.set(session, new AgreementSettingsChange(agreementTemplate, true));
        }
    }

    private static String submitterHashOf(int documentId) {
        return query("SELECT submitter_hash FROM lending_agreement_signature WHERE document_id = :id;")
                .single(call().bind("id", documentId))
                .map(row -> row.getString("submitter_hash"))
                .first()
                .orElseThrow();
    }

    private static int currentAgreement(LendingRequest loan) {
        return signatures.stateOf(loan.id()).orElseThrow().agreement().documentId();
    }

    private static ModuleAvailability modulesOn() {
        var modules = mock(ModuleAvailability.class);
        when(modules.isOn(anyInt(), any())).thenAnswer(call -> RENTING.get());
        return modules;
    }

    private static SubmitterHashService submitters() {
        var submitters = mock(SubmitterHashService.class);
        when(submitters.hash(any(), anyInt())).thenReturn(new byte[] {1, 2, 3});
        return submitters;
    }

    private static TimestampServices withoutTimestamps() {
        var config = mock(Signing.class);
        when(config.timestamps()).thenReturn(false);
        return new TimestampServices(config);
    }

    /**
     * The guest signs the agreement they read: one drawn again in between is refused, so they read the new one first.
     */
    @Test
    void anAgreementDrawnAgainIsReadBeforeItIsSigned() {
        var loan = approvedGuestLoan();
        agreements.draftOnApproval(loan.id());
        var read = guestSigning(loan, "Erika Gast", true);
        agreements.redraw(lender.id(), loan.id(), manager.id());

        refused(FederationRefusal.LENDING_AGREEMENT_REPLACED, () -> agreements.signAsGuest(loan, read, "203.0.113.7"));
        agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", true), "203.0.113.7");
    }

    /**
     * A template that lost its line for the borrower draws no agreement on approval and none again, and an agreement
     * without the line is never signed, since nothing would show on it.
     */
    @Test
    void anAgreementWithoutALineForTheBorrowerIsNeitherDrawnNorSigned() {
        int edited = template("Mietvertrag bearbeitet", true);
        agreements.set(session, new AgreementSettingsChange(edited, true));
        try {
            wiring.templates()
                    .update(
                            wiring.owner(),
                            edited,
                            TemplateRequestBuilder.letter("Mietvertrag bearbeitet")
                                    .body(
                                            List.of(
                                                    row(
                                                            text(
                                                                    "Vertrag mit {{loan.borrowerName}} über {{loan.lines}} für {{loan.period}}"))))
                                    .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                    .build(),
                            manager.id());
            var loan = approvedGuestLoan();
            agreements.draftOnApproval(loan.id());
            assertTrue(signatures.stateOf(loan.id()).isEmpty());
            refused(
                    FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNSIGNED,
                    () -> agreements.redraw(lender.id(), loan.id(), manager.id()));

            paperwork.fileAgreement(lender.id(), loan.id(), edited, manager.id());
            refused(
                    FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNSIGNED,
                    () -> agreements.signAsGuest(loan, guestSigning(loan, "Erika Gast", true), "203.0.113.7"));
        } finally {
            agreements.set(session, new AgreementSettingsChange(agreementTemplate, true));
        }
    }

    /**
     * Before anything is drawn the managers read that an agreement is due and may draw it; another station's loan
     * reads as not there, for reading and for drawing alike.
     */
    @Test
    void theManagersDrawAMissingAgreementOfTheirOwnLoansOnly() {
        var loan = approvedGuestLoan();
        var stranger = stationRepo.create("Agreement Other");

        var due = agreements.ofLoan(lender.id(), loan.id());
        assertNotNull(due);
        assertNull(due.documentId());
        assertTrue(due.canDraw());
        assertTrue(due.requiredForHand());
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> agreements.ofLoan(stranger.id(), loan.id()));
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> agreements.redraw(stranger.id(), loan.id(), manager.id()));

        agreements.redraw(lender.id(), loan.id(), manager.id());
        var drawn = agreements.ofLoan(lender.id(), loan.id());
        assertNotNull(drawn);
        assertNotNull(drawn.documentId());
    }

    /** A signature without a picture, or with one that is no Base64, is refused before anything is drawn. */
    @Test
    void aSignatureNeedsAPicture() {
        var loan = approvedGuestLoan();
        agreements.draftOnApproval(loan.id());
        int documentId = currentAgreement(loan);

        refused(
                FederationRefusal.LENDING_AGREEMENT_NOT_CONFIRMED,
                () -> agreements.signAsGuest(
                        loan, new GuestSigning(documentId, "Erika Gast", true, null), "203.0.113.7"));
        refused(
                DocumentRefusal.SIGNATURE_IMAGE_NOT_A_PICTURE,
                () -> agreements.signAsGuest(
                        loan, new GuestSigning(documentId, "Erika Gast", true, "kein bild!"), "203.0.113.7"));
    }

    /** With the public rental switched off, the handout waits for no agreement and none is drawn. */
    @Test
    void withoutThePublicRentalNothingWaitsForAnAgreement() {
        RENTING.set(false);
        try {
            var loan = approvedGuestLoan();
            agreements.draftOnApproval(loan.id());
            assertTrue(signatures.stateOf(loan.id()).isEmpty());
            agreements.requireSignedBeforeHandout(lender.id(), loan.id());
        } finally {
            RENTING.set(true);
        }
    }

    /**
     * On site the witness's device shows the loan and its agreement, and the guest's signature is recorded with the
     * witness; another station's loan and a member's loan read as not there or not a guest's.
     */
    @Test
    void aGuestSignsOnSiteInFrontOfAWitness() {
        var witnessed = new WitnessedAgreements(signatures, submitters(), paperwork);
        var loan = approvedGuestLoan();
        var stranger = stationRepo.create("Witness Stranger");

        var before = witnessed.loan(lender.id(), loan.id());
        assertNull(before.agreement());
        assertFalse(before.canSign());
        agreements.draftOnApproval(loan.id());
        var shown = witnessed.loan(lender.id(), loan.id());
        assertNotNull(shown.agreement());
        assertTrue(shown.canSign());
        assertEquals("Kegelclub Musterstadt", shown.borrowerName());
        assertEquals(
                "application/pdf",
                witnessed.agreementFile(lender.id(), loan.id()).content().contentType());
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> witnessed.loan(stranger.id(), loan.id()));
        refused(
                FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS,
                () -> witnessed.agreementFile(stranger.id(), loan.id()));

        var signed = witnessed.sign(
                lender.id(),
                loan.id(),
                manager.id(),
                "203.0.113.9",
                new WitnessedAgreements.WitnessedSigning(
                        shown.agreement().documentId(),
                        "Erika Gast",
                        true,
                        Base64.getEncoder().encodeToString(TestSignatures.drawn())));

        assertEquals(AgreementSigningWay.WITNESSED, signed.way());
        assertEquals(manager.id(), signed.witnessMemberId());
        assertFalse(witnessed.loan(lender.id(), loan.id()).canSign());
        agreements.requireSignedBeforeHandout(lender.id(), loan.id());
    }

    private static LendingRequest approvedGuestLoan() {
        LocalDate first = LocalDate.now().plusDays(10);
        return loans.openBorrowerLoan(
                lender.id(),
                new LoanBorrower.Guest(guestId, "Kegelclub Musterstadt"),
                first,
                first.plusDays(2),
                "Sommerfest",
                manager.id(),
                List.of(new LoanLine(tents, null, tentKind, 1, null, null)),
                null,
                true);
    }

    private static GuestSigning guestSigning(LendingRequest loan, String name, boolean confirmed) {
        int documentId = signatures
                .stateOf(loan.id())
                .map(state -> state.agreement().documentId())
                .orElse(0);
        return new GuestSigning(
                documentId, name, confirmed, Base64.getEncoder().encodeToString(TestSignatures.drawn()));
    }

    private static int template(String name, boolean borrowerLine) {
        var body = borrowerLine
                ? List.of(
                        row(text("Vertrag mit {{loan.borrowerName}} über {{loan.lines}} für {{loan.period}}")),
                        row(signature(SignatureRole.BORROWER, "Mieter")))
                : List.of(row(text("Vertrag mit {{loan.borrowerName}} über {{loan.lines}} für {{loan.period}}")));
        return wiring.templates()
                .create(
                        wiring.owner(),
                        TemplateRequestBuilder.letter(name)
                                .body(body)
                                .financeKind(TemplateFinanceKind.RENTAL_AGREEMENT)
                                .build(),
                        manager.id())
                .id();
    }

    private static void refused(Refusal refusal, Executable action) {
        assertEquals(refusal, assertThrows(RefusalResponse.class, action).refusal());
    }
}
