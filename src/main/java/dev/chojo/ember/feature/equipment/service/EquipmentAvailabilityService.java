/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.equipment.service;

import dev.chojo.ember.feature.equipment.entity.ClaimOrigin;
import dev.chojo.ember.feature.equipment.entity.ClaimSnapshot;
import dev.chojo.ember.feature.equipment.entity.EquipmentAvailability;
import dev.chojo.ember.feature.equipment.entity.EquipmentClaim;
import dev.chojo.ember.feature.equipment.entity.EquipmentHandover;
import dev.chojo.ember.feature.equipment.entity.EquipmentNeed;
import dev.chojo.ember.feature.equipment.repository.EquipmentAvailabilityRepository;
import dev.chojo.ember.feature.equipment.repository.EquipmentNeedRepository;
import dev.chojo.ember.feature.events.entity.StationCalendar;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.events.service.OccurrenceCalendar;
import dev.chojo.ember.feature.events.service.OccurrenceWindows;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.LineTarget;
import dev.chojo.ember.feature.inventory.entity.ResolvedTarget;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The one definition of free, which everything asks.
 *
 * <p>Free over a window means the stock, minus every claim whose window overlaps it, whatever the
 * claim's origin: the station's own appointments, the loans it has agreed to, and the periods it has
 * set aside. One function, asked by the needs panel and by the lending path alike. Two separate
 * calculations that merely checked each other at the last moment would be two definitions of free,
 * they would drift, and the conflict would surface when somebody says yes rather than when they plan.
 *
 * <p>Nothing is locked and nothing is refused. Two appointments may both need the last trailer on the
 * same weekend; the answer then reports the over-claim and names the appointments involved, because
 * planning is writing down rather than taking, and a tool that refuses to record a conflict does not
 * remove the conflict, it hides it until the Saturday.
 */
@Singleton
public class EquipmentAvailabilityService {

    /**
     * How far outside the queried window an occurrence may lie and still reach into it, which bounds the
     * walk over the recurrence rule. A lead or trail beyond this is refused when the line is written.
     */
    static final int MAX_LEAD_TRAIL_DAYS = 60;

    private final EquipmentAvailabilityRepository availabilityRepository;
    private final EquipmentNeedRepository needRepository;
    private final EventRepository eventRepository;
    private final OccurrenceCalendar occurrenceCalendar;

    @Inject
    public EquipmentAvailabilityService(
            EquipmentAvailabilityRepository availabilityRepository,
            EquipmentNeedRepository needRepository,
            EventRepository eventRepository,
            OccurrenceCalendar occurrenceCalendar) {
        this.availabilityRepository = availabilityRepository;
        this.needRepository = needRepository;
        this.eventRepository = eventRepository;
        this.occurrenceCalendar = occurrenceCalendar;
    }

    /**
     * Fills in the levels above a target and reads its name.
     *
     * @param target what to resolve
     * @return the resolved target, or empty when it points at something that no longer exists
     */
    public Optional<ResolvedTarget> resolve(LineTarget target) {
        return availabilityRepository.resolve(target);
    }

    /**
     * What a station has free of one thing over one window.
     *
     * @param stationId the station asking
     * @param target    what is being asked about
     * @param from      the first moment of the window
     * @param to        the last moment of the window
     * @return the stock and everything already holding some of it
     */
    public EquipmentAvailability availability(int stationId, LineTarget target, Instant from, Instant to) {
        return availability(stationId, target, from, to, null);
    }

    /**
     * What a station has free of one thing over one window, leaving one line's own claim out.
     *
     * <p>A line asking what it can still find must not count itself as competition, which is the only
     * reason this exists beside {@link #availability(int, LineTarget, Instant, Instant)}.
     *
     * @param stationId   the station asking
     * @param target      what is being asked about
     * @param from        the first moment of the window
     * @param to          the last moment of the window
     * @param ignoreNeedId the line not to count, or {@code null} to count every one
     * @return the stock and everything already holding some of it
     */
    public EquipmentAvailability availability(
            int stationId, LineTarget target, Instant from, Instant to, @Nullable Integer ignoreNeedId) {
        return availability(stationId, target, from, to, ignoreNeedId, null);
    }

