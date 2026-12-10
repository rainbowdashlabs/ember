/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.form.service.SubmitterHashService;
import dev.chojo.ember.feature.inventory.entity.Inventory;
import dev.chojo.ember.feature.inventory.entity.InventoryArt;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryArtRepository;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.PendingRental;
import dev.chojo.ember.feature.lending.entity.PriceUnit;
import dev.chojo.ember.feature.lending.entity.RentalField;
import dev.chojo.ember.feature.lending.entity.RentalSettings;
import dev.chojo.ember.feature.lending.entity.RentalTarget;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.GuestLoanService.GuestLine;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Honeypot;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.type.TypeReference;

import java.net.InetAddress;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Requests a guest sends through a station's public rental. A request is checked like the catalog counts (only
 * what the public is offered, never more than one request may ask for, free on every day asked for, inside the
 * days the station takes requests for) and then waits until the guest confirms their mail address with the link
 * mailed to them. Only the confirmation makes it a loan the station sees.
 *
 * <p>A request whose hidden field is filled, or from an address with too many requests waiting at the station,
 * is answered as though it were taken and keeps nothing, so a script learns nothing it could adjust to. A request
 * is confirmed only while the station still rents out: one confirmed after the station closed its rental would
 * reach nobody, so the guest is told the rental is closed instead and nothing is kept.
 */
@Singleton
public class PublicRentalService {
    /** How many requests of one mail address may wait for their confirmation at a station. */
    public static final int MAX_WAITING_PER_MAIL = 3;
    /** How many rows one request may name. */
    public static final int MAX_ROWS = 50;

    private static final Logger log = LoggerFactory.getLogger(PublicRentalService.class);
    private static final TypeReference<List<LoanLine>> LINES = new TypeReference<>() {};

    private final PublicCatalogService catalog;
    private final RentalSettingsService rental;
    private final GuestLoanService guestLoans;
    private final LoanService loans;
    private final LendingGuestRepository guests;
    private final LendingRepository loanRepository;
    private final StationRepository stations;
    private final StationMemberRepository members;
    private final InventoryRepository inventory;
    private final InventoryArtRepository kinds;
    private final SubmitterHashService submitters;
    private final EmailService mail;
    private final Notifier notifier;
    private final RentalOpenness openness;
    private final LendingInvoicingService invoicing;

    @Inject
    public PublicRentalService(
            PublicCatalogService catalog,
            RentalSettingsService rental,
            GuestLoanService guestLoans,
            LoanService loans,
            LendingGuestRepository guests,
            LendingRepository loanRepository,
            StationRepository stations,
            StationMemberRepository members,
            InventoryRepository inventory,
            InventoryArtRepository kinds,
            SubmitterHashService submitters,
            EmailService mail,
            Notifier notifier,
            RentalOpenness openness,
            LendingInvoicingService invoicing) {
        this.catalog = catalog;
        this.rental = rental;
        this.guestLoans = guestLoans;
        this.loans = loans;
        this.guests = guests;
        this.loanRepository = loanRepository;
        this.stations = stations;
        this.members = members;
        this.inventory = inventory;
        this.kinds = kinds;
        this.submitters = submitters;
        this.mail = mail;
        this.notifier = notifier;
        this.openness = openness;
        this.invoicing = invoicing;
    }

