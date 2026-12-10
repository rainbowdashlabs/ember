/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentGeneratorService;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.lending.entity.AgreementSettings;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import dev.chojo.ember.feature.lending.entity.LoanDocument;
import dev.chojo.ember.feature.lending.repository.LendingAgreementRepository;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.AgreementSignatures.AgreementState;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.Sha256;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.time.Instant;
import java.util.Base64;
import java.util.List;

/**
 * The rental agreements of guest loans: which template the station draws them from and whether a loan waits for its
 * signed agreement before it is handed out, the agreement drawn when a guest loan is approved, and what the lending
 * managers and the guest read of it.
 *
 * <p>An agreement is drawn once, when the loan is approved, from the template the settings name; a lending manager
 * may draw it again while it is unsigned, as after the template was corrected. The guest signs it on their page
 * ({@link AgreementSignatures}).
 */
@Singleton
public class RentalAgreements {
    private static final Logger log = LoggerFactory.getLogger(RentalAgreements.class);

    private final LendingAgreementRepository agreements;
    private final LendingRepository loans;
    private final LendingGuestRepository guests;
    private final StationRepository stations;
    private final DocumentTemplateService templates;
    private final DocumentGeneratorService generator;
    private final LoanPaperwork paperwork;
    private final AgreementSignatures signatures;
    private final SubmitterHashService submitters;
    private final ModuleAvailability modules;

    @Inject
    public RentalAgreements(
            LendingAgreementRepository agreements,
            LendingRepository loans,
            LendingGuestRepository guests,
            StationRepository stations,
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            LoanPaperwork paperwork,
            AgreementSignatures signatures,
            SubmitterHashService submitters,
            ModuleAvailability modules) {
        this.agreements = agreements;
        this.loans = loans;
        this.guests = guests;
        this.stations = stations;
        this.templates = templates;
        this.generator = generator;
        this.paperwork = paperwork;
        this.signatures = signatures;
        this.submitters = submitters;
        this.modules = modules;
    }

    /**
     * A station's rental agreement setting with the templates to choose from.
     *
     * @param templateId          the template agreements are drawn from, or null for none
     * @param signedBeforeHandout whether a guest loan waits for its signed agreement before it is handed out
     * @param templates           the station's rental agreement templates in use
     */
    public record AgreementSettingsView(
            @Nullable Integer templateId, boolean signedBeforeHandout, List<AgreementTemplateChoice> templates) {}

    /**
     * A rental agreement template the station may choose.
     *
     * @param id                  the template
     * @param name                what it is called
     * @param asksBorrowerToSign  whether it has a signature line for the borrower, without which it is not chosen
     */
    public record AgreementTemplateChoice(int id, String name, boolean asksBorrowerToSign) {}

    /**
     * A change of the setting.
     *
     * @param templateId          the template to draw agreements from, or null for none
     * @param signedBeforeHandout whether a guest loan waits for its signed agreement before it is handed out
     */
    public record AgreementSettingsChange(@Nullable Integer templateId, boolean signedBeforeHandout) {}

    /**
     * The rental agreement of a loan as its lending managers read it, also before one is drawn.
     *
     * @param documentId      the agreement, readable through the loan's paperwork, or null while none is drawn
     * @param title           what it is called, or null while none is drawn
     * @param filedAt         when it was drawn, or null while none is drawn
     * @param statement       what the borrower confirms by signing it, or null while none is drawn
     * @param signature       the borrower's signature, or null while unsigned
     * @param requiredForHand whether the loan is handed out only once it is signed
     * @param canDraw         whether a lending manager may draw it now: the station set a template and the current
     *                        agreement, if any, is unsigned
     */
    public record LoanAgreementView(
            @Nullable Integer documentId,
            @Nullable String title,
            @Nullable Instant filedAt,
            @Nullable String statement,
            @Nullable AgreementSignature signature,
            boolean requiredForHand,
            boolean canDraw) {}

    /**
     * The rental agreement of a loan as the guest reads it on their page.
     *
     * @param documentId the agreement, which the guest's signature carries so it signs the one read
     * @param title     what it is called
     * @param statement what the guest confirms by signing it
     * @param signedAt  when the guest signed it, or null while unsigned
     * @param signerName the name the guest signed under, or null while unsigned
     * @param canSign   whether the guest may sign it now
     * @param required  whether the gear is handed out only once it is signed
     */
    public record GuestAgreementView(
            int documentId,
            String title,
            String statement,
            @Nullable Instant signedAt,
            @Nullable String signerName,
            boolean canSign,
            boolean required) {}

    /**
     * A guest's signature as their page sends it.
     *
     * @param documentId the agreement the guest read and signs
     * @param signerName the name the guest signs under
     * @param confirmed  whether the guest ticked the statement
     * @param picture    the drawn signature, Base64 encoded PNG, JPEG or WebP
     */
    public record GuestSigning(
            int documentId,
            @Nullable String signerName,
            boolean confirmed,
            @Nullable String picture) {}

