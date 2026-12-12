/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.federation.entity.FederationPartner;
import dev.chojo.ember.feature.federation.entity.LendingCart;
import dev.chojo.ember.feature.federation.entity.LendingCartLine;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteKind;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemotePiece;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteProduct;
import dev.chojo.ember.feature.federation.route.RemoteLendingRoutes.RemoteSet;
import dev.chojo.ember.feature.federation.service.FederatedLendingService;
import dev.chojo.ember.feature.federation.service.FederationFanout;
import dev.chojo.ember.feature.federation.service.LendingCatalogService;
import dev.chojo.ember.feature.lending.entity.CartOwner;
import dev.chojo.ember.feature.lending.repository.LendingCartRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository.OfferedLine;
import dev.chojo.ember.feature.lending.service.LoanService.RequestLine;
import dev.chojo.ember.feature.station.repository.StationRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * A station's cart of gear from its partners: what is put in it, whether it is still free, and how it
 * is sent as one request per lending station.
 *
 * <p>The cart names everything in the lending station's own ids and keeps the names it was last shown
 * under, so it can be shown without asking anybody. Whether it is still free is asked of the lending
 * stations each time, one question per product, with the cart's days.
 */
@Singleton
public class LendingCartService {
    private static final Logger log = LoggerFactory.getLogger(LendingCartService.class);

    /** The longest occasion the cart keeps, the length of a request's title. */
    static final int MAX_OCCASION = 200;

    /** The longest note the cart keeps, the length of a long message. */
    static final int MAX_NOTE = 4000;

    /** The longest name kept for a line, enough for any inventory, kind or piece name. */
    static final int MAX_NAME = 200;

    /** The most of one thing a line asks for, far beyond what any station keeps. */
    static final int MAX_QUANTITY = 999;

    private final LendingCartRepository carts;
    private final LendingRepository requests;
    private final LoanService loans;
    private final FederatedLendingService federatedLending;
    private final LendingCatalogService catalog;
    private final StationRepository stationRepository;
    private final FederationFanout fanout;

    @Inject
    public LendingCartService(
            LendingCartRepository carts,
            LendingRepository requests,
            LoanService loans,
            FederatedLendingService federatedLending,
            LendingCatalogService catalog,
            StationRepository stationRepository,
            FederationFanout fanout) {
        this.carts = carts;
        this.requests = requests;
        this.loans = loans;
        this.federatedLending = federatedLending;
        this.catalog = catalog;
        this.stationRepository = stationRepository;
        this.fanout = fanout;
    }

    /** The station's cart, an empty one where nothing was put in it yet. */
    public LendingCart cart(int stationId) {
        return cart(CartOwner.station(stationId));
    }

    /** An owner's list, an empty one where nothing was put in it yet. */
    public LendingCart cart(CartOwner owner) {
        return carts.find(owner).orElseGet(() -> LendingCart.empty(owner.stationId()));
    }

    public List<LendingCartLine> lines(int stationId) {
        return lines(CartOwner.station(stationId));
    }

    public List<LendingCartLine> lines(CartOwner owner) {
        return carts.lines(owner);
    }

    public int countLines(int stationId) {
        return carts.countLines(CartOwner.station(stationId));
    }

    /** What a lending station is called for the station looking at its cart. */
    public String stationName(UUID lendingStationUid, int stationId) {
        return loans.stationName(lendingStationUid, stationId);
    }

    /**
     * Sets the days, the occasion and the note the cart asks with.
     *
     * @throws RefusalResponse when the last day comes before the first, or a text is too long
     */
    public void setDetails(
            int stationId, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo, String occasion, String note) {
        setDetails(CartOwner.station(stationId), dateFrom, dateTo, occasion, note);
    }

    /**
     * Sets the days, the occasion and the note an owner's list asks with.
     *
     * @throws RefusalResponse when the last day comes before the first, or a text is too long
     */
    public void setDetails(
            CartOwner owner, @Nullable LocalDate dateFrom, @Nullable LocalDate dateTo, String occasion, String note) {
        if (dateFrom == null && dateTo != null) dateFrom = dateTo;
        if (dateFrom != null && dateTo != null && dateTo.isBefore(dateFrom)) {
            throw FederationRefusal.LENDING_WINDOW_BACKWARDS.raise();
        }
        String occasionText = Objects.requireNonNullElse(occasion, "").strip();
        String noteText = Objects.requireNonNullElse(note, "").strip();
        if (occasionText.length() > MAX_OCCASION || noteText.length() > MAX_NOTE) {
            throw FederationRefusal.LENDING_CART_TEXT_TOO_LONG.raise();
        }
        carts.setDetails(owner, dateFrom, dateTo, occasionText, noteText);
    }