    /**
     * What a station has free of one thing over one window, leaving one line and one lending request
     * out.
     *
     * <p>The request is left out for the same reason a line is: what fills an approved request must
     * not read that request's own promise as gear somebody else has taken, and by the time it is
     * filled the request is approved and therefore already counts as a loan.
     *
     * @param stationId       the station asking
     * @param target          what is being asked about
     * @param from            the first moment of the window
     * @param to              the last moment of the window
     * @param ignoreNeedId    the line not to count, or {@code null} to count every one
     * @param ignoreRequestId the lending request not to count, or {@code null} to count every one
     * @return the stock and everything already holding some of it
     */
    public EquipmentAvailability availability(
            int stationId,
            LineTarget target,
            Instant from,
            Instant to,
            @Nullable Integer ignoreNeedId,
            @Nullable Integer ignoreRequestId) {
        ResolvedTarget question = availabilityRepository
                .resolve(target)
                .orElseThrow(() -> new IllegalArgumentException("The equipment does not exist"));
        int stock = availabilityRepository.stockOf(stationId, target);
        List<EquipmentClaim> claims = new ClaimSnapshot(claims(stationId, from, to, ignoreNeedId, ignoreRequestId))
                .against(question, stock, from, to);
        return new EquipmentAvailability(question, from, to, stock, claims);
    }

    /**
     * Holds the station's reservations of its own gear to one writer until the running transaction ends, so the
     * free count read after it stays true until the reservation is written.
     *
     * @param stationId the station
     */
    public void lockReservations(int stationId) {
        availabilityRepository.lockReservations(stationId);
    }

    /**
     * Every claim on a station's stock over a span, read once, for a caller that counts many windows or
     * many things inside it.
     *
     * @param stationId the station
     * @param from      the first moment of the span
     * @param to        the last moment of the span
     * @return the claims
     */
    public ClaimSnapshot snapshot(int stationId, Instant from, Instant to) {
        return snapshot(stationId, from, to, null);
    }

    /**
     * The same, leaving one lending request out, for that request asking what it can still find.
     *
     * @param ignoreRequestId the lending request not to count, or {@code null} to count every one
     */
    public ClaimSnapshot snapshot(int stationId, Instant from, Instant to, @Nullable Integer ignoreRequestId) {
        return new ClaimSnapshot(claims(stationId, from, to, null, ignoreRequestId));
    }

    /**
     * Whether a block takes something over a window: one on the station, its inventory or, for a piece,
     * the piece itself.
     *
     * @param stationId the station
     * @param target    what is asked about
     * @param from      the first moment of the window
     * @param to        the last moment of the window
     * @return {@code true} when a block covers it, or when it no longer exists
     */
    public boolean blocked(int stationId, LineTarget target, Instant from, Instant to) {
        return availabilityRepository
                .resolve(target)
                .map(resolved -> snapshot(stationId, from, to).blocked(resolved, from, to))
                .orElse(true);
    }

    /**
     * The clock a station keeps its days by, the one its loans and blocks are counted on.
     *
     * @param stationId the station
     * @return its time zone
     */
    public ZoneId zoneOf(int stationId) {
        return occurrenceCalendar.zoneOf(stationId);
    }

    /**
     * The questions about every inventory and kind given, with the stock of all of them read at once:
     * the same as {@link #question(int, LineTarget)} for each, in one query.
     *
     * @param stationId   the station
     * @param inventories inventories of the station
     * @param kinds       kinds of those inventories
     * @return one question per inventory and kind
     */
    public Map<LineTarget, ClaimSnapshot.Question> questionsAt(
            int stationId, Collection<Inventory> inventories, Collection<InventoryArt> kinds) {
        var perInventory = new HashMap<Integer, Integer>();
        var perKind = new HashMap<Integer, Integer>();
        for (var stock : availabilityRepository.stockByStation(stationId)) {
            perInventory.merge(stock.inventoryId(), stock.count(), Integer::sum);
            if (stock.artId() != null) perKind.merge(stock.artId(), stock.count(), Integer::sum);
        }
        var questions = new HashMap<LineTarget, ClaimSnapshot.Question>();
        for (var inventory : inventories) {
            var target = LineTarget.inventory(inventory.id());
            questions.put(
                    target,
                    new ClaimSnapshot.Question(
                            target,
                            new ResolvedTarget(null, null, inventory.id(), inventory.name()),
                            perInventory.getOrDefault(inventory.id(), 0)));
        }
        for (var kind : kinds) {
            var target = LineTarget.art(kind.id());
            questions.put(
                    target,
                    new ClaimSnapshot.Question(
                            target,
                            new ResolvedTarget(null, kind.id(), kind.inventoryId(), kind.name()),
                            perKind.getOrDefault(kind.id(), 0)));
        }
        return questions;
    }

