/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.documents.entity.DocumentKind;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.finance.entity.FinanceInvoiceTotals;
import dev.chojo.ember.feature.finance.service.FinanceInvoicePositions;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.GenerationOrigin;
import dev.chojo.ember.feature.generator.entity.LoanFacts;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentGenerationService;
import dev.chojo.ember.feature.generator.service.DocumentGeneratorService;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import dev.chojo.ember.feature.lending.entity.LendingGuest;
import dev.chojo.ember.feature.lending.entity.LoanCharge;
import dev.chojo.ember.feature.lending.entity.LoanDeposit;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.entity.LoanDocumentKind;
import dev.chojo.ember.feature.lending.repository.LendingAgreementRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LoanChargeRepository;
import dev.chojo.ember.feature.lending.repository.LoanDepositRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.media.entity.MediaContent;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;

/**
 * The paperwork of a loan to a member or a guest: the values a rental agreement or an invoice prints about it, and
 * the documents filed with it.
 *
 * <p>A rental agreement is drawn for a loan to a guest only, from one of the station's templates of that kind, and
 * filed bound to no member, as a document kept apart from every document list ({@link DocumentKind#RENTAL_AGREEMENT}).
 * The loan links it, its entry in the generation log records the guest it is for, and its lending managers read it
 * through the loan. A loan to a member is covered by the member's own record and gets no agreement; a loan between
 * stations has no paperwork at all.
 */
@Singleton
public class LoanPaperwork {
    private final LendingRepository loans;
    private final LendingGuestRepository guests;
    private final LendingRequestViewService views;
    private final LoanDocumentRepository papers;
    private final LendingAgreementRepository agreements;
    private final StationRepository stations;
    private final DocumentTemplateService templates;
    private final DocumentGeneratorService generator;
    private final DocumentGenerationService generations;
    private final DocumentRepository documentRecords;
    private final DocumentService documents;
    private final LoanChargeRepository charges;
    private final LoanDepositRepository deposits;

    @Inject
    public LoanPaperwork(
            LendingRepository loans,
            LendingGuestRepository guests,
            LendingRequestViewService views,
            LoanDocumentRepository papers,
            LendingAgreementRepository agreements,
            StationRepository stations,
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            DocumentGenerationService generations,
            DocumentRepository documentRecords,
            DocumentService documents,
            LoanChargeRepository charges,
            LoanDepositRepository deposits) {
        this.deposits = deposits;
        this.loans = loans;
        this.guests = guests;
        this.views = views;
        this.papers = papers;
        this.agreements = agreements;
        this.stations = stations;
        this.templates = templates;
        this.generator = generator;
        this.generations = generations;
        this.documentRecords = documentRecords;
        this.documents = documents;
        this.charges = charges;
    }

    /**
     * What a document drawn for a loan states about it: the borrower's name as the loan keeps it, the guest's phone
     * number, the days, the occasion, the lines by name, the pieces set aside for them, what it charges and its
     * deposit.
     *
     * @param loan a loan to a member or a guest
     * @return the values
     */
    public LoanFacts factsOf(LendingRequest loan) {
        var lines = views.describeItems(loan).stream()
                .map(line -> new LoanFacts.Line(line.name(), line.item().quantity()))
                .toList();
        var pieces = loans.findHeldPieces(loan.id()).stream()
                .map(piece -> new LoanFacts.Piece(piece.name(), piece.internalId()))
                .toList();
        return new LoanFacts(
                Objects.requireNonNullElse(loan.borrowerName(), ""),
                loans.billingAddress(loan.id()).orElse(null),
                phoneOf(loan),
                loan.requestedDateFrom(),
                loan.requestedDateTo(),
                Objects.requireNonNullElse(loan.occasion(), ""),
                lines,
                pieces,
                pricedOf(loan),
                deposits.find(loan.id()).map(LoanDeposit::cents).orElse(null));
    }

    /**
     * What a loan charges, as an invoice's positions, or null while it charges nothing. The charges are added up as
     * they are stored, without the checks of issuing an invoice, so an agreement is drawn whatever those checks
     * require by then.
     */
    private FinanceFacts.@Nullable Invoice pricedOf(LendingRequest loan) {
        var positions =
                charges.find(loan.id()).stream().map(LoanCharge::position).toList();
        return positions.isEmpty()
                ? null
                : new FinanceInvoicePositions.Checked(positions, FinanceInvoiceTotals.of(positions)).facts();
    }

    private @Nullable String phoneOf(LendingRequest loan) {
        Integer guestId = loan.borrowerGuestId();
        if (loan.borrowerKind() != BorrowerKind.GUEST || guestId == null) return null;
        return guests.findById(guestId).map(LendingGuest::phone).orElse(null);
    }