    /**
     * Puts gear of a partner in the cart.
     *
     * @throws RefusalResponse when the line counts nothing or names a kind and a piece at once, or the
     *                         station does not lend with that partner
     */
    public void add(int stationId, NewCartLine line) {
        requireValid(line);
        if (federatedLending.lendingPartnerOf(stationId, line.lendingStationUid()) == null) {
            throw FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND.raise();
        }
        put(CartOwner.station(stationId), line);
    }

    /**
     * Refuses a line that counts nothing, too much, or names more than one of a kind, a piece and a set.
     *
     * @throws RefusalResponse when the line is not one the list takes
     */
    static void requireValid(NewCartLine line) {
        int targets = (line.artId() == null ? 0 : 1) + (line.itemId() == null ? 0 : 1) + (line.setId() == null ? 0 : 1);
        if (line.lendingStationUid() == null || line.quantity() < 1 || line.quantity() > MAX_QUANTITY || targets > 1) {
            throw FederationRefusal.LENDING_CART_LINE_INVALID.raise();
        }
    }

    /** Writes a checked line into an owner's list, a piece always once and the names cut to length. */
    void put(CartOwner owner, NewCartLine line) {
        carts.addLine(
                owner,
                line.lendingStationUid(),
                line.inventoryId(),
                line.artId(),
                line.itemId(),
                line.setId(),
                line.itemId() == null ? line.quantity() : 1,
                cut(line.inventoryName()),
                cut(line.lineName()),
                pictureKey(line.pictureKey()));
    }

    /**
     * Sets how many of a counted line are wanted.
     *
     * @throws RefusalResponse when the count is below one, or the line is not a counted line of this cart
     */
    public void setQuantity(int stationId, int lineId, int quantity) {
        setQuantity(CartOwner.station(stationId), lineId, quantity);
    }

    /**
     * Sets how many of a counted line of an owner's list are wanted.
     *
     * @throws RefusalResponse when the count is below one, or the line is not a counted line of the list
     */
    public void setQuantity(CartOwner owner, int lineId, int quantity) {
        if (quantity < 1 || quantity > MAX_QUANTITY) throw FederationRefusal.LENDING_CART_LINE_INVALID.raise();
        if (!carts.setQuantity(owner, lineId, quantity)) {
            throw FederationRefusal.LENDING_CART_LINE_NOT_HERE.raise();
        }
    }

    public void remove(int stationId, int lineId) {
        remove(CartOwner.station(stationId), lineId);
    }

    /**
     * Takes a line out of an owner's list.
     *
     * @throws RefusalResponse when the line is not one of the list
     */
    public void remove(CartOwner owner, int lineId) {
        if (!carts.removeLine(owner, lineId)) throw FederationRefusal.LENDING_CART_LINE_NOT_HERE.raise();
    }

    /**
     * Asks the lending stations what of the cart is free on its days, today where none are chosen. The
     * stations are asked side by side, each once about all its products. A station that cannot be
     * reached leaves its lines unknown. A station that no longer lends, or a product it no longer
     * offers, marks its lines as gone.
     *
     * @return one answer per line, in the cart's order
     */
    public List<CartLineCheck> check(int stationId) {
        return check(stationId, cart(stationId), lines(stationId)).lines();
    }

    /**
     * The check of every line together with the products the lending stations answered, which sending
     * needs to turn sets into the lines of their parts.
     *
     * @param lines    one answer per line, in the cart's order
     * @param products the products answered, by lending station and inventory
     */
    private record Checked(List<CartLineCheck> lines, Map<ProductKey, ProductAnswer> products) {}