    /**
     * One thing to ask a snapshot about, resolved with its stock.
     *
     * @param stationId the station
     * @param target    what is asked about
     * @return the question, or empty where the thing no longer exists
     */
    public Optional<ClaimSnapshot.Question> question(int stationId, LineTarget target) {
        return availabilityRepository
                .resolve(target)
                .map(resolved -> new ClaimSnapshot.Question(
                        target, resolved, availabilityRepository.stockOf(stationId, target)));
    }

    /**
     * The pieces of one target nobody has set aside by name over a window.
     *
     * <p>Loose claims name no pieces, so they cannot take one out of this list; they take a count out
     * of {@link EquipmentAvailability#free()} instead. What is dropped here is what a piece-level
     * claim points at: a piece already handed over for another date, a piece set aside for a
     * partner, a piece a block names, and the pieces of a kind a block takes whole. A block on the whole
     * target, its inventory or the station leaves nothing.
     *
     * @param stationId the station asking
     * @param target    what is being asked about
     * @param from      the first moment of the window
     * @param to        the last moment of the window
     * @return the piece IDs, in a stable order
     */
    public List<Integer> freePieces(int stationId, LineTarget target, Instant from, Instant to) {
        return freePieces(stationId, target, from, to, null);
    }

    /**
     * The same, leaving one lending request out, which is that request filling itself: the pieces its own
     * lines name are not taken from it by its own claim.
     *
     * @param ignoreRequestId the lending request not to count, or {@code null} to count every one
     */
    public List<Integer> freePieces(
            int stationId, LineTarget target, Instant from, Instant to, @Nullable Integer ignoreRequestId) {
        return freePiecesIn(stationId, target, from, to, snapshot(stationId, from, to, ignoreRequestId));
    }

    /**
     * The same, leaving out the claims given, as {@link #availabilityBeside} does.
     *
     * @param aside the claims not to count
     */
    public List<Integer> freePiecesBeside(
            int stationId, LineTarget target, Instant from, Instant to, Predicate<EquipmentClaim> aside) {
        return freePiecesIn(stationId, target, from, to, snapshotBeside(stationId, from, to, aside));
    }

    private List<Integer> freePiecesIn(
            int stationId, LineTarget target, Instant from, Instant to, ClaimSnapshot snapshot) {
        var resolved = availabilityRepository.resolve(target).orElse(null);
        if (resolved == null || snapshot.blocked(resolved, from, to)) return List.of();
        var taken = new HashSet<>(snapshot.named(from, to));
        for (int kind : snapshot.blockedKinds(from, to)) {
            taken.addAll(availabilityRepository.piecesOf(stationId, LineTarget.art(kind)));
        }
        return availabilityRepository.piecesOf(stationId, target).stream()
                .filter(id -> !taken.contains(id))
                .toList();
    }

    /**
     * Everything holding some of a station's stock over a window, from all three origins.
     *
     * @param stationId    the station
     * @param from         the first moment of the window
     * @param to           the last moment of the window
     * @param ignoreNeedId the line not to count, or {@code null} to count every one
     * @return the claims
     */
    public List<EquipmentClaim> claims(int stationId, Instant from, Instant to, @Nullable Integer ignoreNeedId) {
        return claims(stationId, from, to, ignoreNeedId, null);
    }

    /**
     * Everything holding some of a station's stock over a window, from all three origins, leaving one
     * line and one lending request out. A claim on a damaged piece is left out too: the stock no longer
     * counts that piece, so the claim would take it away a second time.
     *
     * @param stationId       the station
     * @param from            the first moment of the window
     * @param to              the last moment of the window
     * @param ignoreNeedId    the line not to count, or {@code null} to count every one
     * @param ignoreRequestId the lending request not to count, or {@code null} to count every one
     * @return the claims
     */
    public List<EquipmentClaim> claims(
            int stationId,
            Instant from,
            Instant to,
            @Nullable Integer ignoreNeedId,
            @Nullable Integer ignoreRequestId) {
        return claimsBesideLine(stationId, from, to, ignoreNeedId, ignoreRequestId, claim -> false)
                .others();
    }

