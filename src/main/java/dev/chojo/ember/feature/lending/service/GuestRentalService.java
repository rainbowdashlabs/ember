/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.inventory.entity.InventoryAttachment;
import dev.chojo.ember.feature.lending.entity.BorrowerDeposit;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import dev.chojo.ember.feature.lending.entity.DocumentFile;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.PendingRental;
import dev.chojo.ember.feature.lending.entity.PriceCover;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.feature.lending.repository.LendingGuestRepository;
import dev.chojo.ember.feature.lending.repository.LendingRepository;
import dev.chojo.ember.feature.lending.service.GuestLoanService.GuestLine;
import dev.chojo.ember.feature.lending.service.PublicRentalService.RentalLine;
import dev.chojo.ember.feature.media.service.MediaLibraryService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.type.TypeReference;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * What a guest does with the link mailed to them: read their request or loan, change it while nobody answered it,
 * withdraw it before the gear is handed out, write to the station, read the documents while the gear is with them
 * and have their data deleted once nothing of theirs runs any more.
 *
 * <p>The link is the guest's only key. Every call reads only the one request or loan its hash belongs to, and an
 * unknown link is refused after the same lookups as a known one. The guest sees the station, never its people: a
 * message of the station carries no member's name or id.
 *
 * <p>A change is checked like a new request: the days the station takes, the maximum per request, only what the
 * public is offered, and free on every day. A loan that is only asked for claims nothing yet, so the check sees the
 * stock a new request would.
 *
 * <p>Deleting the guest's data forgets what identifies them and what they wrote: the guest with their answers, their
 * other waiting requests, their own messages, the occasion, the billing address and the link. A loan keeps only the
 * guest's name and what they agreed to, as the station's record of the loan.
 */
@Singleton
public class GuestRentalService {
    /** The longest message a guest may write. */
    public static final int MAX_MESSAGE = 2_000;

    private static final Logger log = LoggerFactory.getLogger(GuestRentalService.class);
    private static final TypeReference<List<LoanLine>> LINES = new TypeReference<>() {};

    private final PublicRentalService requests;
    private final PublicCatalogService catalog;
    private final GuestLoanService guestLoans;
    private final LoanService loans;
    private final LoanDocuments documents;
    private final LendingGuestRepository guests;
    private final LendingRepository loanRepository;
    private final StationRepository stations;
    private final RentalSettingsService rental;
    private final MediaLibraryService media;
    private final LendingDeposits deposits;

    @Inject
    public GuestRentalService(
            PublicRentalService requests,
            PublicCatalogService catalog,
            GuestLoanService guestLoans,
            LoanService loans,
            LoanDocuments documents,
            LendingGuestRepository guests,
            LendingRepository loanRepository,
            StationRepository stations,
            RentalSettingsService rental,
            MediaLibraryService media,
            LendingDeposits deposits) {
        this.requests = requests;
        this.catalog = catalog;
        this.guestLoans = guestLoans;
        this.loans = loans;
        this.documents = documents;
        this.guests = guests;
        this.loanRepository = loanRepository;
        this.stations = stations;
        this.rental = rental;
        this.media = media;
        this.deposits = deposits;
    }

