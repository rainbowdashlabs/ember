/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.ShareLevel;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingTerms;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The prices and limits a station sets for its members and for the public, beside its share rules and resolved
 * the same way: the terms of a piece win over those of its kind, and those of a kind over those of its inventory.
 * The two levels are independent, and partner stations borrow without terms.
 */
@Singleton
public class LendingTermsService {
    private static final Logger log = LoggerFactory.getLogger(LendingTermsService.class);
    private static final int MAX_BULK_CHANGES = 1000;

    private final LendingTermsRepository repository;
    private final InventoryShareService shares;

    @Inject
    public LendingTermsService(LendingTermsRepository repository, InventoryShareService shares) {
        this.repository = repository;
        this.shares = shares;
    }

    /**
     * Every row of terms one level has.
     *
     * @param stationId the station
     * @param audience  members or the public
     * @return the rows
     */
    public List<LendingTerms> list(int stationId, LendingAudience audience) {
        requireTermsLevel(audience);
        return repository.findByStation(stationId, audience);
    }

    /**
     * The terms of one level, read once and resolved per piece.
     *
     * @param stationId the station
     * @param audience  members or the public
     * @return the resolved terms
     */
    public Resolved termsFor(int stationId, LendingAudience audience) {
        requireTermsLevel(audience);
        var byInventory = new HashMap<Integer, LendingTerms>();
        var byArt = new HashMap<Integer, LendingTerms>();
        var byItem = new HashMap<Integer, LendingTerms>();
        for (var terms : repository.findByStation(stationId, audience)) {
            switch (terms.level()) {
                case INVENTORY -> byInventory.put(terms.inventoryId(), terms);
                case ART -> byArt.put(terms.artId(), terms);
                case ITEM -> byItem.put(terms.itemId(), terms);
            }
        }
        return new Resolved(Map.copyOf(byInventory), Map.copyOf(byArt), Map.copyOf(byItem));
    }

    /**
     * Sets the terms of one level for an inventory, a kind or a piece of the station, replacing price, note and
     * maximum; the position stays where none is given. Terms that hold nothing remove the row, so an empty row
     * never hides the terms of the kind or inventory above it.
     *
     * @return the row as written, or {@code null} where the change removed it
     * @throws dev.chojo.ember.api.refusal.RefusalResponse for the partner level, values out of range, or gear of
     *                                                     another station
     */
    public @Nullable LendingTerms set(
            int stationId, LendingAudience audience, ShareLevel level, int targetId, TermsChange change) {
        requireTermsLevel(audience);
        if (change.empty()) {
            remove(stationId, audience, level, targetId);
            return null;
        }
        return write(stationId, audience, level, targetId, change, false);
    }

    private LendingTerms write(
            int stationId,
            LendingAudience audience,
            ShareLevel level,
            int targetId,
            TermsChange change,
            boolean keepMissing) {
        requireValid(change);
        requireOwnGear(stationId, level, targetId);
        var written = repository.upsert(
                stationId,
                audience,
                level,
                targetId,
                new LinePrice(
                        change.dayCents(),
                        change.weekendCents(),
                        change.weekCents(),
                        change.rentalCents(),
                        blankToNull(change.priceNote())),
                change.maxPerRequest(),
                change.position(),
                keepMissing);
        log.info("Station {} set {} lending terms on {} {}", stationId, audience, level, targetId);
        return written;
    }

    /**
     * Removes the terms of one level for an inventory, a kind or a piece.
     *
     * @return whether there were any
     */
    public boolean remove(int stationId, LendingAudience audience, ShareLevel level, int targetId) {
        requireTermsLevel(audience);
        return repository.delete(stationId, audience, level, targetId);
    }

    /**
     * Applies several changes at once, all or none. A change keeps every field it leaves out, so setting a price
     * for several rows leaves their notes and maximums alone, and a change marked {@code remove} removes the row
     * it names.
     *
     * @param stationId the station
     * @param audience  members or the public
     * @param changes   the changes
     */
    public void applyAll(int stationId, LendingAudience audience, List<BulkTermsChange> changes) {
        requireTermsLevel(audience);
        if (changes.size() > MAX_BULK_CHANGES) throw FederationRefusal.SHARE_BULK_TOO_LARGE.raise();
        Transactions.run(() -> {
            for (var change : changes) {
                ShareLevel level = change.level();
                if (level == null) throw FederationRefusal.SHARE_LEVEL_MISSING.raise();
                if (change.remove()) {
                    remove(stationId, audience, level, change.id());
                    continue;
                }
                var terms = change.terms();
                if (terms.empty()) continue;
                write(stationId, audience, level, change.id(), terms, true);
            }
        });
    }