    /**
     * The claims on a station's stock over a window beside one line of an appointment, and the own gear
     * reserved for that appointment that answers that line.
     *
     * <p>The line itself is counted while the reservations are shared out, so it gets the share it is
     * owed among its appointment's lines, and only then is it left out of the claims.
     *
     * @param lineNeedId      the line, or {@code null} to count every one
     * @param ignoreRequestId the lending request not to count, or {@code null} to count every one
     * @param aside           claims left out once the reservations are shared out
     */
    private ClaimsBesideLine claimsBesideLine(
            int stationId,
            Instant from,
            Instant to,
            @Nullable Integer lineNeedId,
            @Nullable Integer ignoreRequestId,
            Predicate<EquipmentClaim> aside) {
        var resolved = new HashMap<LineTarget, ResolvedTarget>();
        var claims = new ArrayList<EquipmentClaim>();
        claims.addAll(ownClaims(stationId, from, to, null, resolved));
        ZoneId zone = zoneOf(stationId);
        claims.addAll(loanClaims(stationId, zone, from, to, ignoreRequestId, resolved));
        claims.addAll(blockClaims(stationId, zone, from, to, resolved));
        var damaged = availabilityRepository.damagedPieces(stationId);
        if (!damaged.isEmpty()) claims.removeIf(claim -> namesOneOf(claim, damaged));
        var shared = shareReservations(claims);
        var others = new ArrayList<>(shared.claims());
        others.removeIf(aside);
        if (lineNeedId == null) return new ClaimsBesideLine(others, List.of());
        others.removeIf(claim -> claim.origin() == ClaimOrigin.OWN_NEED && lineNeedId.equals(claim.needId()));
        return new ClaimsBesideLine(others, shared.taken().getOrDefault(lineNeedId, List.of()));
    }

    /**
     * The claims beside one line, and the own gear reserved for its appointment that answers it.
     *
     * @param others every claim but the line's own
     * @param taken  what the line took of each reservation answering it
     */
    private record ClaimsBesideLine(List<EquipmentClaim> others, List<Taken> taken) {}

    /**
     * What one line took of one reservation.
     *
     * @param reservation the reservation
     * @param amount      how many of its pieces answer the line
     */
    record Taken(EquipmentClaim reservation, int amount) {}

    /**
     * What a station has free of one thing for one line of an appointment, and how much of the own gear
     * reserved for that appointment answers the line.
     *
     * <p>The availability is the one {@link #availability(int, LineTarget, Instant, Instant, Integer)}
     * gives for the line. Reservations are shared out among the appointment's lines: a reservation picked for
     * a line answers that line, a substitute of another kind included, and the others go to the lines they
     * cover in the order the lines were written, so two lines never both count one reserved piece.
     *
     * @param stationId the station asking
     * @param target    what the line asks for
     * @param from      the first moment of the line's window
     * @param to        the last moment of the line's window
     * @param needId    the line
     * @return the availability and the line's share of the reservations
     */
    public LineAvailability lineAvailability(int stationId, LineTarget target, Instant from, Instant to, int needId) {
        ResolvedTarget question = availabilityRepository
                .resolve(target)
                .orElseThrow(() -> new IllegalArgumentException("The equipment does not exist"));
        int stock = availabilityRepository.stockOf(stationId, target);
        var beside = claimsBesideLine(stationId, from, to, needId, null, claim -> false);
        List<EquipmentClaim> claims = new ClaimSnapshot(beside.others()).against(question, stock, from, to);
        int reserved = beside.taken().stream().mapToInt(Taken::amount).sum();
        int reservedOfTarget = beside.taken().stream()
                .filter(taken -> taken.reservation().touches(question, from, to))
                .mapToInt(Taken::amount)
                .sum();
        return new LineAvailability(
                new EquipmentAvailability(question, from, to, stock, claims), reserved, reservedOfTarget);
    }

    /**
     * What is free for one line, and its share of the own gear reserved for its appointment.
     *
     * @param availability     the stock and every claim beside the line
     * @param reserved         how many reserved pieces answer the line, substitutes included
     * @param reservedOfTarget how many of them are of the gear the line asks for, and so among its claims
     */
    public record LineAvailability(EquipmentAvailability availability, int reserved, int reservedOfTarget) {}

    /**
     * What a station has free of one thing over a window, leaving out the claims given.
     *
     * <p>Setting own gear aside for an appointment asks this with the appointment's own lines for the date
     * left out: the reservation is what answers them, so the stock they count is exactly what may be set
     * aside for them.
     *
     * @param aside the claims not to count
     */
    public EquipmentAvailability availabilityBeside(
            int stationId, LineTarget target, Instant from, Instant to, Predicate<EquipmentClaim> aside) {
        ResolvedTarget question = availabilityRepository
                .resolve(target)
                .orElseThrow(() -> new IllegalArgumentException("The equipment does not exist"));
        int stock = availabilityRepository.stockOf(stationId, target);
        var others = claimsBesideLine(stationId, from, to, null, null, aside).others();
        return new EquipmentAvailability(
                question, from, to, stock, new ClaimSnapshot(others).against(question, stock, from, to));
    }