    private Checked check(int stationId, LendingCart cart, List<LendingCartLine> lines) {
        var byStation = byStation(lines);
        var partners = new ArrayList<FederationPartner>();
        Set<UUID> stoppedLending = new HashSet<>();
        for (UUID lender : byStation.keySet()) {
            var partner = federatedLending.lendingPartnerOf(stationId, lender);
            if (partner == null) stoppedLending.add(lender);
            else partners.add(partner);
        }
        Map<ProductKey, ProductAnswer> answers = new HashMap<>();
        var asked = fanout.fanOut(
                partners,
                partner -> catalog.findProductsOf(
                        stationId,
                        partner.partnerStationId(),
                        inventoryIdsOf(byStation.get(partner.partnerStationId())),
                        cart.dateFrom(),
                        cart.dateTo()));
        for (var answer : asked.answers()) {
            UUID lender = answer.partner().partnerStationId();
            for (var product : productAnswers(lender, byStation.get(lender), answer)) {
                answers.put(product.key(), product);
            }
        }
        var checks = new ArrayList<CartLineCheck>();
        for (var line : lines) {
            if (stoppedLending.contains(line.lendingStationUid())) {
                checks.add(new CartLineCheck(line.id(), 0, CartLineState.GONE));
                continue;
            }
            var answer = answers.get(new ProductKey(line.lendingStationUid(), line.inventoryId()));
            checks.add(
                    answer == null
                            ? new CartLineCheck(line.id(), 0, CartLineState.UNREACHABLE)
                            : checkLine(line, answer.product(), lines));
        }
        return new Checked(checks, answers);
    }

    private static List<Integer> inventoryIdsOf(List<LendingCartLine> lines) {
        return lines.stream().map(LendingCartLine::inventoryId).distinct().toList();
    }

    /**
     * What one lending station's answer says of each product the cart holds of it. A product left out
     * of an answer is not on offer any more, and so is every product of a station whose refusal shows
     * that; a station that could not be asked, or refused for another reason, leaves every product of
     * it unknown.
     */
    private static List<ProductAnswer> productAnswers(
            UUID lender, List<LendingCartLine> lines, FederationFanout.PartnerAnswer<RemoteProduct> answer) {
        Map<Integer, RemoteProduct> offered;
        if (answer.outcome() == FederationFanout.PartnerOutcome.ANSWERED) {
            offered = answer.items().stream()
                    .collect(Collectors.toMap(RemoteProduct::inventoryId, Function.identity(), (a, b) -> a));
        } else if (answer.refusal() != null && GONE.contains(answer.refusal())) {
            offered = Map.of();
        } else {
            return List.of();
        }
        return inventoryIdsOf(lines).stream()
                .map(inventoryId -> new ProductAnswer(new ProductKey(lender, inventoryId), offered.get(inventoryId)))
                .toList();
    }

    /** The refusals by which a lending station shows a product is not on offer any more. */
    private static final Set<Object> GONE =
            Set.of(FederationRefusal.LENDING_PRODUCT_NOT_OFFERED, FederationRefusal.LENDING_PARTNER_DOES_NOT_LEND);

    /**
     * Sends the cart: one request per lending station, each with all its lines, the cart's days and
     * occasion, and the sets it was made of and the note as the first message. A request once opened takes its lines out of the
     * cart even where the note could not follow it; lines of a station that refused or could not be
     * reached stay. One sending at a time: a second one while the first runs is refused. Once nothing
     * is left the cart goes, days and note included.
     *
     * @throws RefusalResponse when the cart is empty, being sent, has no first day, or a line is not
     *                         free in full
     */
    public CheckoutResult checkout(int stationId, int memberId, String memberName) {
        CartOwner owner = CartOwner.station(stationId);
        if (!carts.claimSending(owner)) {
            if (carts.lines(owner).isEmpty()) throw FederationRefusal.LENDING_CART_EMPTY.raise();
            throw FederationRefusal.LENDING_CART_BEING_SENT.raise();
        }
        try {
            var lines = carts.lines(owner);
            if (lines.isEmpty()) throw FederationRefusal.LENDING_CART_EMPTY.raise();
            return send(stationId, memberId, memberName, lines);
        } finally {
            carts.releaseSending(owner);
        }
    }