    /**
     * The request or loan a link belongs to, as its guest reads it. Reading changes nothing, so a link scanner that
     * opens the page confirms nothing.
     *
     * @param token the token of the link
     * @return the request or loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to nothing
     */
    public GuestRentalView view(String token) {
        var held = resolve(token);
        if (held instanceof Held.Waiting waiting) {
            PendingRental pending = waiting.pending();
            Station station = stations.findById(pending.stationId()).orElse(null);
            var lines =
                    Objects.requireNonNullElse(Json.MAPPER.readValue(pending.lines(), LINES), List.<LoanLine>of())
                            .stream()
                            .map(line -> waitingLine(line, pending.dateFrom(), pending.dateTo()))
                            .toList();
            return new GuestRentalView(
                    GuestRentalState.WAITING,
                    station == null ? "" : station.uid().toString(),
                    station == null ? null : station.publicSlug(),
                    station == null ? "" : station.name(),
                    pending.name(),
                    pending.dateFrom(),
                    pending.dateTo(),
                    pending.occasion(),
                    pending.billingAddress(),
                    lines,
                    pending.estimateCents(),
                    true,
                    false,
                    true,
                    false,
                    true,
                    BorrowerDeposit.asked(deposits.depositOf(
                            pending.stationId(),
                            BorrowerKind.GUEST,
                            Objects.requireNonNullElse(
                                    Json.MAPPER.readValue(pending.lines(), LINES), List.<LoanLine>of()))));
        }
        LendingRequest loan = ((Held.Loan) held).loan();
        Station station = stations.findByUid(loan.owningStationUid()).orElse(null);
        var prices = loanRepository.findLinePrices(loan.id());
        var lines = loanRepository.findItemsByRequest(loan.id()).stream()
                .map(line -> {
                    var price = prices.get(line.id());
                    return new GuestRentalLine(
                            targetOf(line.inventoryId(), line.artId(), line.itemId()),
                            loans.lineLabel(line),
                            line.quantity(),
                            price,
                            LendingTermsService.coverOf(price, loan.requestedDateFrom(), loan.requestedDateTo()));
                })
                .toList();
        LendingStatus status = loan.status();
        return new GuestRentalView(
                GuestRentalState.valueOf(status.name()),
                station == null ? "" : station.uid().toString(),
                station == null ? null : station.publicSlug(),
                station == null ? "" : station.name(),
                Objects.requireNonNullElse(loan.borrowerName(), ""),
                loan.requestedDateFrom(),
                loan.requestedDateTo(),
                Objects.requireNonNullElse(loan.occasion(), ""),
                loanRepository.billingAddress(loan.id()).orElse(null),
                lines,
                loan.estimateCents(),
                false,
                status == LendingStatus.REQUESTED,
                status == LendingStatus.REQUESTED || status == LendingStatus.APPROVED,
                status == LendingStatus.LENT,
                loan.borrowerGuestId() != null
                        && !guests.hasRunningLoan(Objects.requireNonNull(loan.borrowerGuestId())),
                BorrowerDeposit.of(deposits.of(loan.id()).orElse(null)));
    }

    /**
     * Rewrites the days and the lines of a loan while the station has not answered it, with the prices of now; the
     * station reads that the guest changed it.
     *
     * @param token  the token of the link
     * @param change the new days and lines
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to no loan, the loan was answered
     *                                                     already, the days lie outside what the station takes, or a
     *                                                     row is not offered or above the maximum
     */
    public void change(String token, GuestChange change) {
        var loan = requireLoan(token);
        if (loan.status() != LendingStatus.REQUESTED) throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
        int stationId = stationOf(loan);
        var window = requests.requireBookable(stationId, change.dateFrom(), change.dateTo());
        var asked = PublicRentalService.askedRows(change.lines());
        var rows = catalog.requireFits(stationId, asked, window);
        var lines = new ArrayList<GuestLine>();
        asked.forEach((target, quantity) ->
                lines.add(PublicRentalService.lineOf(target, quantity, Objects.requireNonNull(rows.get(target)))));
        var priced = guestLoans.priced(stationId, lines, window.first(), window.last());
        Transactions.run(() -> {
            if (!loanRepository.replaceRequestedLines(
                    loan.id(), window.first(), window.last(), priced.estimateCents(), priced.lines())) {
                throw FederationRefusal.LENDING_STEP_NOT_ALLOWED.raise();
            }
            deposits.fix(loan.id(), stationId, BorrowerKind.GUEST, priced.lines());
        });
        loans.sendBorrowerMessage(loan.id(), null, "Anfrage geändert");
        log.info("A guest changed rental request {}", loan.id());
    }

    /**
     * Withdraws a request or a loan before the gear is handed out. A request not yet confirmed is dropped; a loan
     * moves to declined, which frees the pieces set aside and tells the station.
     *
     * @param token the token of the link
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to nothing, or the gear is handed
     *                                                     out already
     */
    public void withdraw(String token) {
        var held = resolve(token);
        if (held instanceof Held.Waiting waiting) {
            guests.deletePending(waiting.pending().id());
            return;
        }
        loans.withdrawByGuest(((Held.Loan) held).loan().id());
    }