    /**
     * Takes a guest's request: checks it, keeps it waiting for the guest's confirmation and mails them the link.
     *
     * @param stationId the station asked
     * @param ask       the request as the guest sent it
     * @param clientIp  the network address it came from, kept only as a hash
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the station cannot send mail, a detail is missing or
     *                                                     too long, the guest did not agree to the terms, the
     *                                                     days lie outside what the station takes, or a row is
     *                                                     not offered, above the maximum or not free
     */
    public void request(int stationId, RentalAsk ask, String clientIp) {
        if (Honeypot.caught(ask.website())) return;
        if (!mail.canStationSend(stationId)) throw FederationRefusal.LENDING_RENTAL_CANNOT_SEND.raise();
        var contact = GuestLoanService.contact(ask.name(), ask.mail(), ask.phone(), ask.occasion());
        if (!Boolean.TRUE.equals(ask.consent())) throw FederationRefusal.LENDING_RENTAL_CONSENT_MISSING.raise();
        RentalSettings settings = rental.settings(stationId);
        var window = requireBookable(stationId, settings, ask.dateFrom(), ask.dateTo());
        var asked = askedRows(ask.lines());
        var rows = catalog.requireFits(stationId, asked, window);
        String answers = rental.checkedAnswers(stationId, ask.answers());
        String billingAddress = LoanChargeService.checkedAddress(ask.billingAddress());
        if (billingAddress == null && invoicing.invoicing(stationId).isPresent()) {
            throw FederationRefusal.LENDING_RENTAL_BILLING_ADDRESS_MISSING.raise();
        }
        var lines = new ArrayList<GuestLine>();
        asked.forEach(
                (target, quantity) -> lines.add(lineOf(target, quantity, Objects.requireNonNull(rows.get(target)))));
        var priced = guestLoans.priced(stationId, lines, window.first(), window.last());
        String token = GuestLoanService.newToken();
        String terms = settings.termsText();
        boolean kept = guests.createPending(
                new PendingRental(
                        0,
                        stationId,
                        contact.name(),
                        contact.mail(),
                        contact.phone(),
                        answers,
                        Json.MAPPER.writeValueAsString(priced.lines()),
                        window.first(),
                        window.last(),
                        contact.occasion(),
                        priced.estimateCents(),
                        Instant.now(),
                        terms == null || terms.isBlank() ? null : Sha256.hex(terms),
                        settings.privacyLink(),
                        submitterHash(clientIp, stationId),
                        Instant.now(),
                        billingAddress),
                Sha256.hex(token),
                MAX_WAITING_PER_MAIL,
                LendingGuestSweeper.UNCONFIRMED_HOURS);
        if (!kept) return;
        Station station = stations.findById(stationId).orElse(null);
        mail.sendLendingGuestEmail(
                stationId,
                contact.mail(),
                contact.name(),
                "confirm",
                station == null ? "" : station.name(),
                GuestLoanService.window(window.first(), window.last(), station),
                guestLoans.manageUrl(token),
                null,
                StationFormat.languageOf(station));
        log.info("A guest asked station {} for a rental, waiting for the confirmation", stationId);
    }

    /**
     * Confirms a guest's request with the link mailed to them: the guest is written down (or found by their
     * address), the request becomes a requested loan with its prices and what the guest agreed to, and the people
     * the station chose are told. Confirming twice leads to the same loan.
     *
     * @param token the token of the link
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to no request, or the request has
     *                                                     waited too long
     */
    public LendingRequest confirm(String token) {
        String hash = Sha256.hex(token);
        var pending = guests.findPending(hash, LendingGuestSweeper.UNCONFIRMED_HOURS);
        if (pending.isEmpty()) return confirmedLoan(hash);
        PendingRental request = pending.get();
        if (!openness.isOpen(request.stationId())) throw FederationRefusal.LENDING_RENTAL_NOT_OPEN.raise();
        List<LoanLine> lines = Json.MAPPER.readValue(request.lines(), LINES);
        Optional<LendingRequest> opened = Transactions.call(() -> {
            if (!guests.deletePending(request.id())) return Optional.empty();
            var guest = guests.saveConfirmed(
                    request.stationId(), request.name(), request.mail(), request.phone(), request.answers());
            var loan = loans.openBorrowerLoan(
                    request.stationId(),
                    new LoanBorrower.Guest(guest.id(), guest.name()),
                    request.dateFrom(),
                    request.dateTo(),
                    request.occasion(),
                    null,
                    lines,
                    request.estimateCents(),
                    false);
            loanRepository.setGuestToken(loan.id(), hash);
            loanRepository.setGuestConsent(loan.id(), request);
            if (request.billingAddress() != null) loanRepository.setBillingAddress(loan.id(), request.billingAddress());
            return Optional.of(loan);
        });
        if (opened.isEmpty()) return confirmedLoan(hash);
        var loan = opened.get();
        notifyStation(request.stationId(), loan, request.name(), lines);
        log.info("A guest confirmed a rental request at station {}, now loan {}", request.stationId(), loan.id());
        return loan;
    }

    /**
     * What a guest reads before asking: the station's rental terms, its privacy notice, its questions and the days
     * it takes requests for.
     *
     * @param stationId the station
     * @return the terms
     */
    public PublicTerms terms(int stationId) {
        RentalSettings settings = rental.settings(stationId);
        var days = catalog.bookableDays(stationId);
        return new PublicTerms(
                settings.termsText(),
                settings.privacyLink(),
                rental.fields(stationId).stream()
                        .map(field -> new PublicQuestion(
                                field.id(), field.name(), field.fieldType(), field.required(), field.config()))
                        .toList(),
                settings.noticeDays(),
                settings.longestDays(),
                settings.horizonMonths(),
                settings.defaultMaxPerRequest(),
                days.first(),
                days.last(),
                invoicing.invoicing(stationId).isPresent());
    }