    /**
     * Every claim over a span leaving out the claims given, for a caller that counts many windows or many
     * things inside it.
     *
     * @param aside the claims not to count
     */
    public ClaimSnapshot snapshotBeside(int stationId, Instant from, Instant to, Predicate<EquipmentClaim> aside) {
        return new ClaimSnapshot(
                claimsBesideLine(stationId, from, to, null, null, aside).others());
    }

    /**
     * The claims a station's own lines of one date of an appointment make, which a reservation for that
     * date answers.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return the test
     */
    public static Predicate<EquipmentClaim> linesOf(int eventId, LocalDate date) {
        return claim -> claim.origin() == ClaimOrigin.OWN_NEED
                && Integer.valueOf(eventId).equals(claim.eventId())
                && date.equals(claim.eventDate());
    }

    /**
     * The claims with every appointment's need lessened by the own gear reserved for it.
     *
     * @param claims every claim over the window
     * @return the same claims in the same order, the open part of each need lessened by what is reserved
     * for it, and left out where nothing of it remains open
     * @see #shareReservations(List)
     */
    static List<EquipmentClaim> lessWhatIsReserved(List<EquipmentClaim> claims) {
        return shareReservations(claims).claims();
    }

    /**
     * The claims with every appointment's need lessened by the own gear reserved for it, and what each line
     * took of which reservation.
     *
     * <p>A reservation is the answer to a need, not a second claim beside it: an appointment needing four
     * benches that has four set aside holds four, not eight. Counting both took the reserved gear away
     * twice and showed every other appointment an over-claim that was not there.
     *
     * <p>A reservation picked for a line answers exactly that line, up to its amount, whatever gear it sets
     * aside: a substitute of another kind counts for the line as a loan of a partner does. Where in doubt a
     * need stays counted, because counting gear twice only shows a shortage nobody has, while counting it
     * too little lends out what is promised. So a reservation picked for no line is used up once, across the
     * lines it answers in the order they were written; it lessens a line only when it covers the line's whole
     * time and the very gear the line asks for, and a reserved number of a kind never stands for one chosen
     * piece.
     *
     * @param claims every claim over the window
     * @return the lessened claims and what each line took
     */
    static SharedReservations shareReservations(List<EquipmentClaim> claims) {
        var reservations = claims.stream()
                .filter(EquipmentAvailabilityService::isReservation)
                .toList();
        if (reservations.isEmpty()) return new SharedReservations(claims, Map.of());
        int[] left = reservations.stream().mapToInt(EquipmentClaim::quantity).toArray();
        var needs = claims.stream()
                .filter(claim -> claim.origin() == ClaimOrigin.OWN_NEED && !claim.firm())
                .sorted(Comparator.comparing(
                                (EquipmentClaim claim) -> Objects.requireNonNullElse(claim.needId(), Integer.MAX_VALUE))
                        .thenComparing(EquipmentClaim::from))
                .toList();
        var open = new IdentityHashMap<EquipmentClaim, Integer>();
        var taken = new HashMap<Integer, List<Taken>>();
        for (var need : needs) {
            int rest = need.quantity();
            for (boolean linked : new boolean[] {true, false}) {
                for (int r = 0; r < reservations.size() && rest > 0; r++) {
                    var reservation = reservations.get(r);
                    if (left[r] == 0 || !(linked ? isPickedFor(reservation, need) : answers(reservation, need))) {
                        continue;
                    }
                    int amount = Math.min(left[r], rest);
                    left[r] -= amount;
                    rest -= amount;
                    Integer line = need.needId();
                    if (line != null)
                        taken.computeIfAbsent(line, key -> new ArrayList<>()).add(new Taken(reservation, amount));
                }
            }
            open.put(need, rest);
        }
        var lessened = new ArrayList<EquipmentClaim>();
        for (var claim : claims) {
            Integer rest = open.get(claim);
            if (rest == null) {
                lessened.add(claim);
            } else if (rest > 0) {
                lessened.add(new EquipmentClaim(
                        claim.origin(),
                        claim.target(),
                        claim.label(),
                        claim.eventId(),
                        claim.eventDate(),
                        rest,
                        claim.from(),
                        claim.to(),
                        false,
                        claim.needId()));
            }
        }
        return new SharedReservations(lessened, taken);
    }