    /**
     * @param session a lending manager of the station
     * @return the station's setting with the templates to choose from
     */
    public AgreementSettingsView settings(StationSession session) {
        var settings = settingsOf(session.stationId());
        var choices = templates.rentalAgreementTemplates(new Owner.Station(session.stationId())).stream()
                .map(template -> new AgreementTemplateChoice(template.id(), template.name(), asksBorrower(template)))
                .toList();
        return new AgreementSettingsView(settings.templateId(), settings.signedBeforeHandout(), choices);
    }

    /**
     * Sets which template the station draws rental agreements from and whether a guest loan waits for its signed
     * agreement before it is handed out.
     *
     * @param session a lending manager of the station
     * @param change  the setting
     * @return the setting as it stands now
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the template is not one of the station's rental
     *                                                     agreement templates in use (X-203) or has no signature line
     *                                                     for the borrower (X-208)
     */
    public AgreementSettingsView set(StationSession session, AgreementSettingsChange change) {
        Integer templateId = change.templateId();
        if (templateId != null) requireAgreementTemplate(session.stationId(), templateId);
        agreements.saveSettings(new AgreementSettings(session.stationId(), templateId, change.signedBeforeHandout()));
        return settings(session);
    }

    private DocumentTemplate requireAgreementTemplate(int stationId, int templateId) {
        var template = templates.requireInUse(stationId, templateId);
        if (template.financeKind() != TemplateFinanceKind.RENTAL_AGREEMENT
                || !template.owner().equals(new Owner.Station(stationId))) {
            throw FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNFIT.raise();
        }
        if (!asksBorrower(template)) throw FederationRefusal.LENDING_AGREEMENT_TEMPLATE_UNSIGNED.raise();
        return template;
    }

    private boolean asksBorrower(DocumentTemplate template) {
        return generator.sourceOf(template).asksBorrowerToSign();
    }

    /**
     * @param stationId a station
     * @return its setting, the default where it set nothing up
     */
    public AgreementSettings settingsOf(int stationId) {
        return agreements.findSettings(stationId).orElseGet(() -> AgreementSettings.defaults(stationId));
    }

    /**
     * Draws the rental agreement of a guest loan that was just approved, where the station rents out and set a
     * template. A loan that is no guest's, a station without a template or without the public rental and an agreement
     * drawn before are passed over; an agreement that cannot be drawn, as from a template that lost its line for the
     * borrower, is logged and left for a lending manager to draw again.
     *
     * @param loanId the loan
     */
    public void draftOnApproval(int loanId) {
        var loan = loans.findRequestById(loanId).orElse(null);
        if (loan == null || loan.borrowerKind() != BorrowerKind.GUEST) return;
        var station = stations.findHereByUid(loan.owningStationUid()).orElse(null);
        if (station == null) return;
        Integer templateId = settingsOf(station.id()).templateId();
        if (templateId == null
                || !rents(station.id())
                || signatures.stateOf(loanId).isPresent()) return;
        try {
            requireAgreementTemplate(station.id(), templateId);
            paperwork.fileAgreement(station.id(), loanId, templateId, null);
        } catch (RefusalResponse e) {
            log.warn("The rental agreement of loan {} could not be drawn: {}", loanId, e.refusal());
        }
    }

    /**
     * Draws the rental agreement of a guest loan again from the station's template, as after the template was
     * corrected. A signed agreement stays as it is.
     *
     * @param stationId   the station that lends
     * @param loanId      the loan
     * @param generatedBy the lending manager who draws it
     * @return the agreement as the loan lists it
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the loan is not the station's (X-161) or no guest's
     *                                                     (X-205), the station set no template (X-222), the template
     *                                                     no longer fits (X-203, X-208), the agreement is signed
     *                                                     (X-221), or drawing it is refused
     */
    public LoanDocument redraw(int stationId, int loanId, int generatedBy) {
        var loan = requireOwnLoan(stationId, loanId);
        if (loan.borrowerKind() != BorrowerKind.GUEST) throw FederationRefusal.LENDING_AGREEMENT_GUESTS_ONLY.raise();
        Integer templateId = settingsOf(stationId).templateId();
        if (templateId == null) throw FederationRefusal.LENDING_AGREEMENT_MISSING.raise();
        requireAgreementTemplate(stationId, templateId);
        return paperwork.fileAgreement(stationId, loanId, templateId, generatedBy);
    }

    /**
     * The rental agreement of a loan for its lending managers.
     *
     * @param stationId the station that lends
     * @param loanId    the loan, one of the station's
     * @return the agreement, also while none is drawn where the station set a template; null for a loan that is no
     *         guest's, and where nothing is drawn and the station set no template
     */
    public @Nullable LoanAgreementView ofLoan(int stationId, int loanId) {
        var loan = requireOwnLoan(stationId, loanId);
        if (loan.borrowerKind() != BorrowerKind.GUEST) return null;
        var state = signatures.stateOf(loanId).orElse(null);
        boolean templateSet = settingsOf(stationId).templateId() != null && rents(stationId);
        if (state == null && !templateSet) return null;
        boolean required = requiresSignature(stationId, loan);
        if (state == null) return new LoanAgreementView(null, null, null, null, null, required, true);
        return new LoanAgreementView(
                state.agreement().documentId(),
                state.agreement().title(),
                state.agreement().filedAt(),
                state.statement(),
                state.signature(),
                required,
                templateSet && !state.signed());
    }

