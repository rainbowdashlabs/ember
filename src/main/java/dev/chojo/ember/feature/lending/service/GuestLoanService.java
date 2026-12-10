/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.conf.file.elements.Api;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.inventory.entity.InventoryItem;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import dev.chojo.ember.feature.lending.entity.LendingGuest;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.LendingTermsService.EstimateLine;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.RandomTokens;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Loans to guests: somebody outside the station, known by a name and a mail address, who borrows what the
 * station offers the public. A loan the management enters for a guest is agreed at once, the guest counts as
 * confirmed, and the link to manage the loan is mailed to them. The link is kept only as its hash, so it goes out
 * once.
 */
@Singleton
public class GuestLoanService {
    private static final Logger log = LoggerFactory.getLogger(GuestLoanService.class);
    private static final int TOKEN_BYTES = 32;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final Pattern MAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final LoanService loans;
    private final LendingRepository loanRepository;
    private final LendingGuestRepository guests;
    private final InventoryShareService shares;
    private final LendingTermsService terms;
    private final InventoryRepository inventory;
    private final StationRepository stations;
    private final EmailService mail;
    private final Api api;

    @Inject
    public GuestLoanService(
            LoanService loans,
            LendingRepository loanRepository,
            LendingGuestRepository guests,
            InventoryShareService shares,
            LendingTermsService terms,
            InventoryRepository inventory,
            StationRepository stations,
            EmailService mail,
            Api api) {
        this.loans = loans;
        this.loanRepository = loanRepository;
        this.guests = guests;
        this.shares = shares;
        this.terms = terms;
        this.inventory = inventory;
        this.stations = stations;
        this.mail = mail;
        this.api = api;
    }

    /**
     * Lends to a guest what the station offers the public, as the management agreed it on the phone or at the
     * door: the guest is written down (or found by their address), the loan starts agreed with the pieces set
     * aside, the public prices are copied onto its lines, and the guest is mailed the link to it.
     *
     * @param stationId the lending station
     * @param createdBy the member entering the loan
     * @param ask       the guest, the days and what they borrow
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when a line names gear the station does not offer the
     *                                                     public, or the loan itself is refused
     */
    public LendingRequest lendToGuest(int stationId, @Nullable Integer createdBy, GuestLoanAsk ask) {
        String name = Objects.requireNonNullElse(ask.name(), "").strip();
        String address = Objects.requireNonNullElse(ask.mail(), "").strip();
        if (name.isEmpty() || !MAIL.matcher(address).matches()) {
            throw FederationRefusal.LENDING_GUEST_INCOMPLETE.raise();
        }
        if (tooLong(name, 200) || tooLong(address, 320) || tooLong(ask.phone(), 50) || tooLong(ask.occasion(), 500)) {
            throw FederationRefusal.LENDING_GUEST_TOO_LONG.raise();
        }
        if (ask.dateFrom() == null) throw FederationRefusal.LENDING_FIRST_DAY_MISSING.raise();
        if (!mail.canStationSend(stationId)) throw FederationRefusal.LENDING_GUEST_CANNOT_BE_WRITTEN.raise();
        var lines = Objects.requireNonNullElse(ask.lines(), List.<GuestLine>of());
        requireOfferedPublicly(stationId, lines);
        var resolved = terms.termsFor(stationId, LendingAudience.PUBLIC);
        var loanLines = new ArrayList<LoanLine>();
        var estimate = new ArrayList<EstimateLine>();
        for (var line : lines) {
            Integer artId = kindOf(line);
            var price = resolved.of(line.inventoryId(), artId, line.itemId())
                    .filter(found -> found.priceCents() != null && found.priceUnit() != null)
                    .map(found -> new LinePrice(
                            Objects.requireNonNull(found.priceCents()),
                            Objects.requireNonNull(found.priceUnit()),
                            found.priceNote()))
                    .orElse(null);
            loanLines.add(new LoanLine(line.inventoryId(), line.itemId(), line.artId(), line.quantity(), price));
            estimate.add(new EstimateLine(line.inventoryId(), artId, line.itemId(), line.quantity()));
        }
        LocalDate from = Objects.requireNonNull(ask.dateFrom());
        LocalDate to = Objects.requireNonNullElse(ask.dateTo(), from);
        long cents = LendingTermsService.estimate(resolved, estimate, from, to);
        String token = RandomTokens.urlSafe(TOKEN_BYTES);
        var loan = Transactions.call(() -> {
            LendingGuest guest = guests.saveConfirmed(stationId, name, address, blankToNull(ask.phone()), "[]");
            var opened = loans.openBorrowerLoan(
                    stationId,
                    new LoanBorrower.Guest(guest.id(), guest.name()),
                    from,
                    to,
                    Objects.requireNonNullElse(ask.occasion(), ""),
                    createdBy,
                    loanLines,
                    cents > 0 ? Math.toIntExact(cents) : null,
                    true);
            loanRepository.setGuestToken(opened.id(), Sha256.hex(token));
            return opened;
        });
        var station = stations.findById(stationId).orElse(null);
        mail.sendLendingGuestEmail(
                stationId,
                address,
                name,
                "created",
                station == null ? "" : station.name(),
                window(loan, station),
                manageUrl(token),
                null,
                StationFormat.languageOf(station));
        log.info("Station {} lent to guest on loan {}", stationId, loan.id());
        return loan;
    }