    /**
     * The claims once the reservations are shared out, and what each line took.
     *
     * @param claims the claims, needs lessened by what is reserved for them
     * @param taken  per line, what it took of which reservation
     */
    record SharedReservations(List<EquipmentClaim> claims, Map<Integer, List<Taken>> taken) {}

    /**
     * Whether a reservation was picked for the line a need claims for, on the need's appointment and date, and
     * holds over the whole of the need's time: a reservation for the date alone does not stand in for the day
     * before the gear is loaded.
     */
    private static boolean isPickedFor(EquipmentClaim reservation, EquipmentClaim need) {
        Integer line = reservation.needId();
        if (line == null || !line.equals(need.needId())) return false;
        LocalDate date = reservation.eventDate();
        if (date != null && !date.equals(need.eventDate())) return false;
        return !reservation.from().isAfter(need.from()) && !reservation.to().isBefore(need.to());
    }

    private static boolean isReservation(EquipmentClaim claim) {
        return claim.eventId() != null
                && (claim.origin() == ClaimOrigin.BLOCK || claim.origin() == ClaimOrigin.BLOCK_COUNT);
    }

    /**
     * Whether a reservation sets gear aside for the appointment and date a need claims it for, over the
     * whole of the need's time, and for the gear the need asks for.
     */
    private static boolean answers(EquipmentClaim reservation, EquipmentClaim need) {
        if (reservation.needId() != null) return false;
        if (!Objects.equals(reservation.eventId(), need.eventId())) return false;
        LocalDate date = reservation.eventDate();
        if (date != null && !date.equals(need.eventDate())) return false;
        var reserved = reservation.target();
        var needed = need.target();
        if (reserved == null || needed == null || !covers(reservation.origin(), reserved, needed)) return false;
        return !reservation.from().isAfter(need.from()) && !reservation.to().isBefore(need.to());
    }

    /**
     * Whether what a reservation sets aside is the gear a need asks for.
     *
     * <p>A chosen piece answers a need for that piece, or one piece of a need for a number of its kind or
     * inventory. A number of a kind or of an inventory covers a need for a number of exactly that, never
     * one chosen piece, since the number need not include it. A block on all of a kind or an inventory
     * covers every need inside it.
     *
     * @param origin   whether the reservation names a number or everything it covers
     * @param reserved what is set aside
     * @param needed   what the need asks for
     */
    private static boolean covers(ClaimOrigin origin, ResolvedTarget reserved, ResolvedTarget needed) {
        Integer piece = reserved.itemId();
        Integer neededPiece = needed.itemId();
        Integer kind = reserved.artId();
        Integer neededKind = needed.artId();
        if (piece != null) {
            if (neededPiece != null) return piece.equals(neededPiece);
            if (neededKind != null) return neededKind.equals(kind);
            return Objects.equals(needed.inventoryId(), reserved.inventoryId());
        }
        if (origin == ClaimOrigin.BLOCK_COUNT) {
            if (neededPiece != null) return false;
            if (kind != null) return kind.equals(neededKind);
            return neededKind == null && Objects.equals(reserved.inventoryId(), needed.inventoryId());
        }
        if (kind != null) return kind.equals(neededKind);
        return Objects.equals(reserved.inventoryId(), needed.inventoryId());
    }

    /**
     * The occurrences one appointment produces inside a window, widened by the longest lead and trail
     * its lines carry so that an occurrence just outside can still reach in.
     *
     * @param event  the appointment
     * @param calendar the station's calendar, breaks included
     * @param from   the first moment of the window
     * @param to     the last moment of the window
     * @param slack  the widest lead or trail to allow for
     * @return the dates, in order
     */
    public static List<LocalDate> occurrencesIn(
            StationEvent event, StationCalendar calendar, Instant from, Instant to, int slack) {
        LocalDate first = from.atZone(calendar.zone()).toLocalDate().minusDays(slack + 1L);
        LocalDate last = to.atZone(calendar.zone()).toLocalDate().plusDays(slack + 1L);
        if (event.isRecurring()) return calendar.between(event, first, last);
        LocalDate single = OccurrenceWindows.singleDateOf(event, calendar.zone());
        if (single != null && !single.isBefore(first) && !single.isAfter(last)) return List.of(single);
        return List.of();
    }

