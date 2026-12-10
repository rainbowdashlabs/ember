/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.documents.service.SealedDocumentService;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.SignatureRole;
import dev.chojo.ember.feature.generator.repository.DocumentGenerationRepository;
import dev.chojo.ember.feature.generator.repository.DocumentTemplateRepository;
import dev.chojo.ember.feature.generator.service.pdf.PdfFiles;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.entity.AgreementSigningWay;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.entity.LoanDocumentKind;
import dev.chojo.ember.feature.lending.repository.LendingAgreementRepository;
import dev.chojo.ember.feature.lending.repository.LoanDocumentRepository;
import dev.chojo.ember.feature.signing.entity.SealedDocument;
import dev.chojo.ember.feature.signing.entity.SignatureMark;
import dev.chojo.ember.feature.signing.service.PdfSealer;
import dev.chojo.ember.feature.signing.service.SignatureImages;
import dev.chojo.ember.feature.signing.service.SignatureMarks;
import dev.chojo.ember.feature.signing.service.StationSigningKeys;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDSignatureField;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The borrower's signature on the rental agreement of a guest loan, however it is given: by the link on the guest's
 * page, or on site in front of a member who witnesses it. Both record it here alike.
 *
 * <p>The member signing machinery is not used: a guest has no account and is no member. The drawn picture is drawn
 * into the agreement's {@code borrower} field, the agreement is sealed as a whole with the station's key and filed as
 * the agreement's current version, and the signature is recorded beside it with what the borrower confirmed, how,
 * and the evidence of that way: the confirmed mail address and a hashed network address for a link, the witness for
 * a witnessed signature. An agreement is signed once.
 */
@Singleton
public class AgreementSignatures {
    /** The longest name a borrower signs under. */
    public static final int MAX_NAME = 200;

    /** What a borrower confirms by signing where the template words nothing of its own, in German. */
    public static final String DEFAULT_STATEMENT_DE =
            "Ich habe diesen Mietvertrag gelesen und stimme seinem Inhalt zu.";

    /** What a borrower confirms by signing where the template words nothing of its own, in English. */
    public static final String DEFAULT_STATEMENT_EN = "I have read this rental agreement and agree to its content.";

    private static final Logger log = LoggerFactory.getLogger(AgreementSignatures.class);
    private static final Set<LendingStatus> SIGNABLE = Set.of(LendingStatus.APPROVED, LendingStatus.LENT);
    private static final String BORROWER_FIELD =
            SignatureRole.BORROWER.fieldNames(0).getFirst();

    private final LoanPaperwork paperwork;
    private final LoanDocumentRepository papers;
    private final LendingAgreementRepository agreements;
    private final DocumentRepository documentRecords;
    private final DocumentService documents;
    private final SealedDocumentService sealedDocuments;
    private final DocumentGenerationRepository generations;
    private final DocumentTemplateRepository templates;
    private final StationSigningKeys keys;
    private final PdfSealer sealer;

    @Inject
    public AgreementSignatures(
            LoanPaperwork paperwork,
            LoanDocumentRepository papers,
            LendingAgreementRepository agreements,
            DocumentRepository documentRecords,
            DocumentService documents,
            SealedDocumentService sealedDocuments,
            DocumentGenerationRepository generations,
            DocumentTemplateRepository templates,
            StationSigningKeys keys,
            PdfSealer sealer) {
        this.paperwork = paperwork;
        this.papers = papers;
        this.agreements = agreements;
        this.documentRecords = documentRecords;
        this.documents = documents;
        this.sealedDocuments = sealedDocuments;
        this.generations = generations;
        this.templates = templates;
        this.keys = keys;
        this.sealer = sealer;
    }

    /**
     * How the borrower signs.
     *
     * @param documentId the agreement the borrower read and signs, which has to be the loan's current one
     * @param signerName the name the borrower signs under, at most {@value #MAX_NAME} characters
     * @param picture    the signature as drawn: PNG, JPEG or WebP
     * @param confirmed  whether the borrower confirmed the agreement's statement ({@link #statementOf})
     * @param way        the way it is given, with its evidence
     */
    public record Signing(int documentId, String signerName, byte[] picture, boolean confirmed, Way way) {}

    /** The way a signature is given, with what proves it. */
    public sealed interface Way {
        /** @return the way as it is recorded */
        AgreementSigningWay kind();

        /**
         * On the guest's page, opened by the link the station mailed them.
         *
         * @param mail          the confirmed mail address the link went to
         * @param submitterHash the hashed network address the signature came from, or null where none could be read
         */
        record ByLink(String mail, @Nullable String submitterHash) implements Way {
            @Override
            public AgreementSigningWay kind() {
                return AgreementSigningWay.LINK;
            }
        }