    /**
     * A non-binding price for a list of lines over a window, from the resolved terms of each line. A line
     * without a price adds nothing.
     *
     * @param terms the resolved terms of the level
     * @param lines what is asked for
     * @param from  the first day
     * @param to    the last day
     * @return the estimate in cents
     */
    public static long estimate(Resolved terms, List<EstimateLine> lines, LocalDate from, LocalDate to) {
        long total = 0;
        for (var line : lines) {
            var found = terms.of(line.inventoryId(), line.artId(), line.itemId());
            if (found.isEmpty()) continue;
            total += priceOf(found.get().price(), from, to) * line.quantity();
        }
        return total;
    }

    /**
     * What one piece costs over the days of a loan: the cheapest of the units its prices are set for, each counted
     * as often as the days need it, or nothing where no price is set.
     *
     * @param price the prices
     * @param from  the first day
     * @param to    the last day
     * @return the price in cents
     */
    public static long priceOf(LinePrice price, LocalDate from, LocalDate to) {
        return cheapestUnit(price, from, to)
                .map(unit -> (long) Objects.requireNonNull(price.cents(unit)) * unitsOf(unit, from, to))
                .orElse(0L);
    }

    /**
     * The unit that prices one piece cheapest over the days of a loan.
     *
     * @param price the prices
     * @param from  the first day
     * @param to    the last day
     * @return the unit, empty where no price is set
     */
    public static Optional<PriceUnit> cheapestUnit(LinePrice price, LocalDate from, LocalDate to) {
        return price.units().stream()
                .min(Comparator.comparingLong(
                        unit -> (long) Objects.requireNonNull(price.cents(unit)) * unitsOf(unit, from, to)));
    }

    /**
     * How many times a price is charged over the days of a loan: once for the rental, for every day, for every
     * weekend the days touch, or for every week the days run, a week begun counting in full; at least one.
     *
     * @param unit what the price is for
     * @param from the first day
     * @param to   the last day
     * @return how many units
     */
    public static long unitsOf(PriceUnit unit, LocalDate from, LocalDate to) {
        return switch (unit) {
            case PER_RENTAL -> 1;
            case PER_DAY -> Math.max(1, ChronoUnit.DAYS.between(from, to) + 1);
            case PER_WEEKEND -> Math.max(1, weekendsTouched(from, to));
            case PER_WEEK -> Math.max(1, Math.ceilDiv(ChronoUnit.DAYS.between(from, to) + 1, 7));
        };
    }

    /** How many weekends the window touches: every Saturday or Sunday in it starts or continues one. */
    static long weekendsTouched(LocalDate from, LocalDate to) {
        long count = 0;
        boolean inWeekend = false;
        for (var day = from; !day.isAfter(to); day = day.plusDays(1)) {
            boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (weekend && !inWeekend) count++;
            inWeekend = weekend;
        }
        return count;
    }

    private static void requireTermsLevel(LendingAudience audience) {
        if (audience == LendingAudience.PARTNERS) throw FederationRefusal.LENDING_TERMS_NOT_FOR_PARTNERS.raise();
    }

    private static void requireValid(TermsChange change) {
        boolean negative = Stream.of(change.dayCents(), change.weekendCents(), change.weekCents(), change.rentalCents())
                .anyMatch(cents -> cents != null && cents < 0);
        Integer max = change.maxPerRequest();
        if (negative || (max != null && max < 1)) throw FederationRefusal.LENDING_TERMS_OUT_OF_RANGE.raise();
    }

    private void requireOwnGear(int stationId, ShareLevel level, int targetId) {
        switch (level) {
            case INVENTORY -> shares.requireOwnInventory(stationId, targetId);
            case ART -> shares.requireOwnArt(stationId, targetId);
            case ITEM -> shares.requireOwnItem(stationId, targetId);
        }
    }