    /**
     * What one date of an appointment needs, which is the standing list with that date's own lines
     * folded in.
     *
     * <p>A line written for the date is added; where it names the same thing as a standing line it
     * takes its place, which is how one Dienst a year asks for twenty jackets instead of fourteen
     * without touching the other forty-nine.
     *
     * @param needs every line of the appointment
     * @param date  the date
     * @return the lines that hold for that date
     */
    public static List<EquipmentNeed> needsForDate(List<EquipmentNeed> needs, LocalDate date) {
        var byTarget = new LinkedHashMap<LineTarget, EquipmentNeed>();
        for (var need : needs) {
            if (need.forWholeSeries()) byTarget.put(need.target(), need);
        }
        for (var need : needs) {
            if (date.equals(need.eventDate())) byTarget.put(need.target(), need);
        }
        return List.copyOf(byTarget.values());
    }

    private List<EquipmentClaim> ownClaims(
            int stationId,
            Instant from,
            Instant to,
            @Nullable Integer ignoreNeedId,
            Map<LineTarget, ResolvedTarget> resolved) {
        var needsByEvent = new HashMap<Integer, List<EquipmentNeed>>();
        for (var need : needRepository.findByStation(stationId)) {
            if (ignoreNeedId != null && ignoreNeedId == need.id()) continue;
            needsByEvent
                    .computeIfAbsent(need.eventId(), key -> new ArrayList<>())
                    .add(need);
        }
        if (needsByEvent.isEmpty()) return List.of();

        var calendar = occurrenceCalendar.forStation(stationId);
        var firm = firmCounts(stationId, from, to);
        var claims = new ArrayList<EquipmentClaim>();

        for (var event : eventRepository.findByStation(stationId)) {
            var needs = needsByEvent.get(event.id());
            if (needs == null || event.cancelled()) continue;
            int slack = slackOf(needs);
            for (LocalDate date : occurrencesIn(event, calendar, from, to, slack)) {
                if (calendar.isCancelled(event, date)) continue;
                for (var need : needsForDate(needs, date)) {
                    Instant start = OccurrenceWindows.startOf(event, date, calendar.zone())
                            .minus(need.lead());
                    Instant end = OccurrenceWindows.endOf(event, date, calendar.zone())
                            .plus(need.trail());
                    if (!start.isBefore(to) || !end.isAfter(from)) continue;
                    int handed = firm.getOrDefault(new HandoverKey(need.id(), date), List.of())
                            .size();
                    int loose = Math.max(0, need.quantity() - handed);
                    if (loose > 0) {
                        claims.add(new EquipmentClaim(
                                ClaimOrigin.OWN_NEED,
                                resolvedOrNull(need.target(), resolved),
                                event.name(),
                                event.id(),
                                date,
                                loose,
                                start,
                                end,
                                false,
                                need.id()));
                    }
                    for (var handover :
                            firm.getOrDefault(new HandoverKey(need.id(), date), List.<EquipmentHandover>of())) {
                        claims.add(new EquipmentClaim(
                                ClaimOrigin.OWN_NEED,
                                resolvedOrNull(LineTarget.item(handover.itemId()), resolved),
                                event.name(),
                                event.id(),
                                date,
                                1,
                                handover.claimFrom(),
                                handover.claimTo(),
                                true,
                                need.id()));
                    }
                }
            }
        }
        return claims;
    }

    private Map<HandoverKey, List<EquipmentHandover>> firmCounts(int stationId, Instant from, Instant to) {
        var byKey = new HashMap<HandoverKey, List<EquipmentHandover>>();
        for (var handover : needRepository.findOpenHandovers(stationId, from, to)) {
            byKey.computeIfAbsent(new HandoverKey(handover.needId(), handover.eventDate()), key -> new ArrayList<>())
                    .add(handover);
        }
        return byKey;
    }

    private List<EquipmentClaim> loanClaims(
            int stationId,
            ZoneId zone,
            Instant from,
            Instant to,
            @Nullable Integer ignoreRequestId,
            Map<LineTarget, ResolvedTarget> resolved) {
        LocalDate dayFrom = from.atZone(zone).toLocalDate();
        LocalDate dayTo = to.atZone(zone).toLocalDate();
        var claims = new ArrayList<EquipmentClaim>();
        for (var loan : availabilityRepository.loanClaims(stationId, dayFrom, dayTo, ignoreRequestId)) {
            LineTarget target = loan.assignedItemId() != null
                    ? LineTarget.item(loan.assignedItemId())
                    : targetOf(loan.itemId(), loan.artId(), loan.inventoryId());
            if (target == null) continue;
            claims.add(new EquipmentClaim(
                    ClaimOrigin.LOAN,
                    resolvedOrNull(target, resolved),
                    loan.partnerName(),
                    null,
                    null,
                    loan.assignedItemId() != null ? 1 : loan.quantity(),
                    dayStart(loan.dateFrom(), zone),
                    dayEnd(loan.dateTo(), zone),
                    loan.assignedItemId() != null));
        }
        return claims;
    }