        /**
         * On site, in front of a member of the station, whose own confirmation the caller checked before.
         *
         * @param witnessMemberId the member who witnessed it
         * @param submitterHash   the hashed network address of the witness's device, or null where none could be read
         */
        record Witnessed(int witnessMemberId, @Nullable String submitterHash) implements Way {
            @Override
            public AgreementSigningWay kind() {
                return AgreementSigningWay.WITNESSED;
            }
        }
    }

    /**
     * The rental agreement of a guest loan as it stands.
     *
     * @param agreement the agreement filed last with the loan
     * @param statement what the borrower confirms by signing it
     * @param signature the borrower's signature, or null while it is unsigned
     */
    public record AgreementState(
            LoanDocument agreement,
            String statement,
            @Nullable AgreementSignature signature) {

        /** @return whether the borrower signed it */
        public boolean signed() {
            return signature != null;
        }
    }

    /**
     * The current rental agreement of a loan, signed or not.
     *
     * @param loanId the loan
     * @return the agreement, empty where none is filed
     */
    public Optional<AgreementState> stateOf(int loanId) {
        return papers.findLatest(loanId, LoanDocumentKind.RENTAL_AGREEMENT)
                .map(agreement -> new AgreementState(
                        agreement,
                        statementOf(agreement.documentId()),
                        agreements.findByDocument(agreement.documentId()).orElse(null)));
    }

    /**
     * Records the borrower's signature on the current rental agreement of a guest loan: draws the picture into the
     * agreement's borrower field, seals the agreement with the station's key and files it as its current version,
     * and records the signature with its evidence. The witnessed routes call it as the guest's page does.
     *
     * <p>The agreement signed is the one the borrower read: an agreement drawn again in between is refused, and the
     * loan is held while the signature is recorded, so it never races a new agreement.
     *
     * @param stationId the station that lends, which the loan must belong to
     * @param loanId    the loan, a guest's that is agreed or handed out
     * @param signing   how the borrower signs
     * @return the signature as recorded
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's (X-161), no guest's
     *                                                     (X-205), not agreed or handed out (X-224), has no
     *                                                     agreement (X-222) or a signed one (X-221), the agreement
     *                                                     read is no longer the current one (X-225), it has no line
     *                                                     for the borrower (X-208), the statement is not confirmed or
     *                                                     the name is missing (X-223), or the picture is none
     */
    public AgreementSignature record(int stationId, int loanId, Signing signing) {
        var loan = requireSignable(stationId, loanId);
        var agreement = requireCurrent(loan.id(), signing.documentId());
        String name = signing.signerName() == null ? "" : signing.signerName().strip();
        if (!signing.confirmed() || name.isEmpty() || name.length() > MAX_NAME) {
            throw FederationRefusal.LENDING_AGREEMENT_NOT_CONFIRMED.raise();
        }
        byte[] picture = SignatureImages.clean(signing.picture()).png();
        String statement = statementOf(agreement.documentId());
        Document document = documentRecords
                .findById(agreement.documentId())
                .orElseThrow(FederationRefusal.LENDING_AGREEMENT_MISSING::raise);
        SealedDocument sealed = sealed(stationId, document, picture);
        var way = signing.way();
        var recorded = Transactions.call(() -> {
            papers.lockLoan(loan.id());
            requireCurrent(loan.id(), document.id());
            var written = agreements
                    .record(
                            loan.id(),
                            document.id(),
                            way.kind(),
                            name,
                            statement,
                            picture,
                            way instanceof Way.ByLink link ? link.mail() : null,
                            switch (way) {
                                case Way.ByLink link -> link.submitterHash();
                                case Way.Witnessed witnessed -> witnessed.submitterHash();
                            },
                            way instanceof Way.Witnessed witnessed ? witnessed.witnessMemberId() : null,
                            Sha256.hex(sealed.pdf()))
                    .orElseThrow(FederationRefusal.LENDING_AGREEMENT_SIGNED_ALREADY::raise);
            sealedDocuments.fileVersion(document, sealed);
            return written;
        });
        log.info("The rental agreement {} of loan {} was signed ({})", document.id(), loan.id(), way.kind());
        return recorded;
    }