    private CheckoutResult send(int stationId, int memberId, String memberName, List<LendingCartLine> lines) {
        LendingCart cart = cart(stationId);
        LocalDate dateFrom = cart.dateFrom();
        if (dateFrom == null) throw FederationRefusal.LENDING_FIRST_DAY_MISSING.raise();
        Checked checked = check(stationId, cart, lines);
        if (checked.lines().stream().anyMatch(check -> check.state() != CartLineState.FREE)) {
            throw FederationRefusal.LENDING_CART_NOT_FREE.raise();
        }
        LocalDate dateTo = Objects.requireNonNullElse(cart.dateTo(), dateFrom);
        var sent = new ArrayList<LendingRequest>();
        var failed = new ArrayList<String>();
        var notesMissing = new ArrayList<String>();
        for (var entry : byStation(lines).entrySet()) {
            LendingRequest request;
            try {
                request = federatedLending.createRequest(
                        stationId,
                        entry.getKey(),
                        dateFrom,
                        dateTo,
                        memberId,
                        null,
                        null,
                        cart.occasion(),
                        requestLines(entry.getKey(), entry.getValue(), checked.products()));
            } catch (RuntimeException e) {
                log.info("Cart of station {} could not be sent to {}", stationId, entry.getKey(), e);
                failed.add(loans.stationName(entry.getKey(), stationId));
                continue;
            }
            carts.removeLines(
                    CartOwner.station(stationId),
                    entry.getValue().stream().map(LendingCartLine::id).toList());
            sent.add(request);
            String firstMessage = firstMessage(entry.getKey(), entry.getValue(), checked.products(), cart.note());
            if (firstMessage.isBlank()) continue;
            try {
                loans.sendMessage(request.id(), stationId, memberId, memberName, firstMessage);
            } catch (RuntimeException e) {
                log.warn("The first message of the cart did not reach request {}", request.id(), e);
                notesMissing.add(loans.stationName(entry.getKey(), stationId));
            }
        }
        carts.clearIfEmpty(CartOwner.station(stationId));
        return new CheckoutResult(sent, failed, notesMissing);
    }

    private static Map<UUID, List<LendingCartLine>> byStation(List<LendingCartLine> lines) {
        Map<UUID, List<LendingCartLine>> byStation = new LinkedHashMap<>();
        for (var line : lines)
            byStation
                    .computeIfAbsent(line.lendingStationUid(), uid -> new ArrayList<>())
                    .add(line);
        return byStation;
    }

    /**
     * Puts the lines of an answered request of this station back in the cart, adding to what is there.
     * The days are not copied. A line whose product, kind or piece the lending station no longer offers,
     * or that was written before its ids were kept, is left out and named.
     *
     * @throws RefusalResponse when the request is not this station's or was never answered
     */
    public BorrowAgainResult borrowAgain(int stationId, int requestId) {
        LendingRequest request = requests.findRequestById(requestId)
                .orElseThrow(FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS::raise);
        UUID own = stationRepository.requireUid(stationId);
        if (!own.equals(request.requestingStationUid())) {
            throw FederationRefusal.LENDING_REQUEST_NOT_HERE_OR_NOT_YOURS.raise();
        }
        if (request.status() == LendingStatus.REQUESTED) throw FederationRefusal.LENDING_NOT_BORROWED_AGAIN.raise();

        UUID lender = request.owningStationUid();
        List<OfferedLine> lines = requests.findOfferedLines(requestId);
        Map<Integer, RemoteProduct> products = productsNow(
                stationId,
                lender,
                lines.stream()
                        .map(OfferedLine::inventoryId)
                        .filter(Objects::nonNull)
                        .distinct()
                        .toList());
        int added = 0;
        var skipped = new ArrayList<String>();
        for (OfferedLine line : lines) {
            if (line.inventoryId() == null) {
                skipped.add(line.label());
                continue;
            }
            var product = Optional.ofNullable(products.get(line.inventoryId()));
            var again = product.flatMap(found -> againLine(lender, found, line));
            if (again.isEmpty()) {
                skipped.add(line.label());
                continue;
            }
            add(stationId, again.get());
            added++;
        }
        return new BorrowAgainResult(added, skipped);
    }

    private Map<Integer, RemoteProduct> productsNow(int stationId, UUID lender, List<Integer> inventoryIds) {
        if (inventoryIds.isEmpty()) return Map.of();
        try {
            return catalog.findProductsOf(stationId, lender, inventoryIds, null, null).stream()
                    .collect(Collectors.toMap(RemoteProduct::inventoryId, Function.identity(), (a, b) -> a));
        } catch (RuntimeException e) {
            log.debug("The products of {} are not offered for borrowing again", lender, e);
            return Map.of();
        }
    }

