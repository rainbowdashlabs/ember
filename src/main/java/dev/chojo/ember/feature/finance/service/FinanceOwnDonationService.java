/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.finance.entity.FinanceDonationTotal;
import dev.chojo.ember.feature.finance.entity.FinanceDonationYear;
import dev.chojo.ember.feature.finance.entity.FinanceDonorDonations;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceOwnDonations;
import dev.chojo.ember.feature.finance.entity.FinanceOwnReceipt;
import dev.chojo.ember.feature.finance.entity.FinanceReceiptBlocker;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.service.FinanceDocumentService.OwnCollectiveReceipt;
import dev.chojo.ember.feature.members.entity.ProfileField;
import dev.chojo.ember.feature.members.entity.ProfileFieldValue;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.question.QuestionValues;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The donations of a member and of the children they look after, and the collective receipts they draw for them
 * themselves.
 *
 * <p>A donation is a booking recorded for the member in a category of donations, on a holder that may issue
 * donation receipts. Whether the money is one was decided when its category was set up and when it was booked, so
 * drawing the receipt needs nobody's approval. The receipt is the holder's collective receipt for that donor and
 * year, drawn on the holder's receipt template, issued today and addressed to the caller with the address their
 * profile holds in the profile fields set for the address in the finance settings; for a child, the caller is the
 * donor on the receipt. A receipt in the running year covers what came in so far, and later donations get a
 * further one.
 *
 * <p>Nothing here takes a member from outside the session other than a child the caller looks after.
 */
@Singleton
public class FinanceOwnDonationService {
    private final FinanceDocumentRepository documents;
    private final FinanceHolderRepository holders;
    private final FinanceCategoryRepository settings;
    private final ProfileFieldRepository profileFields;
    private final GuardianPolicy guardians;
    private final PayeeNames names;
    private final FinanceDocumentService issuer;

    @Inject
    public FinanceOwnDonationService(
            FinanceDocumentRepository documents,
            FinanceHolderRepository holders,
            FinanceCategoryRepository settings,
            ProfileFieldRepository profileFields,
            GuardianPolicy guardians,
            PayeeNames names,
            FinanceDocumentService issuer) {
        this.documents = documents;
        this.holders = holders;
        this.settings = settings;
        this.profileFields = profileFields;
        this.guardians = guardians;
        this.names = names;
        this.issuer = issuer;
    }

    /**
     * What the caller and the children they look after gave, per holder and year, with the receipts issued and
     * whether a receipt can be drawn now. A holder that no longer issues receipts keeps the years it already issued
     * receipts for, so they stay at hand, but takes no new one.
     *
     * @param session the caller
     * @return their donations, the caller first
     */
    public FinanceOwnDonations donations(StationSession session) {
        int stationId = session.stationId();
        int me = session.member().id();
        var address = addressOf(stationId, me);
        var stationHolders = holders.findByStation(stationId).stream()
                .collect(Collectors.toMap(FinanceHolder::id, Function.identity()));
        var readiness = new HashMap<Integer, Optional<FinanceReceiptBlocker>>();
        var donors = new ArrayList<FinanceDonorDonations>();
        for (int donorId : guardians.householdOf(me)) {
            var years = yearsOf(
                    session,
                    donorId,
                    stationHolders,
                    holder -> readiness.computeIfAbsent(
                            holder.id(), id -> Optional.ofNullable(holderBlocker(session, holder))),
                    address.blocker());
            donors.add(new FinanceDonorDonations(
                    donorId, names.nameOf(stationId, null, donorId, null), donorId != me, years));
        }
        return new FinanceOwnDonations(donors, address.fieldNames(), address.missingFields());
    }