    /**
     * The price a guest can expect for rows and days, not binding: each row with the public price that applies to
     * it, and the total for the days.
     *
     * @param stationId the station
     * @param from      the first day
     * @param to        the last day, or {@code null} for the first
     * @param lines     the rows and counts, written as {@code art-12:3,item-7:1}
     * @return the prices and the total, {@code null} where nothing has a price
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the days lie outside what the station takes, the rows
     *                                                     cannot be read, a row is not offered to the public or asks
     *                                                     for more than one request may
     */
    public PublicEstimate estimate(
            int stationId, @Nullable LocalDate from, @Nullable LocalDate to, @Nullable String lines) {
        var window = requireBookable(stationId, rental.settings(stationId), from, to);
        var asked = PublicCatalogService.askedLines(lines);
        var rows = catalog.rows(stationId, asked.keySet(), new LendingCatalog.Window(window.first(), window.first()));
        catalog.requireWithinCaps(stationId, asked, rows);
        var guestLines = new ArrayList<GuestLine>();
        asked.forEach((target, quantity) ->
                guestLines.add(lineOf(target, quantity, Objects.requireNonNull(rows.get(target)))));
        var priced = guestLoans.priced(stationId, guestLines, window.first(), window.last());
        var prices = new ArrayList<LinePriceView>();
        int index = 0;
        for (var target : asked.keySet()) {
            var price = priced.lines().get(index++).price();
            prices.add(new LinePriceView(
                    target.toString(),
                    price == null ? null : price.cents(),
                    price == null ? null : price.unit(),
                    price == null ? null : price.note()));
        }
        return new PublicEstimate(prices, priced.estimateCents());
    }

    private LendingRequest confirmedLoan(String hash) {
        return loanRepository
                .findByGuestTokenHash(hash)
                .orElseThrow(FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN::raise);
    }

    /**
     * Tells the people the station chose that a guest asked: the members named in the rental settings who are
     * still members of the station, or the lending managers where none is named or none is left.
     */
    private void notifyStation(int stationId, LendingRequest loan, String guestName, List<LoanLine> lines) {
        var chosen = members.findByIds(rental.settings(stationId).notifyMemberIds()).stream()
                .filter(member -> member.stationId() == stationId)
                .map(StationMember::id)
                .toList();
        var audience = chosen.isEmpty()
                ? StationAudience.holders(stationId, StationPermission.INVENTORY_LENDING_MANAGER)
                : StationAudience.members(chosen);
        notifier.notify(
                audience,
                NotificationType.LENDING_GUEST_REQUEST,
                NotificationData.of(
                        new NotificationParams.LendingGuestRequest(guestName, summary(lines)),
                        NotificationLinks.lendingRequest(loan.id())),
                Delivery.EVERY_TIME);
    }

    /** What a request asks for, as the notice shows it: count and name of each line. */
    private String summary(List<LoanLine> lines) {
        return lines.stream()
                .map(line -> line.quantity() + " × " + nameOf(line))
                .collect(Collectors.joining(", "));
    }

    String nameOf(LoanLine line) {
        Integer itemId = line.itemId();
        Integer artId = line.artId();
        Integer inventoryId = line.inventoryId();
        if (itemId != null)
            return inventory.findItemById(itemId).map(InventoryItem::name).orElse("");
        if (artId != null) return kinds.findById(artId).map(InventoryArt::name).orElse("");
        if (inventoryId != null)
            return inventory.findById(inventoryId).map(Inventory::name).orElse("");
        return "";
    }

    LendingCatalog.Window requireBookable(
            int stationId, RentalSettings settings, @Nullable LocalDate from, @Nullable LocalDate to) {
        if (from == null) throw FederationRefusal.LENDING_FIRST_DAY_MISSING.raise();
        LocalDate last = Objects.requireNonNullElse(to, from);
        var bookable = catalog.bookableDays(stationId);
        if (last.isBefore(from)
                || from.isBefore(bookable.first())
                || last.isAfter(bookable.last())
                || ChronoUnit.DAYS.between(from, last) >= settings.longestDays()) {
            throw FederationRefusal.LENDING_RENTAL_WINDOW_OUTSIDE.raise();
        }
        return new LendingCatalog.Window(from, last);
    }