    /**
     * A line of an earlier request as a cart line, where the product still offers its kind or piece.
     */
    static Optional<NewCartLine> againLine(UUID lender, RemoteProduct product, OfferedLine line) {
        Integer itemId = line.itemId();
        if (itemId != null) {
            return product.piece(itemId)
                    .map(piece -> new NewCartLine(
                            lender,
                            product.inventoryId(),
                            null,
                            piece.itemId(),
                            1,
                            product.name(),
                            piece.name(),
                            piece.pictureKey(),
                            null));
        }
        return product.kind(line.artId())
                .map(kind -> new NewCartLine(
                        lender,
                        product.inventoryId(),
                        kind.artId(),
                        null,
                        line.quantity(),
                        product.name(),
                        kind.name(),
                        kind.pictureKey() != null ? kind.pictureKey() : product.pictureKey(),
                        null));
    }

    /**
     * How much of a line is free in a product's answer: a piece is free or not, a count is the free
     * count of its kind, or of the whole inventory for a line without kind.
     */
    static CartLineCheck checkLine(LendingCartLine line, @Nullable RemoteProduct product) {
        return checkLine(line, product, List.of());
    }

    /**
     * How much of a line is free in a product's answer, with the other lines of the cart in view: a
     * count of a kind may take only what the free pieces of the kind chosen one by one in the cart
     * leave, since those are spoken for already.
     *
     * @param line      the line
     * @param product   the product's answer, or {@code null} where it is gone
     * @param cartLines every line of the cart
     */
    static CartLineCheck checkLine(
            LendingCartLine line, @Nullable RemoteProduct product, List<LendingCartLine> cartLines) {
        if (product == null) return new CartLineCheck(line.id(), 0, CartLineState.GONE);
        Integer itemId = line.itemId();
        Integer setId = line.setId();
        Integer free;
        if (setId != null) free = product.set(setId).map(RemoteSet::free).orElse(null);
        else if (itemId != null)
            free = product.piece(itemId).map(piece -> piece.free() ? 1 : 0).orElse(null);
        else
            free = product.kind(line.artId())
                    .map(kind -> Math.max(0, kind.free() - chosenOf(kind, line, cartLines)))
                    .orElse(null);
        if (free == null) return new CartLineCheck(line.id(), 0, CartLineState.GONE);
        return new CartLineCheck(line.id(), free, free >= line.quantity() ? CartLineState.FREE : CartLineState.SHORT);
    }

    /**
     * How many free pieces of a kind the cart holds as pieces of their own, from the same station and
     * inventory as the count line.
     */
    private static int chosenOf(RemoteKind kind, LendingCartLine countLine, List<LendingCartLine> cartLines) {
        var freeListed = kind.listedPieces().stream()
                .filter(RemotePiece::free)
                .map(RemotePiece::itemId)
                .collect(Collectors.toSet());
        if (freeListed.isEmpty()) return 0;
        return (int) cartLines.stream()
                .filter(other -> other.setId() == null)
                .filter(other -> Objects.equals(other.lendingStationUid(), countLine.lendingStationUid()))
                .filter(other -> Objects.equals(other.inventoryId(), countLine.inventoryId()))
                .map(LendingCartLine::itemId)
                .filter(Objects::nonNull)
                .filter(freeListed::contains)
                .count();
    }

    /**
     * The request lines of one lending station's cart lines: a set becomes the lines of its parts, as
     * many as the sets asked for, and lines for the same kind or piece are merged into one, so the
     * lending station counts one number per kind. A piece asked for twice stays one piece.
     */
    static List<RequestLine> requestLines(
            UUID lender, List<LendingCartLine> lines, Map<ProductKey, ProductAnswer> products) {
        var merged = new LinkedHashMap<Target, RequestLine>();
        for (var line : lines) {
            Integer setId = line.setId();
            if (setId == null) {
                add(merged, new RequestLine(line.inventoryId(), line.itemId(), line.artId(), line.quantity(), null));
                continue;
            }
            for (var part : setOf(lender, line, products).map(RemoteSet::parts).orElse(List.of())) {
                long quantity = (long) part.quantity() * line.quantity();
                if (part.quantity() < 1 || quantity > Integer.MAX_VALUE) {
                    throw FederationRefusal.LENDING_CART_LINE_INVALID.raise();
                }
                add(merged, new RequestLine(line.inventoryId(), part.itemId(), part.artId(), (int) quantity, null));
            }
        }
        return List.copyOf(merged.values());
    }

