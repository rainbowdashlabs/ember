/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.ClaimDirection;
import dev.chojo.ember.feature.finance.entity.ClaimState;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceCsvMapping;
import dev.chojo.ember.feature.finance.entity.FinanceCsvPreset;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.FinanceStatementSuggestion;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementClaim;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.entity.StatementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository.FingerprintedEntry;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository.LineLinks;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository.SavedFormat;
import dev.chojo.ember.util.Json;
import dev.chojo.ember.util.Sha256;
import dev.chojo.ember.util.sql.Transactions;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Bank statements read from files a bookkeeper downloaded from the bank: a CAMT.053 statement or a CSV table,
 * read by a bank's known layout or by the columns the bookkeeper names, which are kept per account.
 *
 * <p>Reading a file writes nothing to the books. Its lines wait for review, each with what it most likely is:
 * an open invoice of the account it pays, a booking entered by hand on the same day over the same amount, or a
 * new booking with the category and payee earlier bookings of the same IBAN suggest. Only what the bookkeeper
 * confirms is booked, matched or paid, all of one confirmation at once.
 *
 * <p>A line that was read before for the same account, from this or an earlier file, is left out, so files that
 * overlap are harmless. A line is recognised by its day, amount, purpose and bank reference, and by how often
 * the same came before it in its file, so two equal payments on one day stay two lines.
 *
 * <p>Statements are read and confirmed by the bookkeepers of their account only.
 */
@Singleton
public class FinanceStatementService {
    private static final Logger log = LoggerFactory.getLogger(FinanceStatementService.class);
    /** The largest statement file read. */
    static final int MAX_FILE_BYTES = 5 * 1024 * 1024;
    /** The most lines one file is read with. */
    static final int MAX_LINES = 5000;
    /** The most done statements one page lists. */
    public static final int MAX_PAGE = 50;
    /** How many done statements a page lists where the call names no limit. */
    public static final int DONE_PAGE = 10;

    private static final int BOOKING_PURPOSE_LIMIT = 140;

    private final FinanceStatementRepository statements;
    private final FinanceBookingRepository bookings;
    private final FinanceBookingService bookingService;
    private final StatementSuggestions suggestions;
    private final FinancePartnerClaimService partnerClaims;
    private final FinanceChangeLog changes;
    private final FinanceClaimRepository claims;
    private final FinanceClaimPayments claimPayments;

    @Inject
    public FinanceStatementService(
            FinanceStatementRepository statements,
            FinanceBookingRepository bookings,
            FinanceBookingService bookingService,
            StatementSuggestions suggestions,
            FinancePartnerClaimService partnerClaims,
            FinanceChangeLog changes,
            FinanceClaimRepository claims,
            FinanceClaimPayments claimPayments) {
        this.statements = statements;
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.suggestions = suggestions;
        this.partnerClaims = partnerClaims;
        this.changes = changes;
        this.claims = claims;
        this.claimPayments = claimPayments;
    }

    /**
     * How the CSV statements of an account are read.
     *
     * @param account the account, whose books the caller keeps
     * @return the layout, with neither part set where none was chosen yet
     */
    public FinanceCsvFormat format(ReadableAccount account) {
        requireBooks(account);
        var saved = statements.formatOf(account.account().id()).orElse(null);
        return saved == null ? new FinanceCsvFormat(null, null) : formatOf(saved);
    }

    /**
     * How CSV statements are read: a bank's known layout or the columns named by hand.
     *
     * @param preset  the bank layout, or null
     * @param mapping the named columns, or null
     */
    public record FinanceCsvFormat(
            @Nullable FinanceCsvPreset preset, @Nullable FinanceCsvMapping mapping) {}

    /**
     * The statements of an account still waiting for review.
     *
     * @param account the account, whose books the caller keeps
     * @return the statements, the newest first
     */
    public List<FinanceStatement> open(ReadableAccount account) {
        requireBooks(account);
        return statements.findOpen(account.account().id());
    }

