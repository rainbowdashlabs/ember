/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.generator.entity.DocumentLanguage;
import dev.chojo.ember.util.EuroAmounts;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Records every change to a station's finances with who made it, and reads the history back. A change is recorded
 * by the service method that makes it, inside its transaction, so a change that fails leaves no entry and an entry
 * never misses its change.
 *
 * <p>The fields of an entry are readable values with names, never member ids: a category by its name, an amount in
 * cents, an IBAN masked to its last four digits. A deleted booking is kept as a full copy, so its number stays
 * explained after the booking is gone.
 */
@Singleton
public class FinanceChangeLog {
    private static final int MASK_KEEP = 4;

    private final FinanceChangeRepository changes;
    private final FinanceCategoryRepository categories;
    private final FinanceFundRepository funds;

    /**
     * Creates the log.
     *
     * @param changes    the stored entries
     * @param categories the categories, named in booking entries
     * @param funds      the funds, named in booking entries
     */
    @Inject
    public FinanceChangeLog(
            FinanceChangeRepository changes, FinanceCategoryRepository categories, FinanceFundRepository funds) {
        this.changes = changes;
        this.categories = categories;
        this.funds = funds;
    }

    /**
     * Removes the recorded reads of bank details made before a moment.
     *
     * @param before the moment
     * @return how many were removed
     */
    public int forgetReadsBefore(Instant before) {
        return changes.forgetReadsBefore(before);
    }

    /**
     * Records one change.
     *
     * @param actor who made it
     * @param entry what was changed
     */
    public void record(ChangeActor actor, ChangeEntry entry) {
        changes.record(actor, entry);
    }

    /**
     * Records a booking made, changed or removed. A change records the fields that differ before and after; a
     * removal records the whole booking, so its number stays explained.
     *
     * @param actor  who made the change
     * @param action what was done
     * @param before the booking before, null for one created
     * @param after  the booking after, null for one removed
     */
    public void booking(
            ChangeActor actor, ChangeAction action, @Nullable FinanceBooking before, @Nullable FinanceBooking after) {
        var shown = Objects.requireNonNull(after != null ? after : before, "a booking before or after");
        var names = new Names();
        var entry = ChangeEntry.of(shown.stationId(), ChangeSubject.BOOKING, shown.id(), action, label(shown, names))
                .on(shown.accountId(), shown.fundId())
                .about(shown.memberId())
                .booking(shown.year(), shown.number());
        change(
                actor,
                entry,
                before == null ? null : bookingFields(before, names),
                after == null ? null : bookingFields(after, names));
    }

    /**
     * Records a change with the fields before and after. Where both are given, only the fields that differ are kept,
     * and a save that changed nothing is not recorded.
     *
     * @param actor  who made the change
     * @param entry  what was changed, without fields
     * @param before the fields before, null for a creation
     * @param after  the fields after, null for a removal
     */
    public void change(
            ChangeActor actor,
            ChangeEntry entry,
            @Nullable Map<String, Object> before,
            @Nullable Map<String, Object> after) {
        if (before == null || after == null) {
            record(actor, entry.fields(before, after));
            return;
        }
        var changedBefore = new LinkedHashMap<String, Object>();
        var changedAfter = new LinkedHashMap<String, Object>();
        for (var field : after.entrySet()) {
            Object old = before.get(field.getKey());
            if (!Objects.equals(old, field.getValue())) {
                changedBefore.put(field.getKey(), old);
                changedAfter.put(field.getKey(), field.getValue());
            }
        }
        if (changedAfter.isEmpty()) return;
        record(actor, entry.fields(changedBefore, changedAfter));
    }

    /**
     * What was changed on one fund of an account, the latest first.
     *
     * @param accountId the account
     * @param fundId    the fund
     * @param limit     the most entries read
     * @return the entries
     */
    public List<FinanceChange> ofFund(int accountId, int fundId, int limit) {
        return changes.ofFund(accountId, fundId, limit);
    }

    /**
     * What was changed on an account, the latest first.
     *
     * @param accountId the account
     * @param limit     the most entries read
     * @return the entries
     */
    public List<FinanceChange> ofAccount(int accountId, int limit) {
        return changes.ofAccount(accountId, List.of(), limit);
    }

    /**
     * What was changed on one thing, the latest first.
     *
     * @param stationId the station the thing belongs to
     * @param subject   the kind of thing
     * @param subjectId the thing
     * @return the entries
     */
    public List<FinanceChange> ofSubject(int stationId, ChangeSubject subject, int subjectId) {
        return changes.ofSubject(stationId, subject, subjectId);
    }

    /**
     * Forgets the entries on a member's bank details as the member is erased: they describe personal data that goes
     * with the member, while the entries on bookings and claims stay under the bookkeeping duty.
     *
     * @param memberId the member
     */
    public void memberDeleted(int memberId) {
        changes.forgetBankOf(memberId);
    }

    /**
     * An IBAN as the log keeps it: its last four characters, the rest masked, so a change is visible without keeping
     * a second copy of the number.
     *
     * @param iban the IBAN, or null
     * @return the masked IBAN, or null
     */
    public static @Nullable String masked(@Nullable String iban) {
        if (iban == null || iban.isBlank()) return null;
        String compact = iban.replace(" ", "");
        if (compact.length() <= MASK_KEEP) return compact;
        return "…" + compact.substring(compact.length() - MASK_KEEP);
    }

    /** A booking as one line of the history: its reference, amount and what it was for. */
    private String label(FinanceBooking booking, Names names) {
        String what = booking.purpose().isBlank() ? names.category(booking.categoryId()) : booking.purpose();
        String amount = EuroAmounts.figures(booking.amountCents(), DocumentLanguage.DE);
        String label = booking.reference(names.startMonth(booking.stationId())) + ", " + amount;
        return what.isBlank() ? label : label + ", " + what;
    }

    private static Map<String, Object> bookingFields(FinanceBooking booking, Names names) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("year", booking.year());
        fields.put("number", booking.number());
        fields.put("bookedOn", booking.bookedOn().toString());
        fields.put("amountCents", booking.amountCents());
        fields.put("category", names.category(booking.categoryId()));
        fields.put("fund", names.fund(booking.fundId()));
        fields.put("party", booking.counterpartyName());
        fields.put("purpose", booking.purpose());
        return fields;
    }

    /**
     * The names of categories and funds and the month the station's financial years start in, each read once per entry
     * however often the entry shows it.
     */
    private final class Names {
        private final Map<Integer, String> categoryNames = new HashMap<>();
        private final Map<Integer, String> fundNames = new HashMap<>();
        private final Map<Integer, Integer> startMonths = new HashMap<>();

        int startMonth(int stationId) {
            return startMonths.computeIfAbsent(
                    stationId, id -> categories.settings(id).yearStartMonth());
        }

        String category(@Nullable Integer categoryId) {
            if (categoryId == null) return "";
            return categoryNames.computeIfAbsent(
                    categoryId,
                    id -> categories.findById(id).map(FinanceCategory::name).orElse(""));
        }

        String fund(@Nullable Integer fundId) {
            if (fundId == null) return "";
            return fundNames.computeIfAbsent(
                    fundId, id -> funds.findById(id).map(FinanceFund::name).orElse(""));
        }
    }
}