    private List<EquipmentClaim> blockClaims(
            int stationId, ZoneId zone, Instant from, Instant to, Map<LineTarget, ResolvedTarget> resolved) {
        LocalDate dayFrom = from.atZone(zone).toLocalDate();
        LocalDate dayTo = to.atZone(zone).toLocalDate();
        var claims = new ArrayList<EquipmentClaim>();
        for (var block : availabilityRepository.blockClaims(stationId, dayFrom, dayTo)) {
            Instant start = dayStart(block.blockFrom(), zone);
            Instant end = dayEnd(block.blockTo(), zone);
            if (!block.itemIds().isEmpty()) {
                for (int itemId : block.itemIds()) {
                    LineTarget piece = LineTarget.item(itemId);
                    claims.add(blockClaim(
                            ClaimOrigin.BLOCK,
                            resolvedOrNull(piece, resolved),
                            block,
                            availabilityRepository.stockOf(stationId, piece),
                            start,
                            end,
                            true));
                }
                continue;
            }
            LineTarget target = targetOf(null, block.artId(), block.inventoryId());
            int stock = target == null ? 0 : availabilityRepository.stockOf(stationId, target);
            Integer quantity = block.quantity();
            claims.add(blockClaim(
                    quantity == null ? ClaimOrigin.BLOCK : ClaimOrigin.BLOCK_COUNT,
                    target == null ? null : resolvedOrNull(target, resolved),
                    block,
                    quantity == null ? stock : Math.min(quantity, stock),
                    start,
                    end,
                    false));
        }
        return claims;
    }

    /**
     * A block as a claim, naming the appointment the gear is reserved for where it is one's, and the line
     * it answers where it was reserved for one.
     */
    private static EquipmentClaim blockClaim(
            ClaimOrigin origin,
            @Nullable ResolvedTarget target,
            EquipmentAvailabilityRepository.BlockClaim block,
            int quantity,
            Instant from,
            Instant to,
            boolean firm) {
        return new EquipmentClaim(
                origin,
                target,
                block.reason(),
                block.eventId(),
                block.eventDate(),
                quantity,
                from,
                to,
                firm,
                block.needId());
    }

    /**
     * A block takes everything it covers, however much that is, which is what setting a period aside
     * means. Its count therefore follows the question rather than being written down.
     */
    private @Nullable ResolvedTarget resolvedOrNull(LineTarget target, Map<LineTarget, ResolvedTarget> resolved) {
        return resolved.computeIfAbsent(
                target, key -> availabilityRepository.resolve(key).orElse(null));
    }

    private static @Nullable LineTarget targetOf(
            @Nullable Integer itemId, @Nullable Integer artId, @Nullable Integer inventoryId) {
        if (itemId != null) return LineTarget.item(itemId);
        if (artId != null) return LineTarget.art(artId);
        if (inventoryId != null) return LineTarget.inventory(inventoryId);
        return null;
    }

    private static int slackOf(List<EquipmentNeed> needs) {
        int minutes = needs.stream()
                .mapToInt(need -> Math.max(need.leadMinutes(), need.trailMinutes()))
                .max()
                .orElse(0);
        return Math.min(MAX_LEAD_TRAIL_DAYS, minutes / (24 * 60) + 1);
    }

    /**
     * A day-grained window read as the whole day, which is what a day means. That is the one place
     * where the two granularities meet: the blocks and the lending requests are days, and a claim is
     * instants, so a day becomes the day it stands for rather than a moment inside it. The day is the
     * one of the station whose gear it is, midnight to midnight on its clock.
     *
     * @param date the first day
     * @param zone the time zone of the station whose gear it is
     * @return the first moment of it
     */
    public static Instant dayStart(LocalDate date, ZoneId zone) {
        return date.atStartOfDay(zone).toInstant();
    }

    /**
     * The end of a day-grained window: the start of the day after its last day.
     *
     * @param date the last day
     * @param zone the time zone of the station whose gear it is
     * @return the first moment after it
     */
    public static Instant dayEnd(LocalDate date, ZoneId zone) {
        return date.plusDays(1).atStartOfDay(zone).toInstant();
    }

    private record HandoverKey(int needId, LocalDate date) {}

    private static boolean namesOneOf(EquipmentClaim claim, Set<Integer> pieces) {
        var target = claim.target();
        Integer itemId = target == null ? null : target.itemId();
        return itemId != null && pieces.contains(itemId);
    }
}