    /**
     * The address a guest manages a loan at.
     *
     * @param token the guest's token
     * @return the address
     */
    public String manageUrl(String token) {
        return api.baseUrl() + "/public/rental/" + token;
    }

    /**
     * The days of a loan as a guest reads them, in the station's language.
     *
     * @param loan    the loan
     * @param station the lending station, or {@code null}
     * @return the days
     */
    public static String window(LendingRequest loan, @Nullable Station station) {
        String first = DAY.format(loan.requestedDateFrom());
        String last = DAY.format(loan.requestedDateTo());
        if (first.equals(last)) return first;
        String joint = "en".equals(StationFormat.languageOf(station)) ? " to " : " bis ";
        return first + joint + last;
    }

    /** The kind a line counts under: its own, or for a piece the piece's kind, so the kind's terms apply. */
    private @Nullable Integer kindOf(GuestLine line) {
        Integer itemId = line.itemId();
        if (line.artId() != null || itemId == null) return line.artId();
        return inventory.findItemById(itemId).map(InventoryItem::artId).orElse(null);
    }

    private void requireOfferedPublicly(int stationId, List<GuestLine> lines) {
        loans.requireOffered(
                stationId,
                shares.policyFor(stationId, LendingAudience.PUBLIC),
                lines.stream()
                        .map(line -> new LoanService.AskedLine(line.inventoryId(), line.itemId(), line.artId()))
                        .toList());
    }

    private static boolean tooLong(@Nullable String text, int limit) {
        return text != null && text.strip().length() > limit;
    }

    private static @Nullable String blankToNull(@Nullable String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }

    /**
     * A loan to a guest as the management enters it.
     *
     * @param name     the guest's name
     * @param mail     the guest's mail address
     * @param phone    a phone number, or {@code null}
     * @param dateFrom the first day
     * @param dateTo   the last day, or {@code null} for the first
     * @param occasion what the gear is for, or {@code null}
     * @param lines    what is lent
     */
    public record GuestLoanAsk(
            @Nullable String name,
            @Nullable String mail,
            @Nullable String phone,
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo,
            @Nullable String occasion,
            @Nullable List<GuestLine> lines) {}

    /**
     * One line of a loan to a guest: a piece, a number of a kind or a number out of an inventory.
     *
     * @param inventoryId the inventory, or {@code null} for a piece
     * @param artId       the kind, or {@code null}
     * @param itemId      the piece, or {@code null}
     * @param quantity    how many
     */
    public record GuestLine(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            int quantity) {}
}