    /**
     * A page of the statements of an account whose lines are all confirmed, the latest done first, for whoever keeps
     * its books.
     *
     * @param account the account, whose books the caller keeps
     * @param limit   how many at most, kept between 1 and {@link #MAX_PAGE}
     * @param offset  how many of the latest to pass over, never below 0
     * @return the statements
     */
    public List<FinanceStatement> done(ReadableAccount account, int limit, int offset) {
        requireBooks(account);
        return statements.findDone(account.account().id(), Math.clamp(limit, 1, MAX_PAGE), Math.max(offset, 0));
    }

    /**
     * Reads a statement file for an account, for whoever keeps its books: a member of the station or the people of a
     * partner station it is shared with as manager. A CSV file is read by the layout given; where none is given, by
     * the one kept for the account, or by the first bank layout whose columns it has. Asked to detect, the kept layout
     * is passed over and the first bank layout that fits is used. A layout given or detected is kept for the account
     * once the file is read by it. An archived account takes no statement.
     *
     * @param actor   who keeps the account's books
     * @param account the account, whose books the actor keeps
     * @param file    the file, read once the actor is known to keep the account's books
     * @param preset  the name of the bank layout to read a CSV file by, or null
     * @param mapping the columns to read a CSV file by as JSON, or null
     * @param detect  whether to find the bank layout afresh instead of using the one kept
     * @return the statement with its lines waiting for review
     */
    public FinanceStatementView upload(
            FinanceActor actor,
            ReadableAccount account,
            Supplier<DocumentIntake.Upload> file,
            @Nullable String preset,
            @Nullable String mapping,
            boolean detect) {
        var kept = requireBooks(account);
        var upload = file.get();
        byte[] data = upload.data();
        if (data.length == 0) throw FinanceRefusal.STATEMENT_FILE_MISSING.raise();
        if (data.length > MAX_FILE_BYTES) throw FinanceRefusal.STATEMENT_FILE_TOO_LARGE.raise();
        if (kept.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        var format = formatGiven(preset, mapping);
        String fileName = upload.fileName();
        var read = read(data, kept, format, detect);
        var lines = fingerprinted(read.entries());
        var known = statements.knownFingerprints(
                kept.id(), lines.stream().map(FingerprintedEntry::fingerprint).toList());
        var fresh = lines.stream()
                .filter(line -> !known.contains(line.fingerprint()))
                .toList();
        var statement = Transactions.call(() -> {
            var keptFormat = read.format();
            if (keptFormat != null) statements.saveFormat(kept.id(), keptFormat);
            return statements.create(
                    kept.stationId(),
                    kept.id(),
                    fileName.length() > 255 ? fileName.substring(0, 255) : fileName,
                    read.fileFormat(),
                    lines.size() - fresh.size(),
                    actor.memberId(),
                    fresh);
        });
        var changedBy = actor.changedBy();
        changes.record(changedBy, statementEntry(statement, ChangeAction.CREATED));
        log.info("Read statement {} with {} lines for finance account {}", statement.id(), fresh.size(), kept.id());
        bookByReference(actor, changedBy, account, statement);
        var current = statements.findById(statement.id()).orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
        return show(actor, account, current);
    }

    /**
     * The statement file of a request, read once it is asked for.
     *
     * @param file the uploaded file, or null where the request carried none
     * @return the file, read when it is taken in
     */
    public static Supplier<DocumentIntake.Upload> requestFile(@Nullable UploadedFile file) {
        return () -> {
            if (file == null) throw FinanceRefusal.STATEMENT_FILE_MISSING.raise();
            if (file.size() > MAX_FILE_BYTES) throw FinanceRefusal.STATEMENT_FILE_TOO_LARGE.raise();
            return new DocumentIntake.Upload(
                    Objects.requireNonNullElse(file.filename(), ""), file.contentType(), bytesOf(file));
        };
    }

    /**
     * A statement with its lines, each open one with what it most likely is, for whoever keeps the books of its
     * account.
     *
     * @param actor     who keeps the account's books
     * @param statement the statement, already checked by {@link FinanceStatementGuards} or known to be on what is
     *                  shared
     * @return the statement
     */
    public FinanceStatementView view(FinanceActor actor, FinanceStatement statement) {
        return show(actor, accountOf(actor, statement), statement);
    }

    private FinanceStatementView show(FinanceActor actor, ReadableAccount account, FinanceStatement statement) {
        requireOf(account, statement);
        var lines = statements.lines(statement.id());
        var open = payableClaims(actor, account);
        var suggested = suggestionsOf(account, statement, lines, open, false);
        var settledBookings = lines.stream()
                .filter(line -> line.outcome() == StatementOutcome.SETTLED)
                .map(FinanceStatementLine::bookingId)
                .filter(Objects::nonNull)
                .toList();
        var paidClaims = claims.paidBy(settledBookings);
        var links = statements.lineLinks(statement.id());
        return new FinanceStatementView(
                statement,
                lines.stream()
                        .map(line -> lineView(line, suggested, paidClaims, links.get(line.id())))
                        .toList(),
                open.stream()
                        .map(claim -> StatementClaim.of(claim, claim.label()))
                        .toList());
    }

    private static FinanceStatementView.FinanceStatementLineView lineView(
            FinanceStatementLine line,
            Map<Integer, FinanceStatementSuggestion> suggested,
            Map<Integer, FinanceClaim> paidClaims,
            @Nullable LineLinks links) {
        Integer bookingId = line.bookingId();
        var claim = line.outcome() == StatementOutcome.SETTLED && bookingId != null ? paidClaims.get(bookingId) : null;
        return new FinanceStatementView.FinanceStatementLineView(
                line,
                line.open() ? suggested.get(line.id()) : null,
                claim == null ? null : claim.id(),
                claim == null ? null : claim.duesEntryId(),
                claim == null ? null : claim.invoiceId(),
                links == null ? null : links.bookingYear(),
                claim == null || links == null ? null : links.duesPlanId());
    }

    private Map<Integer, FinanceStatementSuggestion> suggestionsOf(
            ReadableAccount account,
            FinanceStatement statement,
            List<FinanceStatementLine> lines,
            List<FinanceClaim> open,
            boolean inParts) {
        return suggestions.suggest(account.account().stationId(), statement.accountId(), lines, open, inParts);
    }

    private List<FinanceClaim> payableClaims(FinanceActor actor, ReadableAccount account) {
        return claimPayments.openOn(actor, account);
    }

    /**
     * Books the lines of a statement just read that carry the reference of open dues, as a person confirming them
     * would, and marks them as booked by reference. A line that cannot be booked stays open for review.
     */
    private void bookByReference(
            FinanceActor actor, ChangeActor changedBy, ReadableAccount account, FinanceStatement statement) {
        var lines = statements.lines(statement.id());
        var suggested = suggestionsOf(account, statement, lines, payableClaims(actor, account), true);
        var referenced = lines.stream()
                .filter(FinanceStatementLine::open)
                .filter(line -> {
                    var suggestion = suggested.get(line.id());
                    return suggestion != null && suggestion.byReference();
                })
                .toList();
        if (referenced.isEmpty()) return;
        int booked = 0;
        for (var line : referenced) {
            if (bookOneByReference(actor, changedBy, account, line, Objects.requireNonNull(suggested.get(line.id())))) {
                booked++;
            }
        }
        Transactions.run(() -> statements.completeIfSettled(statement.id()));
        partnerClaims.reportSoon();
        log.info("Booked {} of {} lines of statement {} by their reference", booked, referenced.size(), statement.id());
    }

    /**
     * Books one line by the reference it carries, on its own, so a line refused for its day (a closed year, a day
     * before the account's opening) leaves the others booked. A line some other statement confirmed meanwhile, as a
     * second upload of the same file does, is left alone.
     */
    private boolean bookOneByReference(
            FinanceActor actor,
            ChangeActor changedBy,
            ReadableAccount account,
            FinanceStatementLine line,
            FinanceStatementSuggestion suggestion) {
        try {
            return Transactions.call(() -> {
                bookings.lockAccount(line.accountId());
                if (statements.confirmedElsewhere(line)) return false;
                var decision = FinanceStatementDecision.settle(line.id(), Objects.requireNonNull(suggestion.claimId()));
                apply(actor, changedBy, account, line, decision);
                statements.markByReference(line.id());
                return true;
            });
        } catch (RefusalResponse e) {
            log.info("Left line {} with a reference for review: {}", line.id(), e.getMessage());
            return false;
        } catch (RuntimeException e) {
            log.warn("Could not book line {} by its reference; it waits for review", line.id(), e);
            return false;
        }
    }

    /**
     * Confirms lines of a statement: books them, matches them to bookings already there, pays invoices or dues
     * with them or leaves them out. Dues are paid with the line's amount, so part of them may be paid, never more.
     * All of them are confirmed together or none is.
     *
     * @param actor     who keeps the account's books
     * @param statement the statement, already checked by {@link FinanceStatementGuards} or known to be on what is
     *                  shared
     * @param decisions what becomes of each line
     * @return the statement as it is now
     */
    public FinanceStatementView confirm(
            FinanceActor actor, FinanceStatement statement, List<FinanceStatementDecision> decisions) {
        var changedBy = actor.changedBy();
        if (statement.status() != StatementStatus.OPEN) throw FinanceRefusal.STATEMENT_DONE.raise();
        var account = accountOf(actor, statement);
        requireOf(account, statement);
        requireBooks(account);
        var byLine = new HashMap<Integer, FinanceStatementDecision>();
        var settledClaims = new HashSet<Integer>();
        for (var decision : decisions) {
            requireComplete(decision);
            if (byLine.put(decision.lineId(), decision) != null) throw FinanceRefusal.STATEMENT_LINE_NOT_OPEN.raise();
            Integer claimId = decision.claimId();
            if (decision.action() == StatementAction.SETTLE && claimId != null && !settledClaims.add(claimId)) {
                throw FinanceRefusal.STATEMENT_CLAIM_TWICE.raise();
            }
        }
        Transactions.run(() -> {
            bookings.lockAccount(statement.accountId());
            var lines = new HashMap<Integer, FinanceStatementLine>();
            statements.lines(statement.id()).forEach(line -> lines.put(line.id(), line));
            var ordered = byLine.values().stream()
                    .sorted(Comparator.comparingInt(decision -> position(lines, decision)))
                    .toList();
            for (var decision : ordered) {
                var line = lines.get(decision.lineId());
                if (line == null || !line.open() || statements.confirmedElsewhere(line)) {
                    throw FinanceRefusal.STATEMENT_LINE_NOT_OPEN.raise();
                }
                apply(actor, changedBy, account, line, decision);
            }
            statements.completeIfSettled(statement.id());
            changes.record(changedBy, statementEntry(statement, ChangeAction.CONFIRMED));
        });
        log.info("Confirmed {} lines of statement {}", decisions.size(), statement.id());
        partnerClaims.reportSoon();
        var current = statements.findById(statement.id()).orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
        return show(actor, account, current);
    }

    /**
     * Undoes what a confirmed line of a statement became, so the line waits for review again and a done statement
     * goes back to review. A line that paid a claim takes the payment back through the claim's owner; a line booked
     * as a new booking removes it, which the change log keeps; a line matched to a booking already there lets go of
     * it and the booking stays; a line left out is simply taken back. Each is refused in a closed year. The line
     * stays known, so a later file does not bring it in again.
     *
     * @param actor     who keeps the account's books
     * @param statement the statement, already checked by {@link FinanceStatementGuards} or known to be on what is
     *                  shared
     * @param lineId    the line
     * @return the statement as it is now
     */
    public FinanceStatementView unmatch(FinanceActor actor, FinanceStatement statement, int lineId) {
        var changedBy = actor.changedBy();
        var account = accountOf(actor, statement);
        requireOf(account, statement);
        var kept = requireBooks(account);
        Transactions.run(() -> {
            bookings.lockAccount(statement.accountId());
            var line = statements.lines(statement.id()).stream()
                    .filter(found -> found.id() == lineId)
                    .findFirst()
                    .orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
            var outcome = line.outcome();
            if (outcome == null) throw FinanceRefusal.STATEMENT_LINE_NOT_CONFIRMED.raise();
            Integer bookingId = line.bookingId();
            switch (outcome) {
                case SETTLED -> undoPayment(actor, account, Objects.requireNonNull(bookingId));
                case BOOKED -> {
                    var booking = requireBooking(Objects.requireNonNull(bookingId));
                    bookingService.deleteSingle(kept, booking, changedBy);
                }
                case LINKED -> {
                    var booking = requireBooking(Objects.requireNonNull(bookingId));
                    if (bookings.isLocked(booking.accountId(), booking.year())) {
                        throw FinanceRefusal.YEAR_CLOSED.raise();
                    }
                    statements.clearBooking(line.id());
                }
                case IGNORED -> {
                    bookingService.requireOpenYear(kept, line.bookedOn());
                    statements.reopenIgnored(line.id());
                }
            }
            changes.record(changedBy, lineEntry(statement, line));
        });
        log.info("Undid the match of line {} of statement {}", lineId, statement.id());
        partnerClaims.reportSoon();
        var current = statements.findById(statement.id()).orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
        return show(actor, account, current);
    }

    /** Takes back the payment a line made on a claim, through the claim's owner, which removes its booking. */
    private void undoPayment(FinanceActor actor, ReadableAccount account, int bookingId) {
        var claim = claims.paidBy(List.of(bookingId)).get(bookingId);
        if (claim == null) throw FinanceRefusal.CLAIM_NOT_HERE.raise();
        claimPayments.undo(actor, account, claim, bookingId);
    }

    private FinanceBooking requireBooking(int bookingId) {
        return bookings.findById(bookingId).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
    }

    private static ChangeEntry lineEntry(FinanceStatement statement, FinanceStatementLine line) {
        var before = new LinkedHashMap<String, Object>();
        before.put("bookedOn", line.bookedOn().toString());
        before.put("amountCents", line.amountCents());
        String label = line.counterpartyName().isBlank() ? statement.fileName() : line.counterpartyName();
        return ChangeEntry.of(
                        statement.stationId(), ChangeSubject.STATEMENT_LINE, line.id(), ChangeAction.UNMATCHED, label)
                .on(statement.accountId(), null)
                .fields(before, null);
    }

    /**
     * Throws a statement still under review away, with its lines. Nothing confirmed is touched, because a statement
     * with a confirmed line keeps it as the record that recognises the line later.
     *
     * @param statement the statement, already checked by {@link FinanceStatementGuards}
     * @param changedBy who throws it away, for the change log
     */
    public void discard(FinanceStatement statement, ChangeActor changedBy) {
        if (statement.status() != StatementStatus.OPEN) throw FinanceRefusal.STATEMENT_DONE.raise();
        Transactions.run(() -> {
            bookings.lockAccount(statement.accountId());
            if (statements.lines(statement.id()).stream().anyMatch(line -> !line.open())) {
                throw FinanceRefusal.STATEMENT_PARTLY_CONFIRMED.raise();
            }
            if (!statements.deleteOpen(statement.id())) throw FinanceRefusal.STATEMENT_PARTLY_CONFIRMED.raise();
            changes.record(changedBy, statementEntry(statement, ChangeAction.DELETED));
        });
        log.info("Discarded statement {}", statement.id());
    }

    private static ChangeEntry statementEntry(FinanceStatement statement, ChangeAction action) {
        return ChangeEntry.of(
                        statement.stationId(), ChangeSubject.STATEMENT, statement.id(), action, statement.fileName())
                .on(statement.accountId(), null);
    }

    private void apply(
            FinanceActor actor,
            ChangeActor changedBy,
            ReadableAccount account,
            FinanceStatementLine line,
            FinanceStatementDecision decision) {
        int stationId = account.account().stationId();
        var action = Objects.requireNonNull(decision.action(), "a checked decision names its action");
        switch (action) {
            case IGNORE -> settle(line, StatementOutcome.IGNORED, null);
            case BOOK -> {
                var booking = bookingService.create(account, draftOf(line, decision), changedBy);
                settle(line, StatementOutcome.BOOKED, booking.id());
            }
            case LINK -> {
                int bookingId = Objects.requireNonNull(decision.bookingId(), "a checked link names its booking");
                var booking = bookings.findById(bookingId)
                        .filter(found -> fits(found, line))
                        .orElseThrow(FinanceRefusal.STATEMENT_BOOKING_MISMATCH::raise);
                if (statements.bookingTaken(booking.id())) throw FinanceRefusal.STATEMENT_BOOKING_MISMATCH.raise();
                settle(line, StatementOutcome.LINKED, booking.id());
            }
            case SETTLE -> {
                int claimId = Objects.requireNonNull(decision.claimId(), "a checked payment names its claim");
                var booking = settleClaim(actor, changedBy, account, line, claimId, purposeOf(line, decision));
                settle(line, StatementOutcome.SETTLED, booking.id());
            }
        }
    }

    /**
     * Pays a claim of the line's account with the line, through its owner, so dues and invoices do what they do on
     * a payment by hand. The line goes the claim's way and pays at most what is left of it.
     */
    private FinanceBooking settleClaim(
            FinanceActor actor,
            ChangeActor changedBy,
            ReadableAccount account,
            FinanceStatementLine line,
            int claimId,
            String purpose) {
        var claim = claims.findById(claimId)
                .filter(found -> Objects.equals(found.accountId(), line.accountId()))
                .filter(found -> found.state() == ClaimState.OPEN)
                .orElseThrow(FinanceRefusal.STATEMENT_CLAIM_MISMATCH::raise);
        long signed = claim.direction() == ClaimDirection.PAYABLE ? -line.amountCents() : line.amountCents();
        if (signed <= 0 || signed > claim.openCents()) throw FinanceRefusal.STATEMENT_CLAIM_MISMATCH.raise();
        return claimPayments.pay(actor, account, claim, signed, line.bookedOn(), purpose);
    }

    /** The account of a statement as the actor reaches it whole, which statements are kept for. */
    private static ReadableAccount accountOf(FinanceActor actor, FinanceStatement statement) {
        return actor.account(statement.accountId()).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
    }

    private static void requireOf(ReadableAccount account, FinanceStatement statement) {
        if (statement.accountId() != account.account().id()) throw FinanceRefusal.STATEMENT_NOT_HERE.raise();
    }

    private void settle(FinanceStatementLine line, StatementOutcome outcome, @Nullable Integer bookingId) {
        if (!statements.settle(line.id(), outcome, bookingId)) throw FinanceRefusal.STATEMENT_LINE_NOT_OPEN.raise();
    }

    private static boolean fits(FinanceBooking booking, FinanceStatementLine line) {
        return booking.accountId() == line.accountId() && booking.amountCents() == line.amountCents();
    }

    private static BookingDraft draftOf(FinanceStatementLine line, FinanceStatementDecision decision) {
        String name = decision.counterpartyName() != null ? decision.counterpartyName() : line.counterpartyName();
        return new BookingDraft(
                line.bookedOn(),
                line.amountCents(),
                decision.categoryId(),
                decision.counterpartyId(),
                decision.memberId(),
                name,
                purposeOf(line, decision),
                decision.fundId());
    }

    private static String purposeOf(FinanceStatementLine line, FinanceStatementDecision decision) {
        String chosen = decision.purpose();
        if (chosen != null) return chosen;
        String purpose = line.purpose();
        return purpose.length() > BOOKING_PURPOSE_LIMIT ? purpose.substring(0, BOOKING_PURPOSE_LIMIT) : purpose;
    }

    private static void requireComplete(FinanceStatementDecision decision) {
        StatementAction action = decision.action();
        boolean complete = action != null
                && switch (action) {
                    case BOOK -> decision.categoryId() != null;
                    case LINK -> decision.bookingId() != null;
                    case SETTLE -> decision.claimId() != null;
                    case IGNORE -> true;
                };
        if (!complete) throw FinanceRefusal.STATEMENT_DECISION_INCOMPLETE.raise();
    }

    private static int position(Map<Integer, FinanceStatementLine> lines, FinanceStatementDecision decision) {
        var line = lines.get(decision.lineId());
        return line == null ? Integer.MAX_VALUE : line.position();
    }

    private static FinanceAccount requireBooks(ReadableAccount account) {
        if (!account.access().books()) throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        return account.account();
    }

    private static byte[] bytesOf(UploadedFile file) {
        try (InputStream content = file.content()) {
            byte[] data = content.readNBytes(MAX_FILE_BYTES + 1);
            if (data.length > MAX_FILE_BYTES) throw FinanceRefusal.STATEMENT_FILE_TOO_LARGE.raise();
            return data;
        } catch (IOException e) {
            throw FinanceRefusal.STATEMENT_UNREADABLE.raise();
        }
    }

    /**
     * What a file was read as.
     *
     * @param format the CSV layout to keep for the account, null for a CAMT.053 file
     */
    private record Read(
            StatementFileFormat fileFormat,
            List<StatementEntry> entries,
            @Nullable SavedFormat format) {}

    private Read read(byte[] data, FinanceAccount account, @Nullable FinanceCsvFormat given, boolean detect) {
        String text = StatementTexts.decode(data);
        if (text.stripLeading().startsWith("<")) {
            String iban = StatementTexts.iban(account.iban());
            return new Read(StatementFileFormat.CAMT053, CamtStatementReader.read(data, iban, MAX_LINES), null);
        }
        boolean chosen = given != null && (given.preset() != null || given.mapping() != null);
        FinanceCsvFormat format = chosen || detect
                ? given
                : statements
                        .formatOf(account.id())
                        .map(FinanceStatementService::formatOf)
                        .orElse(null);
        var read = CsvStatementReader.read(
                text, format == null ? null : format.mapping(), format == null ? null : format.preset(), MAX_LINES);
        SavedFormat keep = null;
        if (chosen) {
            var mapping = given.mapping();
            keep = mapping != null
                    ? new SavedFormat(null, Json.MAPPER.writeValueAsString(mapping))
                    : new SavedFormat(Objects.requireNonNull(given.preset()).name(), null);
        } else if (detect) {
            var detected = read.preset();
            if (detected != null) keep = new SavedFormat(detected.name(), null);
        }
        return new Read(StatementFileFormat.CSV, read.entries(), keep);
    }

    private static @Nullable FinanceCsvFormat formatGiven(@Nullable String preset, @Nullable String mapping) {
        try {
            if (mapping != null && !mapping.isBlank()) {
                return new FinanceCsvFormat(null, Json.MAPPER.readValue(mapping, FinanceCsvMapping.class));
            }
            if (preset != null && !preset.isBlank())
                return new FinanceCsvFormat(FinanceCsvPreset.valueOf(preset), null);
        } catch (IllegalArgumentException | JacksonException e) {
            throw FinanceRefusal.STATEMENT_MAPPING_INVALID.raise();
        }
        return null;
    }

    private static FinanceCsvFormat formatOf(SavedFormat saved) {
        FinanceCsvPreset preset = null;
        FinanceCsvMapping mapping = null;
        try {
            String savedPreset = saved.preset();
            String savedMapping = saved.mapping();
            if (savedPreset != null) preset = FinanceCsvPreset.valueOf(savedPreset);
            if (savedMapping != null) mapping = Json.MAPPER.readValue(savedMapping, FinanceCsvMapping.class);
        } catch (IllegalArgumentException | JacksonException e) {
            log.warn("A kept statement layout could not be read and is ignored", e);
            return new FinanceCsvFormat(null, null);
        }
        return new FinanceCsvFormat(preset, mapping);
    }

    /**
     * Gives every line what recognises it in a later file: its day, amount, purpose, bank reference and who paid or
     * was paid, by IBAN or else by name, and how often the same came before it in this file. Two equal payments of
     * different people on one day stay apart that way.
     *
     * @param entries the lines in the order of their file
     * @return the lines with their fingerprints, in the same order
     */
    public static List<FingerprintedEntry> fingerprinted(List<StatementEntry> entries) {
        var seen = new HashMap<String, Integer>();
        var lines = new ArrayList<FingerprintedEntry>();
        for (var entry : entries) {
            String iban = entry.counterpartyIban();
            String party = iban != null
                    ? iban
                    : entry.counterpartyName().strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            String key = entry.bookedOn() + "|" + entry.amountCents() + "|"
                    + entry.purpose().toLowerCase(Locale.ROOT) + "|" + entry.bankReference() + "|" + party;
            int occurrence = seen.merge(key, 1, Integer::sum);
            lines.add(new FingerprintedEntry(entry, Sha256.hex(key + "|" + occurrence)));
        }
        return lines;
    }
}