    private static @Nullable String blankToNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /**
     * The terms of one level, looked up the way share rules are: the piece's own, else its kind's, else its
     * inventory's.
     *
     * @param byInventory terms by inventory
     * @param byArt       terms by kind
     * @param byItem      terms by piece
     */
    public record Resolved(
            Map<Integer, LendingTerms> byInventory,
            Map<Integer, LendingTerms> byArt,
            Map<Integer, LendingTerms> byItem) {

        /** The terms that apply to one piece. */
        public Optional<LendingTerms> of(InventoryItem piece) {
            return of(piece.inventoryId(), piece.artId(), piece.id());
        }

        /**
         * The terms that apply to what a line names: the most specific of piece, kind and inventory.
         *
         * @param inventoryId the inventory, or {@code null}
         * @param artId       the kind, or {@code null}
         * @param itemId      the piece, or {@code null}
         * @return the terms, empty where none apply
         */
        public Optional<LendingTerms> of(
                @Nullable Integer inventoryId, @Nullable Integer artId, @Nullable Integer itemId) {
            if (itemId != null && byItem.containsKey(itemId)) return Optional.of(byItem.get(itemId));
            if (artId != null && byArt.containsKey(artId)) return Optional.of(byArt.get(artId));
            if (inventoryId != null && byInventory.containsKey(inventoryId)) {
                return Optional.of(byInventory.get(inventoryId));
            }
            return Optional.empty();
        }
    }

    /**
     * The terms as written for one inventory, kind or piece.
     *
     * @param dayCents      the price of one day in cents, or {@code null} for none
     * @param weekendCents  the price of one weekend, Friday to Monday, in cents, or {@code null} for none
     * @param weekCents     the price of one week in cents, or {@code null} for none
     * @param rentalCents   the flat price of a whole loan in cents, or {@code null} for none
     * @param priceNote     a note shown with the prices, or {@code null}
     * @param maxPerRequest how many one request may ask for at most, or {@code null}
     * @param position      where the gear stands in the list, {@code null} for the start
     */
    public record TermsChange(
            @Nullable Integer dayCents,
            @Nullable Integer weekendCents,
            @Nullable Integer weekCents,
            @Nullable Integer rentalCents,
            @Nullable String priceNote,
            @Nullable Integer maxPerRequest,
            @Nullable Integer position) {

        /** Whether the change holds nothing to keep. */
        public boolean empty() {
            return dayCents == null
                    && weekendCents == null
                    && weekCents == null
                    && rentalCents == null
                    && (priceNote == null || priceNote.isBlank())
                    && maxPerRequest == null;
        }
    }

    /**
     * One change of a bulk call. A price, the note or the maximum left out keeps its stored value, so a bulk call sets
     * a price on several rows without touching their other prices; a price is cleared on a single row.
     *
     * @param level         what the change is about
     * @param id            the inventory, kind or piece
     * @param dayCents      the price of one day in cents, or {@code null} to keep it
     * @param weekendCents  the price of one weekend in cents, or {@code null} to keep it
     * @param weekCents     the price of one week in cents, or {@code null} to keep it
     * @param rentalCents   the flat price of a whole loan in cents, or {@code null} to keep it
     * @param priceNote     a note shown with the prices, or {@code null} to keep it
     * @param maxPerRequest how many one request may ask for at most, or {@code null} to keep it
     * @param remove        whether the change removes the row instead
     */
    public record BulkTermsChange(
            @Nullable ShareLevel level,
            int id,
            @Nullable Integer dayCents,
            @Nullable Integer weekendCents,
            @Nullable Integer weekCents,
            @Nullable Integer rentalCents,
            @Nullable String priceNote,
            @Nullable Integer maxPerRequest,
            boolean remove) {

        /** The fields the change sets; those left out keep their stored value. */
        public TermsChange terms() {
            return new TermsChange(dayCents, weekendCents, weekCents, rentalCents, priceNote, maxPerRequest, null);
        }
    }

    /**
     * One line of a list to estimate.
     *
     * @param inventoryId the inventory, or {@code null}
     * @param artId       the kind, or {@code null}
     * @param itemId      the piece, or {@code null}
     * @param quantity    how many
     */
    public record EstimateLine(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            int quantity) {}
}