    private LendingRequest requireOwnLoan(int stationId, int loanId) {
        return loans.findRequestById(loanId)
                .filter(found -> found.owningStationUid().equals(stations.requireUid(stationId)))
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
    }

    /** Whether the station rents out to the public now, which is what its rental agreements belong to. */
    private boolean rents(int stationId) {
        return modules.isOn(stationId, StationModule.INVENTORY_RENTAL);
    }

    /**
     * Refuses to hand out a guest loan whose rental agreement is not signed, where the station rents out and has its
     * guests sign one before the handout. A loan whose agreement could not be drawn counts as unsigned.
     *
     * @param stationId the station that lends
     * @param loanId    the loan about to be handed out
     * @throws dev.chojo.ember.api.refusal.RefusalResponse with X-209 while the agreement is unsigned
     */
    public void requireSignedBeforeHandout(int stationId, int loanId) {
        var loan = loans.findRequestById(loanId).orElse(null);
        if (loan == null || !requiresSignature(stationId, loan)) return;
        boolean signed = signatures.stateOf(loanId).map(AgreementState::signed).orElse(false);
        if (!signed) throw FederationRefusal.LENDING_AGREEMENT_UNSIGNED.raise();
    }

    private boolean requiresSignature(int stationId, LendingRequest loan) {
        return loan.borrowerKind() == BorrowerKind.GUEST
                && settingsOf(stationId).requiresSignature()
                && rents(stationId);
    }

    /**
     * The rental agreement of a guest's loan as the guest reads it.
     *
     * @param loan the guest's loan, found by the link
     * @return the agreement, null where none is filed
     */
    public @Nullable GuestAgreementView forGuest(LendingRequest loan) {
        int stationId = stationOf(loan);
        return signatures
                .stateOf(loan.id())
                .map(state -> {
                    var signature = state.signature();
                    return new GuestAgreementView(
                            state.agreement().documentId(),
                            state.agreement().title(),
                            state.statement(),
                            signature == null ? null : signature.signedAt(),
                            signature == null ? null : signature.signerName(),
                            signature == null && AgreementSignatures.signable(loan),
                            requiresSignature(stationId, loan));
                })
                .orElse(null);
    }

    /**
     * The file of a guest's rental agreement, signed and sealed once the guest signed it.
     *
     * @param loan the guest's loan, found by the link
     * @return the file
     * @throws dev.chojo.ember.api.refusal.RefusalResponse with X-222 where none is filed
     */
    public DocumentFile guestFile(LendingRequest loan) {
        var state = signatures.stateOf(loan.id()).orElseThrow(FederationRefusal.LENDING_AGREEMENT_MISSING::raise);
        return paperwork.fileOf(stationOf(loan), loan.id(), state.agreement().documentId());
    }

    /**
     * Records the guest's signature given on their page, with the confirmed mail address the link went to and a
     * hashed network address as evidence.
     *
     * @param loan     the guest's loan, found by the link
     * @param signing  what the page sent
     * @param clientIp the network address the page sent it from, kept only hashed
     * @return the signature as recorded
     */
    public AgreementSignature signAsGuest(LendingRequest loan, GuestSigning signing, String clientIp) {
        Integer guestId = loan.borrowerGuestId();
        var guest = guestId == null ? null : guests.findById(guestId).orElse(null);
        if (guest == null || guest.mailConfirmedAt() == null)
            throw FederationRefusal.LENDING_RENTAL_NOT_CONFIRMED.raise();
        byte[] picture = decoded(signing.picture());
        int stationId = stationOf(loan);
        return signatures.record(
                stationId,
                loan.id(),
                new AgreementSignatures.Signing(
                        signing.documentId(),
                        signing.signerName() == null ? "" : signing.signerName(),
                        picture,
                        signing.confirmed(),
                        new AgreementSignatures.Way.ByLink(guest.mail(), submitterHash(clientIp, stationId))));
    }

    private @Nullable String submitterHash(String clientIp, int stationId) {
        try {
            return Sha256.hex(submitters.hash(InetAddress.ofLiteral(clientIp), stationId));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The picture a page sent, refusing one that is missing or no Base64. */
    private static byte[] decoded(@Nullable String picture) {
        if (picture == null || picture.isBlank()) throw FederationRefusal.LENDING_AGREEMENT_NOT_CONFIRMED.raise();
        try {
            return Base64.getDecoder().decode(picture.strip());
        } catch (IllegalArgumentException e) {
            throw DocumentRefusal.SIGNATURE_IMAGE_NOT_A_PICTURE.raise();
        }
    }

    private int stationOf(LendingRequest loan) {
        return stations.findHereByUid(loan.owningStationUid())
                .map(Station::id)
                .orElseThrow(FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN::raise);
    }
}