    /** What a request line asks for, by which lines of the same thing are merged. */
    private record Target(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId) {}

    private static void add(Map<Target, RequestLine> merged, RequestLine line) {
        var key = new Target(line.inventoryId(), line.artId(), line.itemId());
        merged.merge(
                key,
                line,
                (had, more) -> new RequestLine(
                        had.inventoryId(),
                        had.itemId(),
                        had.artId(),
                        had.itemId() != null ? 1 : had.quantity() + more.quantity(),
                        null));
    }

    private static Optional<RemoteSet> setOf(
            UUID lender, LendingCartLine line, Map<ProductKey, ProductAnswer> products) {
        Integer setId = line.setId();
        var answer = products.get(new ProductKey(lender, line.inventoryId()));
        RemoteProduct product = answer == null ? null : answer.product();
        if (setId == null || product == null) return Optional.empty();
        return product.set(setId);
    }

    /**
     * The first message of a request: the sets it was made of, such as "2x Zeltpaket", before the note.
     * Empty where the request holds no set and the note is blank.
     */
    static String firstMessage(
            UUID lender, List<LendingCartLine> lines, Map<ProductKey, ProductAnswer> products, String note) {
        String sets = lines.stream()
                .filter(LendingCartLine::isSet)
                .map(line -> line.quantity() + "x "
                        + setOf(lender, line, products).map(RemoteSet::name).orElse(line.lineName()))
                .collect(Collectors.joining(", "));
        if (sets.isEmpty()) return note;
        return note.isBlank() ? sets : sets + "\n\n" + note;
    }

    private static @Nullable String pictureKey(@Nullable String key) {
        return key == null || key.length() > MAX_NAME ? null : key;
    }

    private static String cut(@Nullable String name) {
        String text = Objects.requireNonNullElse(name, "").strip();
        return text.length() > MAX_NAME ? text.substring(0, MAX_NAME) : text;
    }

    record ProductKey(UUID stationUid, int inventoryId) {}

    /** A lending station's answer about one product, {@code null} where it no longer offers it. */
    record ProductAnswer(ProductKey key, @Nullable RemoteProduct product) {}

    /**
     * Something to put in the cart, in the lending station's ids, with the names it was shown under.
     *
     * @param artId  the kind counted, or {@code null} for the whole inventory or a piece
     * @param itemId the single piece, or {@code null} for a count
     * @param setId  the set asked for whole, or {@code null}
     */
    public record NewCartLine(
            UUID lendingStationUid,
            int inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            int quantity,
            @Nullable String inventoryName,
            @Nullable String lineName,
            @Nullable String pictureKey,
            @Nullable Integer setId) {}

    /** How a cart line stands at its lending station. */
    public enum CartLineState {
        /** Free in full on the cart's days. */
        FREE,
        /** Free, but fewer than the line asks for. */
        SHORT,
        /** No longer offered: the product, its kind or the piece is gone. */
        GONE,
        /** The lending station could not be asked. */
        UNREACHABLE
    }

    /**
     * What is free of one cart line.
     *
     * @param lineId the line
     * @param free   how many are free, 0 where the line is gone or could not be asked about
     * @param state  how the line stands
     */
    public record CartLineCheck(int lineId, int free, CartLineState state) {}

    /**
     * What sending the cart did.
     *
     * @param sent         the requests opened, one per lending station
     * @param failed       the lending stations whose lines stayed in the cart, by name
     * @param notesMissing the lending stations whose request was opened but did not get the note
     */
    public record CheckoutResult(List<LendingRequest> sent, List<String> failed, List<String> notesMissing) {}

    /**
     * What borrowing again put in the cart.
     *
     * @param added   how many lines were put in or added to
     * @param skipped the lines left out because they are no longer offered, by name
     */
    public record BorrowAgainResult(int added, List<String> skipped) {}
}
