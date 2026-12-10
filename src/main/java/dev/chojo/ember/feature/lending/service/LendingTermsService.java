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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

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
     * @throws dev.chojo.ember.api.refusal.RefusalResponse for the partner level, a price without its unit or the
     *                                                     other way round, values out of range, or gear of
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
        requireValid(change, !keepMissing);
        requireOwnGear(stationId, level, targetId);
        var written = repository.upsert(
                stationId,
                audience,
                level,
                targetId,
                change.priceCents(),
                change.priceUnit(),
                blankToNull(change.priceNote()),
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
            var stored = new HashMap<String, LendingTerms>();
            for (var terms : repository.findByStation(stationId, audience)) {
                stored.put(key(terms.level(), targetOf(terms)), terms);
            }
            for (var change : changes) {
                ShareLevel level = change.level();
                if (level == null) throw FederationRefusal.SHARE_LEVEL_MISSING.raise();
                if (change.remove()) {
                    remove(stationId, audience, level, change.id());
                    continue;
                }
                var terms = change.terms();
                if (terms.empty()) continue;
                requirePairedAfter(stored.get(key(level, change.id())), terms);
                write(stationId, audience, level, change.id(), terms, true);
            }
        });
    }

    private static String key(ShareLevel level, int targetId) {
        return level + ":" + targetId;
    }

    private static int targetOf(LendingTerms terms) {
        return Objects.requireNonNull(
                switch (terms.level()) {
                    case INVENTORY -> terms.inventoryId();
                    case ART -> terms.artId();
                    case ITEM -> terms.itemId();
                });
    }

    /** Refuses a change that, kept together with the stored fields it leaves out, holds a price without its unit. */
    private static void requirePairedAfter(@Nullable LendingTerms stored, TermsChange change) {
        Integer cents = change.priceCents() != null ? change.priceCents() : stored == null ? null : stored.priceCents();
        PriceUnit unit = change.priceUnit() != null ? change.priceUnit() : stored == null ? null : stored.priceUnit();
        if ((cents == null) != (unit == null)) throw FederationRefusal.LENDING_TERMS_PRICE_INCOMPLETE.raise();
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
            Integer cents = found.get().priceCents();
            PriceUnit unit = found.get().priceUnit();
            if (cents == null || unit == null) continue;
            total += cents * unitsOf(unit, from, to) * line.quantity();
        }
        return total;
    }

    /**
     * How many times a price is charged over the days of a loan: once for the rental, for every day, or for every
     * weekend the days touch, at least one.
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

    private static void requireValid(TermsChange change, boolean paired) {
        if (paired && (change.priceCents() == null) != (change.priceUnit() == null)) {
            throw FederationRefusal.LENDING_TERMS_PRICE_INCOMPLETE.raise();
        }
        Integer cents = change.priceCents();
        Integer max = change.maxPerRequest();
        if ((cents != null && cents < 0) || (max != null && max < 1)) {
            throw FederationRefusal.LENDING_TERMS_OUT_OF_RANGE.raise();
        }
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
     * @param priceCents    the price in cents, or {@code null} for none
     * @param priceUnit     what the price is for, given exactly with a price
     * @param priceNote     a note shown with the price, or {@code null}
     * @param maxPerRequest how many one request may ask for at most, or {@code null}
     * @param position      where the gear stands in the list, {@code null} for the start
     */
    public record TermsChange(
            @Nullable Integer priceCents,
            @Nullable PriceUnit priceUnit,
            @Nullable String priceNote,
            @Nullable Integer maxPerRequest,
            @Nullable Integer position) {

        /** Whether the change holds nothing to keep. */
        public boolean empty() {
            return priceCents == null
                    && priceUnit == null
                    && (priceNote == null || priceNote.isBlank())
                    && maxPerRequest == null;
        }
    }

    /**
     * One change of a bulk call.
     *
     * @param level         what the change is about
     * @param id            the inventory, kind or piece
     * @param priceCents    the price in cents, or {@code null} for none
     * @param priceUnit     what the price is for, given exactly with a price
     * @param priceNote     a note shown with the price, or {@code null}
     * @param maxPerRequest how many one request may ask for at most, or {@code null}
     * @param remove        whether the change removes the row instead
     */
    public record BulkTermsChange(
            @Nullable ShareLevel level,
            int id,
            @Nullable Integer priceCents,
            @Nullable PriceUnit priceUnit,
            @Nullable String priceNote,
            @Nullable Integer maxPerRequest,
            boolean remove) {

        /** The fields the change sets; those left out keep their stored value. */
        public TermsChange terms() {
            return new TermsChange(priceCents, priceUnit, priceNote, maxPerRequest, null);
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