    /**
     * What the borrower confirms by signing an agreement: the template's own wording for the borrower's field where it
     * has one, else the default in the agreement's language.
     *
     * @param documentId the agreement
     * @return the statement
     */
    public String statementOf(int documentId) {
        var generation = generations.findByDocument(documentId);
        var worded = generation
                .flatMap(entry -> generations.statementsOf(entry.id()))
                .map(statements -> statements.get(BORROWER_FIELD));
        if (worded.isPresent()) return worded.get();
        var language = generation
                .flatMap(entry -> templates.findById(entry.templateId()))
                .map(DocumentTemplate::language)
                .orElse(DocumentLanguage.DE);
        return language.pick(DEFAULT_STATEMENT_DE, DEFAULT_STATEMENT_EN);
    }

    /**
     * The current, unsigned agreement of a loan, which has to be the one the borrower read.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan has no agreement (X-222), it is signed
     *                                                     (X-221) or another one is current (X-225)
     */
    private LoanDocument requireCurrent(int loanId, int documentId) {
        var agreement = papers.findLatest(loanId, LoanDocumentKind.RENTAL_AGREEMENT)
                .orElseThrow(FederationRefusal.LENDING_AGREEMENT_MISSING::raise);
        if (agreements.findByDocument(agreement.documentId()).isPresent()) {
            throw FederationRefusal.LENDING_AGREEMENT_SIGNED_ALREADY.raise();
        }
        if (agreement.documentId() != documentId) throw FederationRefusal.LENDING_AGREEMENT_REPLACED.raise();
        return agreement;
    }

    /**
     * The picture of a signature as a page sends it, Base64 encoded.
     *
     * @param base64 the picture as sent
     * @return its bytes
     * @throws dev.chojo.ember.api.refusal.RefusalResponse with X-223 for a missing picture, and
     *                                                     {@code SIGNATURE_IMAGE_NOT_A_PICTURE} for one that is no
     *                                                     Base64
     */
    public static byte[] pictureOf(@Nullable String base64) {
        if (base64 == null || base64.isBlank()) throw FederationRefusal.LENDING_AGREEMENT_NOT_CONFIRMED.raise();
        try {
            return Base64.getDecoder().decode(base64.strip());
        } catch (IllegalArgumentException e) {
            throw DocumentRefusal.SIGNATURE_IMAGE_NOT_A_PICTURE.raise();
        }
    }

    /**
     * The hashed network address a signature came from, never the address itself, salted per station.
     *
     * @param submitters the hashing of network addresses
     * @param clientIp   the address as the request came from
     * @param stationId  the station
     * @return the hash, or null where the address could not be read
     */
    public static @Nullable String submitterHash(SubmitterHashService submitters, String clientIp, int stationId) {
        try {
            return Sha256.hex(submitters.hash(InetAddress.ofLiteral(clientIp), stationId));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * @param loan a guest loan
     * @return whether its agreement may be signed now: while the loan is agreed or handed out
     */
    public static boolean signable(LendingRequest loan) {
        return SIGNABLE.contains(loan.status());
    }

    private LendingRequest requireSignable(int stationId, int loanId) {
        var loan = paperwork.requireOwnGuestLoan(stationId, loanId);
        if (!SIGNABLE.contains(loan.status())) throw FederationRefusal.LENDING_AGREEMENT_CLOSED.raise();
        return loan;
    }

    /**
     * The agreement with the borrower's picture drawn into their field and sealed as a whole with the station's key.
     * A seal it carried before, such as the issuer's from its generation, is taken out first, since the new seal
     * covers the whole document.
     */
    private SealedDocument sealed(int stationId, Document document, byte[] picture) {
        byte[] current = documents
                .read(document)
                .orElseThrow(() -> new IllegalStateException("The file of agreement " + document.id() + " is gone"));
        byte[] marked;
        try (var pdf = PdfFiles.open(current)) {
            requireBorrowerField(pdf);
            SignatureMarks.withoutSeals(pdf);
            SignatureMarks.draw(pdf, List.of(new SignatureMark(BORROWER_FIELD, picture)));
            marked = PdfFiles.save(pdf);
        } catch (IOException e) {
            throw new UncheckedIOException("The signature could not be drawn into agreement " + document.id(), e);
        }
        // TODO an issuer field the generation left unsigned stays empty; rental agreements have no issuer signing yet
        var key = keys.forStation(stationId);
        return sealer.seal(marked, key.privateKey(), key.chain());
    }

    /** Refuses an agreement without an unsigned signature field for the borrower, into which nothing would be drawn. */
    private static void requireBorrowerField(PDDocument pdf) {
        var form = pdf.getDocumentCatalog().getAcroForm(null);
        var field = form == null ? null : form.getField(BORROWER_FIELD);
        if (!(field instanceof PDSignatureField signature) || signature.getValue() != null) {
            throw FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNSIGNED.raise();
        }
    }
}
