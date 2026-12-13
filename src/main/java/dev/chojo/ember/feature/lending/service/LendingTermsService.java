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
import dev.chojo.ember.feature.lending.entity.PriceCover;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.repository.LendingTermsRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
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
                change.longestDays(),
                change.depositCents(),
                change.position(),
                keepMissing);
        if (keepMissing && mixed(written.price())) throw FederationRefusal.LENDING_TERMS_PRICE_MIXED.raise();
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
     * it names. A row is priced either flat or by length, so a flat price replaces the prices by length a row had,
     * and a price by length replaces its flat price.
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
     * What one piece costs over the days of a loan: the cheapest cover, or nothing where no price is set.
     *
     * @param price the prices
     * @param from  the first day
     * @param to    the last day
     * @return the price in cents
     */
    public static long priceOf(LinePrice price, LocalDate from, LocalDate to) {
        return cheapest(price, from, to).map(PriceCover::cents).orElse(0L);
    }

    /**
     * The cheapest way to cover the days of a loan with the prices of one piece.
     *
     * <p>Days, weekends and weeks combine: a day covers one day, a weekend the days of one Friday to Monday that fall
     * into the loan, at its full price however few they are, and a week any seven days in a row, a week cut short by
     * the loan's end counting in full. The days are walked once, and for each the cheapest cover of everything up to
     * it is kept: one more day, the weekend it closes, or the week it closes. The flat price of a whole loan replaces
     * that cover where it is cheaper. On a tie the smaller unit wins, and the combination wins over the flat price. Where
     * days, weekends and weeks cannot cover the loan, as with only a weekend price over days of no weekend, every
     * weekend the loan touches is charged, at least one, and the flat price replaces that where it is cheaper.
     *
     * @param price the prices
     * @param from  the first day
     * @param to    the last day, not before the first
     * @return the cover, empty where no price is set
     */
    public static Optional<PriceCover> cheapest(LinePrice price, LocalDate from, LocalDate to) {
        int days = (int) Math.max(1, ChronoUnit.DAYS.between(from, to) + 1);
        long[] cost = new long[days + 1];
        int[] start = new int[days + 1];
        PriceUnit[] unit = new PriceUnit[days + 1];
        for (int end = 1; end <= days; end++) {
            cost[end] = Long.MAX_VALUE;
            consider(cost, start, unit, end, end - 1, price.dayCents(), PriceUnit.PER_DAY);
            int weekendStart = weekendStart(from.plusDays(end - 1L), end - 1);
            if (weekendStart >= 0) {
                consider(cost, start, unit, end, weekendStart, price.weekendCents(), PriceUnit.PER_WEEKEND);
            }
            consider(cost, start, unit, end, Math.max(0, end - 7), price.weekCents(), PriceUnit.PER_WEEK);
        }
        var combination = cost[days] == Long.MAX_VALUE
                ? weekendsOnly(price, from, to)
                : Optional.of(traced(price, cost[days], start, unit));
        Integer rental = price.rentalCents();
        if (rental != null && combination.map(found -> rental < found.cents()).orElse(true)) {
            return Optional.of(
                    new PriceCover(rental, List.of(new PriceCover.CoverPart(PriceUnit.PER_RENTAL, 1, rental))));
        }
        return combination;
    }

    /** The cover the walk over the days found, its units counted from the last day back, weeks first. */
    private static PriceCover traced(LinePrice price, long cents, int[] start, PriceUnit[] unit) {
        var counts = new EnumMap<PriceUnit, Integer>(PriceUnit.class);
        for (int end = start.length - 1; end > 0; end = start[end]) counts.merge(unit[end], 1, Integer::sum);
        var parts = Stream.of(PriceUnit.PER_WEEK, PriceUnit.PER_WEEKEND, PriceUnit.PER_DAY)
                .filter(counts::containsKey)
                .map(each ->
                        new PriceCover.CoverPart(each, counts.get(each), Objects.requireNonNull(price.cents(each))))
                .toList();
        return new PriceCover(cents, parts);
    }

    /** Every weekend the days touch at the weekend price, for prices that cover nothing else. */
    private static Optional<PriceCover> weekendsOnly(LinePrice price, LocalDate from, LocalDate to) {
        Integer weekend = price.weekendCents();
        if (weekend == null) return Optional.empty();
        int count = 0;
        int lastWindow = -1;
        for (var day = from; !day.isAfter(to); day = day.plusDays(1)) {
            int window = weekendStart(day, 0) >= 0 ? weekendOf(day) : -1;
            if (window >= 0 && window != lastWindow) count++;
            if (window >= 0) lastWindow = window;
        }
        int weekends = Math.max(1, count);
        return Optional.of(new PriceCover(
                (long) weekend * weekends,
                List.of(new PriceCover.CoverPart(PriceUnit.PER_WEEKEND, weekends, weekend))));
    }

    /** The Friday a day of a weekend belongs to, as a day number. */
    private static int weekendOf(LocalDate day) {
        int sinceFriday =
                switch (day.getDayOfWeek()) {
                    case SATURDAY -> 1;
                    case SUNDAY -> 2;
                    case MONDAY -> 3;
                    default -> 0;
                };
        return (int) day.minusDays(sinceFriday).toEpochDay();
    }

    /**
     * The cheapest cover of a line's prices over a loan's days, for the views that show it.
     *
     * @param price the prices, or {@code null}
     * @param from  the first day, or {@code null} while none is chosen
     * @param to    the last day, the first when {@code null}
     * @return the cover, or {@code null} without a price or a first day
     */
    public static @Nullable PriceCover coverOf(
            @Nullable LinePrice price, @Nullable LocalDate from, @Nullable LocalDate to) {
        if (price == null || from == null) return null;
        LocalDate last = Objects.requireNonNullElse(to, from);
        if (last.isBefore(from)) return null;
        return cheapest(price, from, last).orElse(null);
    }

    /** Takes a unit covering the days from {@code from} up to {@code end} where it is set and cheaper. */
    private static void consider(
            long[] cost, int[] start, PriceUnit[] unit, int end, int from, @Nullable Integer cents, PriceUnit kind) {
        if (cents == null || cost[from] == Long.MAX_VALUE) return;
        long total = cost[from] + cents;
        if (total < cost[end]) {
            cost[end] = total;
            start[end] = from;
            unit[end] = kind;
        }
    }

    /**
     * Where the weekend a day belongs to begins among the days of the loan: the index of its Friday, or the first day
     * where the Friday lies before the loan; {@code -1} for a day of no weekend, Tuesday to Thursday.
     */
    private static int weekendStart(LocalDate day, int index) {
        int sinceFriday =
                switch (day.getDayOfWeek()) {
                    case FRIDAY -> 0;
                    case SATURDAY -> 1;
                    case SUNDAY -> 2;
                    case MONDAY -> 3;
                    default -> -1;
                };
        return sinceFriday < 0 ? -1 : Math.max(0, index - sinceFriday);
    }

    private static void requireTermsLevel(LendingAudience audience) {
        if (audience == LendingAudience.PARTNERS) throw FederationRefusal.LENDING_TERMS_NOT_FOR_PARTNERS.raise();
    }

    /**
     * Whether a price is both flat and by length. A loan is priced one way or the other, so terms carry either the
     * flat price of a whole loan or prices per day, weekend and week; a change of several rows is checked once it is
     * merged with what a row kept, inside its transaction, so a refused one leaves nothing behind.
     */
    private static boolean mixed(LinePrice price) {
        boolean byLength = Stream.of(price.dayCents(), price.weekendCents(), price.weekCents())
                .anyMatch(Objects::nonNull);
        return byLength && price.rentalCents() != null;
    }

    private static void requireValid(TermsChange change) {
        boolean negative = Stream.of(
                        change.dayCents(),
                        change.weekendCents(),
                        change.weekCents(),
                        change.rentalCents(),
                        change.depositCents())
                .anyMatch(cents -> cents != null && cents < 0);
        Integer max = change.maxPerRequest();
        Integer longest = change.longestDays();
        boolean outOfRange =
                (max != null && max < 1) || (longest != null && (longest < 1 || longest > LendingPeriods.MAX_DAYS));
        if (negative || outOfRange) throw FederationRefusal.LENDING_TERMS_OUT_OF_RANGE.raise();
        if (mixed(new LinePrice(
                change.dayCents(), change.weekendCents(), change.weekCents(), change.rentalCents(), null))) {
            throw FederationRefusal.LENDING_TERMS_PRICE_MIXED.raise();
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
     * @param dayCents      the price of one day in cents, or {@code null} for none
     * @param weekendCents  the price of one weekend, Friday to Monday, in cents, or {@code null} for none
     * @param weekCents     the price of one week in cents, or {@code null} for none
     * @param rentalCents   the flat price of a whole loan in cents, or {@code null} for none
     * @param priceNote     a note shown with the prices, or {@code null}
     * @param maxPerRequest how many one request may ask for at most, or {@code null}
     * @param longestDays   how many days one loan of the gear may last at most, or {@code null} for the station's
     * @param position      where the gear stands in the list, {@code null} for the start
     * @param depositCents  the deposit one piece asks, in cents, or {@code null} for none
     */
    public record TermsChange(
            @Nullable Integer dayCents,
            @Nullable Integer weekendCents,
            @Nullable Integer weekCents,
            @Nullable Integer rentalCents,
            @Nullable String priceNote,
            @Nullable Integer maxPerRequest,
            @Nullable Integer longestDays,
            @Nullable Integer position,
            @Nullable Integer depositCents) {

        /** Whether the change holds nothing to keep. */
        public boolean empty() {
            return dayCents == null
                    && weekendCents == null
                    && weekCents == null
                    && rentalCents == null
                    && (priceNote == null || priceNote.isBlank())
                    && maxPerRequest == null
                    && longestDays == null
                    && depositCents == null;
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
     * @param longestDays   how many days one loan of the gear may last at most, or {@code null} to keep it
     * @param remove        whether the change removes the row instead
     * @param depositCents  the deposit one piece asks, in cents, or {@code null} to keep it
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
            @Nullable Integer longestDays,
            boolean remove,
            @Nullable Integer depositCents) {

        /** The fields the change sets; those left out keep their stored value. */
        public TermsChange terms() {
            return new TermsChange(
                    dayCents,
                    weekendCents,
                    weekCents,
                    rentalCents,
                    priceNote,
                    maxPerRequest,
                    longestDays,
                    null,
                    depositCents);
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