    /**
     * Draws the rental agreement of a loan to a guest from one of the station's rental agreement templates in use and
     * files it with the loan, bound to no member. It is drawn and signed for its issuer first; filing and linking then
     * happen in one transaction that holds the loan, so a document no loan reaches is never left behind and a loan
     * whose current agreement is signed gets no new one.
     *
     * @param stationId   the station that lends
     * @param loanId      the loan, one of the station's to a guest
     * @param templateId  the template, one of the station's own that draws rental agreements
     * @param generatedBy the member who draws it, or null where nobody does
     * @return the agreement as the loan lists it
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's, is no loan to a guest,
     *                                                     the template draws no rental agreements here, a value it
     *                                                     uses is missing, or the current agreement is signed (X-221)
     */
    public LoanDocument fileAgreement(int stationId, int loanId, int templateId, @Nullable Integer generatedBy) {
        var loan = requireOwnGuestLoan(stationId, loanId);
        var template = templates.requireInUse(stationId, templateId);
        if (template.financeKind() != TemplateFinanceKind.RENTAL_AGREEMENT
                || !template.owner().equals(new Owner.Station(stationId))) {
            throw FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNFIT.raise();
        }
        templates.requireFitForPurpose(template);
        var facts = factsOf(loan);
        var context = GenerationContext.forLoan(generatedBy, template.issuer(), facts);
        var prepared = generator.prepareLoan(template, stationId, context);
        generator.requireComplete(prepared, FederationRefusal.LENDING_AGREEMENT_INCOMPLETE);
        var signed = generations.drawAboutNoMember(prepared);
        return Transactions.call(() -> {
            papers.lockLoan(loan.id());
            boolean currentSigned = papers.findLatest(loan.id(), LoanDocumentKind.RENTAL_AGREEMENT)
                    .flatMap(current -> agreements.findByDocument(current.documentId()))
                    .isPresent();
            if (currentSigned) throw FederationRefusal.LENDING_AGREEMENT_SIGNED_ALREADY.raise();
            var filed = generations.fileAboutNoMember(
                    template,
                    prepared,
                    signed,
                    generatedBy,
                    facts.borrowerName(),
                    DocumentKind.RENTAL_AGREEMENT,
                    GenerationOrigin.LOAN);
            return papers.link(loan.id(), filed.documentId(), LoanDocumentKind.RENTAL_AGREEMENT);
        });
    }

    /**
     * The documents filed with a loan, for its lending managers. A loan between stations has none.
     *
     * @param stationId the station that lends
     * @param loanId    the loan
     * @return the documents, the earliest filed first
     */
    public List<LoanDocument> documentsOf(int stationId, int loanId) {
        return papers.findByLoan(requireOwnLoan(stationId, loanId).id());
    }

    /**
     * The file of a document filed with a loan, for its lending managers.
     *
     * @param stationId  the station that lends
     * @param loanId     the loan
     * @param documentId the document
     * @return the file
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's or the document is not
     *                                                     filed with it
     */
    public DocumentFile fileOf(int stationId, int loanId, int documentId) {
        var loan = requireOwnLoan(stationId, loanId);
        papers.find(loan.id(), documentId).orElseThrow(FederationRefusal.LENDING_LOAN_DOCUMENT_UNKNOWN::raise);
        var document = documentRecords
                .findById(documentId)
                .orElseThrow(FederationRefusal.LENDING_LOAN_DOCUMENT_UNKNOWN::raise);
        byte[] data = documents.read(document).orElseThrow(FederationRefusal.LENDING_LOAN_DOCUMENT_UNKNOWN::raise);
        return new DocumentFile(new MediaContent(data, document.mimeType()), document.fileName());
    }

    /**
     * A loan to a guest the station lends, which is what has a rental agreement.
     *
     * @param stationId the station
     * @param loanId    the loan
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's (X-161) or no guest's
     *                                                     (X-205)
     */
    public LendingRequest requireOwnGuestLoan(int stationId, int loanId) {
        var loan = requireOwnLoan(stationId, loanId);
        if (loan.borrowerKind() != BorrowerKind.GUEST) throw FederationRefusal.LENDING_AGREEMENT_GUESTS_ONLY.raise();
        return loan;
    }

    /**
     * A loan the station lends. Another station's loan reads as though there were none.
     *
     * @param stationId the station
     * @param loanId    the loan
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse with X-161 when the loan is not the station's
     */
    public LendingRequest requireOwnLoan(int stationId, int loanId) {
        return loans.findRequestById(loanId)
                .filter(found -> found.owningStationUid().equals(stations.requireUid(stationId)))
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
    }
}