    /**
     * The messages on the guest's loan, oldest first, each only with whether the guest or the station wrote it.
     *
     * @param token the token of the link
     * @return the messages, none while the request waits for its confirmation
     */
    public List<GuestMessage> messages(String token) {
        var held = resolve(token);
        if (!(held instanceof Held.Loan found)) return List.of();
        return loans.loanMessages(found.loan().id()).stream()
                .map(message -> new GuestMessage(
                        message.senderKind() == SenderKind.GUEST,
                        message.message(),
                        message.isSystem(),
                        message.createdAt()))
                .toList();
    }

    /**
     * Writes a message to the station on the guest's loan.
     *
     * @param token   the token of the link
     * @param message the text
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to no loan, or the text is empty or
     *                                                     too long
     */
    public void sendMessage(String token, @Nullable String message) {
        var loan = requireLoan(token);
        String text = Objects.requireNonNullElse(message, "").strip();
        if (text.isEmpty()) throw FederationRefusal.LENDING_MESSAGE_NEEDS_TEXT.raise();
        if (text.length() > MAX_MESSAGE) throw FederationRefusal.LENDING_GUEST_TOO_LONG.raise();
        loans.sendBorrowerMessage(loan.id(), null, text);
    }

    /**
     * The documents the guest reads on their loan: those of its kinds and pieces while the gear is with them.
     *
     * @param token the token of the link
     * @return the documents, none before the gear is handed out or after it is back
     */
    public List<InventoryAttachment> documents(String token) {
        var held = resolve(token);
        if (!(held instanceof Held.Loan found)) return List.of();
        return documents.forLoan(found.loan().id());
    }

    /**
     * One of those documents with its file.
     *
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to no loan, or the document is none
     *                                                     the guest reads now
     */
    public DocumentFile document(String token, int attachmentId) {
        var loan = requireLoan(token);
        var document = documents
                .documentOf(loan.id(), attachmentId)
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        var file = media.read(stationOf(loan), document.contentHash())
                .orElseThrow(FederationRefusal.LENDING_DOCUMENT_NOT_OFFERED::raise);
        return new DocumentFile(file, document.fileName());
    }

    /**
     * Deletes the guest's data at once, the way the retention would later: a waiting request is dropped; a guest
     * with no loan running is deleted with their answers, and their loans keep only the name.
     *
     * @param token the token of the link
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to nothing, or a loan of the guest
     *                                                     still runs
     */
    public void deleteData(String token) {
        var held = resolve(token);
        if (held instanceof Held.Waiting waiting) {
            guests.deletePending(waiting.pending().id());
            return;
        }
        Integer guestId = ((Held.Loan) held).loan().borrowerGuestId();
        if (guestId == null || !guests.deleteNow(guestId)) throw FederationRefusal.LENDING_GUEST_DATA_IN_USE.raise();
        log.info("A guest had their data deleted");
    }

    private GuestRentalLine waitingLine(LoanLine line, LocalDate from, LocalDate to) {
        var price = LinePrice.orNull(line.price());
        return new GuestRentalLine(
                targetOf(line.inventoryId(), line.artId(), line.itemId()),
                requests.nameOf(line),
                line.quantity(),
                price,
                LendingTermsService.coverOf(price, from, to));
    }

    /**
     * The confirmed loan a link belongs to.
     *
     * @param token the token of the link
     * @return the loan
     * @throws dev.chojo.ember.api.refusal.RefusalResponse when the link belongs to nothing, or to a request still
     *                                                     waiting for its confirmation
     */
    public LendingRequest loanOf(String token) {
        return requireLoan(token);
    }

    private LendingRequest requireLoan(String token) {
        if (!(resolve(token) instanceof Held.Loan found)) {
            throw FederationRefusal.LENDING_RENTAL_NOT_CONFIRMED.raise();
        }
        return found.loan();
    }

    private Held resolve(String token) {
        String hash = Sha256.hex(token);
        var pending = guests.findPending(hash, LendingGuestSweeper.UNCONFIRMED_HOURS);
        var loan =
                loanRepository.findByGuestTokenHash(hash).filter(found -> found.borrowerKind() == BorrowerKind.GUEST);
        if (loan.isPresent()) return new Held.Loan(loan.get());
        if (pending.isPresent()) return new Held.Waiting(pending.get());
        throw FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN.raise();
    }