    static LinkedHashMap<RentalTarget, Integer> askedRows(@Nullable List<RentalLine> lines) {
        var asked = new LinkedHashMap<RentalTarget, Integer>();
        for (var line : Objects.requireNonNullElse(lines, List.<RentalLine>of())) {
            var target = RentalTarget.parse(Objects.requireNonNullElse(line.target(), ""))
                    .filter(found -> found.kind() != RentalTarget.Kind.SET)
                    .orElseThrow(FederationRefusal.LENDING_RENTAL_LINES_INVALID::raise);
            if (line.quantity() < 1) throw FederationRefusal.LENDING_RENTAL_LINES_INVALID.raise();
            asked.merge(target, line.quantity(), Integer::sum);
        }
        if (asked.isEmpty() || asked.size() > MAX_ROWS) throw FederationRefusal.LENDING_RENTAL_LINES_INVALID.raise();
        return asked;
    }

    static GuestLine lineOf(RentalTarget target, int quantity, LendingCatalog.RowDays row) {
        return switch (target.kind()) {
            case INVENTORY -> new GuestLine(row.inventoryId(), null, null, quantity);
            case ART -> new GuestLine(row.inventoryId(), target.id(), null, quantity);
            case ITEM -> new GuestLine(row.inventoryId(), null, target.id(), 1);
            case SET -> throw FederationRefusal.LENDING_RENTAL_LINES_INVALID.raise();
        };
    }

    private @Nullable String submitterHash(String clientIp, int stationId) {
        try {
            return Sha256.hex(submitters.hash(InetAddress.ofLiteral(clientIp), stationId));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /**
     * What a guest reads before asking.
     *
     * @param termsText            the rental terms, empty where the station has none
     * @param privacyLink          the privacy notice, or {@code null} for the instance's
     * @param questions            the station's questions, in their order
     * @param noticeDays           days of notice at least
     * @param longestDays          days one rental lasts at most
     * @param horizonMonths        months ahead a guest may ask
     * @param defaultMaxPerRequest the most of a row one request may ask for where its terms set no maximum
     * @param firstDay             the first day a guest may ask for today
     * @param lastDay              the last day a guest may ask for today
     * @param asksBillingAddress   whether the station invoices its rentals, so the guest gives a billing address
     */
    public record PublicTerms(
            String termsText,
            @Nullable String privacyLink,
            List<PublicQuestion> questions,
            int noticeDays,
            int longestDays,
            int horizonMonths,
            int defaultMaxPerRequest,
            LocalDate firstDay,
            LocalDate lastDay,
            boolean asksBillingAddress) {}

    /**
     * One of the station's questions as a guest answers it.
     *
     * @param id        the question, the key of its answer
     * @param name      the question
     * @param fieldType what kind of answer it takes
     * @param required  whether it has to be answered
     * @param config    its choices and placeholder
     */
    public record PublicQuestion(
            int id, String name, FieldType fieldType, boolean required, RentalField.Config config) {}

    /**
     * The price a guest can expect, not binding.
     *
     * @param lines         each row with the public price that applies to it
     * @param estimateCents the total for the days, or {@code null} where nothing has a price
     */
    public record PublicEstimate(
            List<LinePriceView> lines, @Nullable Integer estimateCents) {}

    /**
     * The public price of one row.
     *
     * @param target     the row as the catalog writes it
     * @param priceCents the price in cents, or {@code null} for none
     * @param priceUnit  what the price is for, or {@code null}
     * @param priceNote  a note shown with the price, or {@code null}
     */
    public record LinePriceView(
            String target,
            @Nullable Integer priceCents,
            @Nullable PriceUnit priceUnit,
            @Nullable String priceNote) {}

    /**
     * A guest's request as the rental page sends it.
     *
     * @param name     the guest's name
     * @param mail     the guest's mail address
     * @param phone    a phone number, or {@code null}
     * @param occasion what the gear is for, or {@code null}
     * @param dateFrom the first day
     * @param dateTo   the last day, or {@code null} for the first
     * @param lines    the rows and how many of each
     * @param answers  the answers to the station's questions, by question
     * @param billingAddress the address the invoice goes to, required while the station invoices its rentals
     * @param consent  whether the guest agreed to the rental terms and the privacy notice
     * @param website  the hidden field people leave empty
     */
    public record RentalAsk(
            @Nullable String name,
            @Nullable String mail,
            @Nullable String phone,
            @Nullable String occasion,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo,
            @Nullable List<RentalLine> lines,
            @Nullable Map<Integer, String> answers,
            @Nullable String billingAddress,
            @Nullable Boolean consent,
            @Nullable String website) {}

    /**
     * One row of a guest's request.
     *
     * @param target   the row as the catalog writes it, such as {@code art-12}; a single piece as {@code item-7}
     * @param quantity how many
     */
    public record RentalLine(@Nullable String target, int quantity) {}
}