    /**
     * Draws the collective receipt for the donations of the caller, or of a child they look after, to one holder
     * in one calendar year that no receipt confirms yet.
     *
     * @param session  the caller
     * @param holderId the holder the donations went to
     * @param year     the calendar year of the donations
     * @param memberId the child the receipt is for, the caller when left out
     * @return the receipt
     */
    public FinanceOwnReceipt issue(StationSession session, int holderId, int year, @Nullable Integer memberId) {
        int me = session.member().id();
        int donor = memberId == null ? me : memberId;
        if (!guardians.mayActFor(session.user(), donor)) throw FinanceRefusal.DONOR_NOT_OWN.raise();
        var holder = holders.findById(holderId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        if (!holder.mayIssueDonationReceipts()) throw FinanceRefusal.DONATION_RECEIPTS_NOT_ALLOWED.raise();
        var template = issuer.ownReceiptTemplate(holder).orElseThrow(FinanceRefusal.RECEIPT_TEMPLATE_MISSING::raise);
        var missing = issuer.missingForReceipt(session, holder, template);
        if (!missing.isEmpty()) {
            throw FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE.raise(RefusalDetail.text(String.join(", ", missing)));
        }
        var address = addressOf(session.stationId(), me);
        if (address.fieldNames().isEmpty()) throw FinanceRefusal.ADDRESS_FIELDS_NOT_SET.raise();
        if (address.text().isEmpty()) {
            throw FinanceRefusal.DONOR_ADDRESS_MISSING.raise(
                    RefusalDetail.text(String.join(", ", address.missingFields())));
        }
        var document = issuer.issueOwnCollectiveReceipt(
                session, new OwnCollectiveReceipt(template.id(), holder.id(), donor, year, address.text()));
        return new FinanceOwnReceipt(
                document.id(),
                document.holderId(),
                document.kind(),
                document.reference(),
                document.issuedOn(),
                document.amountCents(),
                year);
    }

    private List<FinanceDonationYear> yearsOf(
            StationSession session,
            int donorId,
            Map<Integer, FinanceHolder> stationHolders,
            Function<FinanceHolder, Optional<FinanceReceiptBlocker>> holderBlocker,
            @Nullable FinanceReceiptBlocker addressBlocker) {
        int stationId = session.stationId();
        int me = session.member().id();
        var receipts = documents.receiptsFor(stationId, donorId, List.of(me, donorId)).stream()
                .filter(receipt -> stationHolders.containsKey(receipt.holderId()))
                .collect(Collectors.groupingBy(
                        receipt -> new HolderYear(receipt.holderId(), receipt.donationYear()),
                        LinkedHashMap::new,
                        Collectors.toList()));
        var totals = documents.donationTotals(stationId, donorId).stream()
                .filter(total -> stationHolders.containsKey(total.holderId()))
                .collect(
                        Collectors.toMap(total -> new HolderYear(total.holderId(), total.year()), Function.identity()));
        var keys = new TreeSet<>(HolderYear.LATEST_FIRST);
        totals.keySet().stream()
                .filter(key ->
                        stationHolders.get(key.holderId()).mayIssueDonationReceipts() || receipts.containsKey(key))
                .forEach(keys::add);
        keys.addAll(receipts.keySet());
        return keys.stream()
                .map(key -> {
                    var holder = stationHolders.get(key.holderId());
                    var total = Optional.ofNullable(totals.get(key));
                    long unconfirmed =
                            total.map(FinanceDonationTotal::unconfirmedCents).orElse(0L);
                    var blocker = unconfirmed <= 0
                            ? FinanceReceiptBlocker.NOTHING_TO_CONFIRM
                            : holderBlocker.apply(holder).orElse(addressBlocker);
                    return new FinanceDonationYear(
                            holder.id(),
                            holder.name(),
                            key.year(),
                            total.map(FinanceDonationTotal::totalCents).orElse(0L),
                            unconfirmed,
                            receipts.getOrDefault(key, List.of()),
                            blocker == null,
                            blocker);
                })
                .toList();
    }

    /** What keeps a holder from taking a receipt a member draws, whoever the donor: null when nothing does. */
    private @Nullable FinanceReceiptBlocker holderBlocker(StationSession session, FinanceHolder holder) {
        if (!holder.mayIssueDonationReceipts()) return FinanceReceiptBlocker.RECEIPTS_NOT_ALLOWED;
        var template = issuer.ownReceiptTemplate(holder);
        if (template.isEmpty()) return FinanceReceiptBlocker.TEMPLATE_MISSING;
        var missing = issuer.missingForReceipt(session, holder, template.get());
        return missing.isEmpty() ? null : FinanceReceiptBlocker.VALUES_MISSING;
    }

    /**
     * The postal address a member's profile holds: their answers to the profile fields set for the address in the
     * finance settings, in that order, the empty ones left out, one line each.
     */
    private Address addressOf(int stationId, int memberId) {
        var fieldIds = settings.settings(stationId).addressFieldIds();
        Map<Integer, String> fieldNames = profileFields.findByStation(stationId).stream()
                .collect(Collectors.toMap(ProfileField::id, ProfileField::name));
        var set = fieldIds.stream().filter(fieldNames::containsKey).toList();
        Map<Integer, String> answers = profileFields.findValues(memberId).stream()
                .collect(Collectors.toMap(ProfileFieldValue::fieldId, value -> QuestionValues.read(value.value())
                        .strip()));
        String text = set.stream()
                .map(fieldId -> answers.getOrDefault(fieldId, ""))
                .filter(line -> !line.isEmpty())
                .collect(Collectors.joining("\n"));
        var names = set.stream().map(fieldNames::get).toList();
        return new Address(names, text);
    }

    /**
     * Where a member's address is read from and what it reads.
     *
     * @param fieldNames the names of the profile fields it is read from, in order
     * @param text       the address, one line per field answered, empty when none is
     */
    private record Address(List<String> fieldNames, String text) {

        List<String> missingFields() {
            return fieldNames.isEmpty() || !text.isEmpty() ? List.of() : fieldNames;
        }

        @Nullable
        FinanceReceiptBlocker blocker() {
            if (fieldNames.isEmpty()) return FinanceReceiptBlocker.ADDRESS_FIELDS_NOT_SET;
            if (text.isEmpty()) return FinanceReceiptBlocker.ADDRESS_MISSING;
            return null;
        }
    }

    /**
     * One holder in one calendar year.
     *
     * @param holderId the holder
     * @param year     the year
     */
    private record HolderYear(int holderId, int year) {
        static final Comparator<HolderYear> LATEST_FIRST =
                Comparator.comparingInt(HolderYear::year).reversed().thenComparingInt(HolderYear::holderId);
    }
}