    private int stationOf(LendingRequest loan) {
        return stations.findByUid(loan.owningStationUid())
                .map(Station::id)
                .orElseThrow(FederationRefusal.LENDING_RENTAL_LINK_UNKNOWN::raise);
    }

    private static String targetOf(@Nullable Integer inventoryId, @Nullable Integer artId, @Nullable Integer itemId) {
        if (itemId != null) return "item-" + itemId;
        if (artId != null) return "art-" + artId;
        return "inventory-" + inventoryId;
    }

    /** What a link belongs to: a request waiting for its confirmation, or a loan. */
    private sealed interface Held {
        record Waiting(PendingRental pending) implements Held {}

        record Loan(LendingRequest loan) implements Held {}
    }

    /** Where a guest's request or loan stands. */
    public enum GuestRentalState {
        /** Sent, waiting for the guest to confirm it. */
        WAITING,
        /** Confirmed, waiting for the station's answer. */
        REQUESTED,
        /** Agreed by the station, the pieces set aside. */
        APPROVED,
        /** Declined by the station, or withdrawn. */
        DECLINED,
        /** Handed out. */
        LENT,
        /** Back with the station. */
        RETURNED,
        /** Closed by the station. */
        CLOSED
    }

    /**
     * A guest's request or loan as the guest reads it.
     *
     * @param state          where it stands
     * @param stationUid     the station's uid
     * @param stationSlug    the station's public address name, or {@code null}
     * @param stationName    the station's name
     * @param guestName      the name the guest gave
     * @param dateFrom       the first day
     * @param dateTo         the last day
     * @param occasion       what the gear is for
     * @param billingAddress the address the invoice goes to, or {@code null}
     * @param lines          what is asked for
     * @param estimateCents  the price expected, or {@code null}
     * @param canConfirm     whether it waits for the guest's confirmation
     * @param canChange      whether the guest may still change days and lines
     * @param canWithdraw    whether the guest may still withdraw it
     * @param hasDocuments   whether the gear is with the guest, so its documents can be read
     * @param canDeleteData  whether nothing of the guest runs any more, so their data can be deleted
     * @param deposit        the deposit it asks and what became of it, or {@code null} where it asks none
     */
    public record GuestRentalView(
            GuestRentalState state,
            String stationUid,
            @Nullable String stationSlug,
            String stationName,
            String guestName,
            LocalDate dateFrom,
            LocalDate dateTo,
            String occasion,
            @Nullable String billingAddress,
            List<GuestRentalLine> lines,
            @Nullable Integer estimateCents,
            boolean canConfirm,
            boolean canChange,
            boolean canWithdraw,
            boolean hasDocuments,
            boolean canDeleteData,
            @Nullable BorrowerDeposit deposit) {}

    /**
     * One line of a guest's request or loan.
     *
     * @param target   the row as the catalog writes it
     * @param name     what it is
     * @param quantity how many
     * @param price    the prices copied onto it with their note, or {@code null} for none
     * @param cover    the cheapest cover of its days for one piece, or {@code null} without a price
     */
    public record GuestRentalLine(
            String target,
            String name,
            int quantity,
            @Nullable LinePrice price,
            @Nullable PriceCover cover) {}

    /**
     * One message on a guest's loan, as the guest reads it: who wrote it is the guest or the station, never a
     * person of the station.
     *
     * @param fromGuest whether the guest wrote it
     * @param text      the text
     * @param system    whether it records a step rather than something somebody wrote
     * @param createdAt when it was written
     */
    public record GuestMessage(boolean fromGuest, String text, boolean system, Instant createdAt) {}

    /**
     * New days and lines for a request.
     *
     * @param dateFrom the first day
     * @param dateTo   the last day, or {@code null} for the first
     * @param lines    the rows and how many of each
     */
    public record GuestChange(
            @Nullable LocalDate dateFrom,
            @Nullable LocalDate dateTo,
            @Nullable List<RentalLine> lines) {}
}
