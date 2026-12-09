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
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCsvMapping;
import dev.chojo.ember.feature.finance.entity.FinanceCsvPreset;
import dev.chojo.ember.feature.finance.entity.FinanceExpectedPayment;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementDecision;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.FinanceStatementSuggestion;
import dev.chojo.ember.feature.finance.entity.FinanceStatementView;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.StatementAction;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.entity.StatementStatus;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository.FingerprintedEntry;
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

    private static final int BOOKING_PURPOSE_LIMIT = 140;

    private final FinanceStatementRepository statements;
    private final FinanceBookingRepository bookings;
    private final FinanceBookingService bookingService;
    private final FinanceInvoiceService invoiceService;
    private final FinanceInvoicePaymentService payments;
    private final StatementSuggestions suggestions;
    private final FinanceDuesRepository dues;
    private final FinanceDuesService duesService;
    private final FinanceExpectedService expected;
    private final FinanceChangeLog changes;

    @Inject
    public FinanceStatementService(
            FinanceStatementRepository statements,
            FinanceBookingRepository bookings,
            FinanceBookingService bookingService,
            FinanceInvoiceService invoiceService,
            FinanceInvoicePaymentService payments,
            StatementSuggestions suggestions,
            FinanceDuesRepository dues,
            FinanceDuesService duesService,
            FinanceExpectedService expected,
            FinanceChangeLog changes) {
        this.statements = statements;
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.invoiceService = invoiceService;
        this.payments = payments;
        this.suggestions = suggestions;
        this.dues = dues;
        this.duesService = duesService;
        this.expected = expected;
        this.changes = changes;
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
        var suggested = suggestionsOf(actor, account, statement, lines);
        var duesBookings = lines.stream()
                .filter(line -> line.outcome() == StatementOutcome.DUES)
                .map(FinanceStatementLine::bookingId)
                .filter(Objects::nonNull)
                .toList();
        var paidEntries = dues.entriesPaidBy(duesBookings);
        var expectedBookings = lines.stream()
                .filter(line -> line.outcome() == StatementOutcome.EXPECTED)
                .map(FinanceStatementLine::bookingId)
                .filter(Objects::nonNull)
                .toList();
        var paidExpected = expected.expectedOfBookings(expectedBookings);
        return new FinanceStatementView(
                statement,
                lines.stream()
                        .map(line -> new FinanceStatementView.FinanceStatementLineView(
                                line,
                                line.open() ? suggested.get(line.id()) : null,
                                line.outcome() == StatementOutcome.DUES && line.bookingId() != null
                                        ? paidEntries.get(line.bookingId())
                                        : null,
                                line.outcome() == StatementOutcome.EXPECTED && line.bookingId() != null
                                        ? paidExpected.get(line.bookingId())
                                        : null))
                        .toList());
    }

    private Map<Integer, FinanceStatementSuggestion> suggestionsOf(
            FinanceActor actor, ReadableAccount account, FinanceStatement statement, List<FinanceStatementLine> lines) {
        int stationId = account.account().stationId();
        return suggestions.suggest(
                stationId,
                statement.accountId(),
                lines,
                payable(actor, account),
                dues.findOpenOn(stationId, List.of(statement.accountId())),
                expected.expectedOn(account).stream()
                        .filter(FinanceExpectedPayment::open)
                        .toList());
    }

    /**
     * Books the lines of a statement just read that carry the reference of open dues, as a person confirming them
     * would, and marks them as booked by reference. A line that cannot be booked stays open for review.
     */
    private void bookByReference(
            FinanceActor actor, ChangeActor changedBy, ReadableAccount account, FinanceStatement statement) {
        var lines = statements.lines(statement.id());
        var suggested = suggestionsOf(actor, account, statement, lines);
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
        expected.reportSoon();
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
                Integer expectedId = suggestion.expectedId();
                var decision = expectedId != null
                        ? FinanceStatementDecision.expected(line.id(), expectedId)
                        : FinanceStatementDecision.dues(line.id(), Objects.requireNonNull(suggestion.duesEntryId()));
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
        for (var decision : decisions) {
            requireComplete(decision);
            if (byLine.put(decision.lineId(), decision) != null) throw FinanceRefusal.STATEMENT_LINE_NOT_OPEN.raise();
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
        expected.reportSoon();
        var current = statements.findById(statement.id()).orElseThrow(FinanceRefusal.STATEMENT_NOT_HERE::raise);
        return show(actor, account, current);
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
            case PAY -> {
                int invoiceId = Objects.requireNonNull(decision.invoiceId(), "a checked payment names its invoice");
                var view = invoiceOf(actor, account, invoiceId);
                var invoice = view.invoice();
                Long amount = invoice.amountCents();
                long expected =
                        amount == null ? 0 : invoice.direction() == InvoiceDirection.INCOMING ? -amount : amount;
                if (invoice.status() != InvoiceStatus.OPEN
                        || !Integer.valueOf(line.accountId()).equals(invoice.accountId())
                        || expected != line.amountCents()) {
                    throw FinanceRefusal.STATEMENT_INVOICE_MISMATCH.raise();
                }
                var booking = payments.payOn(
                        account,
                        view,
                        line.bookedOn(),
                        Math.abs(line.amountCents()),
                        purposeOf(line, decision),
                        changedBy);
                settle(line, StatementOutcome.PAID, booking.id());
            }
            case DUES -> {
                int entryId = Objects.requireNonNull(decision.duesEntryId(), "a checked dues payment names its entry");
                var entry = dues.findEntry(stationId, entryId)
                        .filter(found -> Objects.equals(found.accountId(), line.accountId()))
                        .orElseThrow(FinanceRefusal.STATEMENT_DUES_MISMATCH::raise);
                if (line.amountCents() <= 0) throw FinanceRefusal.STATEMENT_DUES_MISMATCH.raise();
                var booking = duesService.payOn(
                        account, entry, line.bookedOn(), line.amountCents(), purposeOf(line, decision), changedBy);
                settle(line, StatementOutcome.DUES, booking.id());
            }
            case EXPECTED -> {
                int expectedId = Objects.requireNonNull(decision.expectedId(), "a checked payment names what it pays");
                if (line.amountCents() <= 0) throw FinanceRefusal.STATEMENT_DUES_MISMATCH.raise();
                var payment = expected.requireOn(account, expectedId);
                var booking = expected.payOn(
                        account, payment, line.bookedOn(), line.amountCents(), purposeOf(line, decision), changedBy);
                settle(line, StatementOutcome.EXPECTED, booking.id());
            }
        }
    }

    private List<FinanceInvoice> payable(FinanceActor actor, ReadableAccount account) {
        if (!actor.partner()) return invoiceService.payable(actor);
        return invoiceService.openOn(
                account.account().stationId(), account.account().id());
    }

    private InvoiceView invoiceOf(FinanceActor actor, ReadableAccount account, int invoiceId) {
        if (!actor.partner()) {
            return invoiceService.findReadable(actor, invoiceId).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
        }
        return invoiceService.requireOn(
                account.account().stationId(), account.account().id(), invoiceId, true);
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
                    case PAY -> decision.invoiceId() != null;
                    case DUES -> decision.duesEntryId() != null;
                    case EXPECTED -> decision.expectedId() != null;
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
