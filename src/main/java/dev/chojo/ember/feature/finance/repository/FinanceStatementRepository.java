/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceStatement;
import dev.chojo.ember.feature.finance.entity.FinanceStatementLine;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/** Stores the bank statements read for a station's accounts, their lines, and how each account's CSV files read. */
@Singleton
public class FinanceStatementRepository {
    private static final String STATEMENT_COLUMNS = """
            id, station_id, account_id, file_name, format, status, known_lines, created_by, created_at, completed_at""";
    private static final String LINE_COLUMNS = """
            id, statement_id, account_id, position, booked_on, amount_cents, purpose, counterparty_name,
            counterparty_iban, bank_reference, fingerprint, outcome, booking_id, by_reference""";
    private static final String BOOKING_COLUMNS = """
            b.id, b.station_id, b.account_id, b.fund_id, b.year, b.number, b.booked_on, b.amount_cents, b.category_id,
            b.counterparty_id, b.member_id, b.counterparty_name, b.purpose, b.transfer_id, b.created_by, b.created_at,
            b.updated_at""";

    /**
     * How an account's CSV statements were last read.
     *
     * @param preset  the bank layout, or null when the columns were named
     * @param mapping the named columns as JSON, or null for a bank layout
     */
    public record SavedFormat(
            @Nullable String preset, @Nullable String mapping) {}

    /**
     * How an account's CSV statements were last read.
     *
     * @param accountId the account
     * @return the layout, empty when none was chosen yet
     */
    public Optional<SavedFormat> formatOf(int accountId) {
        return query("SELECT preset, mapping FROM finance_statement_format WHERE account_id = :account_id;")
                .single(call().bind("account_id", accountId))
                .map(row -> new SavedFormat(row.getString("preset"), row.getString("mapping")))
                .first();
    }

    /**
     * Keeps how an account's CSV statements read, replacing what was kept before.
     *
     * @param accountId the account
     * @param format    the layout
     */
    public void saveFormat(int accountId, SavedFormat format) {
        query("""
                INSERT INTO finance_statement_format(account_id, preset, mapping)
                VALUES (:account_id, :preset, :mapping)
                ON CONFLICT (account_id) DO UPDATE
                    SET preset = excluded.preset, mapping = excluded.mapping, updated_at = now();""")
                .single(call().bind("account_id", accountId)
                        .bind("preset", format.preset())
                        .bind("mapping", format.mapping()))
                .insert();
    }

    /**
     * Stores a statement with its lines.
     *
     * @param stationId  the station
     * @param accountId  the account it is read for
     * @param fileName   the name the file was uploaded under
     * @param format     the kind of file
     * @param knownLines how many lines were left out because they were imported before
     * @param createdBy  the member who uploaded it, or null for the people of a partner station
     * @param lines      the lines with their fingerprints, in the order of the file
     * @return the stored statement, done at once when it holds no line
     */
    public FinanceStatement create(
            int stationId,
            int accountId,
            String fileName,
            StatementFileFormat format,
            int knownLines,
            @Nullable Integer createdBy,
            List<FingerprintedEntry> lines) {
        var statement = SqlSupport.insertReturning(
                """
                INSERT INTO finance_statement(station_id, account_id, file_name, format, known_lines, created_by,
                                              status, completed_at)
                VALUES (:station_id, :account_id, :file_name, :format, :known_lines, :created_by,
                        CASE WHEN :empty THEN 'DONE' ELSE 'OPEN' END, CASE WHEN :empty THEN now() END)
                RETURNING %s;""",
                call().bind("station_id", stationId)
                        .bind("account_id", accountId)
                        .bind("file_name", fileName)
                        .bind("format", format)
                        .bind("known_lines", knownLines)
                        .bind("created_by", createdBy)
                        .bind("empty", lines.isEmpty()),
                FinanceStatement.map(),
                STATEMENT_COLUMNS);
        if (!lines.isEmpty()) insertLines(statement.id(), accountId, lines);
        return statement;
    }

    private void insertLines(int statementId, int accountId, List<FingerprintedEntry> lines) {
        var entries = lines.stream().map(FingerprintedEntry::entry).toList();
        query("""
                INSERT INTO finance_statement_line(statement_id, account_id, position, booked_on, amount_cents,
                                                   purpose, counterparty_name, counterparty_iban, bank_reference,
                                                   fingerprint)
                SELECT :statement_id, :account_id, l.ord - 1, l.booked_on::DATE, l.amount_cents, l.purpose,
                       l.counterparty_name, NULLIF(l.counterparty_iban, ''), l.bank_reference, l.fingerprint
                FROM unnest(:booked_on::TEXT[], :amount_cents::BIGINT[], :purpose::TEXT[], :counterparty_name::TEXT[],
                            :counterparty_iban::TEXT[], :bank_reference::TEXT[], :fingerprint::TEXT[])
                         WITH ORDINALITY AS l(booked_on, amount_cents, purpose, counterparty_name, counterparty_iban,
                                              bank_reference, fingerprint, ord);""")
                .single(call().bind("statement_id", statementId)
                        .bind("account_id", accountId)
                        .bind(
                                "booked_on",
                                entries.stream()
                                        .map(entry -> entry.bookedOn().toString())
                                        .toList(),
                                PostgreSqlTypes.TEXT)
                        .bind(
                                "amount_cents",
                                entries.stream()
                                        .map(StatementEntry::amountCents)
                                        .toList(),
                                PostgreSqlTypes.BIGINT)
                        .bind(
                                "purpose",
                                entries.stream().map(StatementEntry::purpose).toList(),
                                PostgreSqlTypes.TEXT)
                        .bind(
                                "counterparty_name",
                                entries.stream()
                                        .map(StatementEntry::counterpartyName)
                                        .toList(),
                                PostgreSqlTypes.TEXT)
                        .bind(
                                "counterparty_iban",
                                entries.stream()
                                        .map(entry -> Objects.requireNonNullElse(entry.counterpartyIban(), ""))
                                        .toList(),
                                PostgreSqlTypes.TEXT)
                        .bind(
                                "bank_reference",
                                entries.stream()
                                        .map(StatementEntry::bankReference)
                                        .toList(),
                                PostgreSqlTypes.TEXT)
                        .bind(
                                "fingerprint",
                                lines.stream()
                                        .map(FingerprintedEntry::fingerprint)
                                        .toList(),
                                PostgreSqlTypes.TEXT))
                .insert();
    }

    /**
     * A line of a file as it is stored, with what recognises it in a later file.
     *
     * @param fingerprint what recognises the line
     */
    public record FingerprintedEntry(StatementEntry entry, String fingerprint) {}

    /**
     * Which of some fingerprints an account holds already, in any statement.
     *
     * @param accountId    the account
     * @param fingerprints the fingerprints asked about
     * @return those already held
     */
    public Set<String> knownFingerprints(int accountId, Collection<String> fingerprints) {
        if (fingerprints.isEmpty()) return Set.of();
        return new HashSet<>(query("""
                        SELECT DISTINCT fingerprint
                        FROM finance_statement_line
                        WHERE account_id = :account_id
                          AND fingerprint = ANY(:fingerprints::TEXT[]);""")
                .single(call().bind("account_id", accountId)
                        .bind("fingerprints", List.copyOf(fingerprints), PostgreSqlTypes.TEXT))
                .map(row -> row.getString("fingerprint"))
                .all());
    }

    /**
     * Whether another line of the account with the same fingerprint was confirmed already.
     *
     * @param line the line
     * @return true when a confirmed line of the account carries its fingerprint
     */
    public boolean confirmedElsewhere(FinanceStatementLine line) {
        return exists(
                """
                SELECT 1 FROM finance_statement_line
                WHERE account_id = :account_id AND fingerprint = :fingerprint AND outcome IS NOT NULL AND id <> :id;""",
                call().bind("account_id", line.accountId())
                        .bind("fingerprint", line.fingerprint())
                        .bind("id", line.id()));
    }

    /**
     * One statement.
     *
     * @param id the statement
     * @return the statement, empty when there is none of that id
     */
    public Optional<FinanceStatement> findById(int id) {
        return SqlSupport.findById("finance_statement", STATEMENT_COLUMNS, id, FinanceStatement.map());
    }

    /**
     * The statements of an account still waiting for review.
     *
     * @param accountId the account
     * @return the statements, the newest first
     */
    public List<FinanceStatement> findOpen(int accountId) {
        return query("""
                SELECT %s FROM finance_statement
                WHERE account_id = :account_id AND status = 'OPEN'
                ORDER BY created_at DESC, id DESC;""", STATEMENT_COLUMNS)
                .single(call().bind("account_id", accountId))
                .map(FinanceStatement.map())
                .all();
    }

    /**
     * A page of the statements of an account whose lines are all confirmed, the latest done first.
     *
     * @param accountId the account
     * @param limit     how many at most
     * @param offset    how many of the latest to pass over
     * @return the statements
     */
    public List<FinanceStatement> findDone(int accountId, int limit, int offset) {
        return query("""
                SELECT %s FROM finance_statement
                WHERE account_id = :account_id AND status = 'DONE'
                ORDER BY completed_at DESC, id DESC
                LIMIT :limit OFFSET :offset;""", STATEMENT_COLUMNS)
                .single(call().bind("account_id", accountId)
                        .bind("limit", limit)
                        .bind("offset", offset))
                .map(FinanceStatement.map())
                .all();
    }

    /**
     * Where the confirmed lines of a statement lead: the financial year of the booking each stands for, and the dues
     * plan whose entry a line paid, read for the whole statement at once.
     *
     * @param statementId the statement
     * @return the links by line, for lines with a booking
     */
    public Map<Integer, LineLinks> lineLinks(int statementId) {
        var links = new HashMap<Integer, LineLinks>();
        query("""
                        SELECT l.id, b.year, %s AS plan_id
                        FROM finance_statement_line l
                             JOIN finance_booking b ON b.id = l.booking_id
                             LEFT JOIN finance_claim_payment cp ON cp.booking_id = b.id
                        WHERE l.statement_id = :statement_id;""", FinanceBookingSql.duesPlanOf("cp.claim_id"))
                .single(call().bind("statement_id", statementId))
                .map(row -> Map.entry(
                        row.getInt("id"), new LineLinks(row.getInt("year"), row.getObject("plan_id", Integer.class))))
                .all()
                .forEach(entry -> links.put(entry.getKey(), entry.getValue()));
        return links;
    }

    /**
     * Where a confirmed line leads.
     *
     * @param bookingYear the financial year of the booking the line stands for
     * @param duesPlanId  the dues plan whose entry the line paid, or null
     */
    public record LineLinks(int bookingYear, @Nullable Integer duesPlanId) {}

    /**
     * The lines of a statement.
     *
     * @param statementId the statement
     * @return the lines in the order of the file
     */
    public List<FinanceStatementLine> lines(int statementId) {
        return query(
                        "SELECT %s FROM finance_statement_line WHERE statement_id = :statement_id ORDER BY position;",
                        LINE_COLUMNS)
                .single(call().bind("statement_id", statementId))
                .map(FinanceStatementLine.map())
                .all();
    }

    /**
     * Confirms a line, unless it is confirmed already.
     *
     * @param lineId    the line
     * @param outcome   what became of it
     * @param bookingId the booking it stands for, or null
     * @return whether the line was still open and is confirmed now
     */
    public boolean settle(int lineId, StatementOutcome outcome, @Nullable Integer bookingId) {
        return query("""
                UPDATE finance_statement_line
                SET outcome = :outcome, booking_id = :booking_id
                WHERE id = :id AND outcome IS NULL;""")
                .single(call().bind("id", lineId).bind("outcome", outcome).bind("booking_id", bookingId))
                .update()
                .changed();
    }

    /**
     * Clears the booking a confirmed line is matched to, leaving the booking. The line waits for review again and a
     * done statement goes back to review, as the line's trigger does for every booking it loses.
     *
     * @param lineId the line
     * @return whether a line with a booking was changed
     */
    public boolean clearBooking(int lineId) {
        return query("UPDATE finance_statement_line SET booking_id = NULL WHERE id = :id AND booking_id IS NOT NULL;")
                .single(call().bind("id", lineId))
                .update()
                .changed();
    }

    /**
     * Takes a line left out on purpose back into review, and its statement with it where it was done. An ignored line
     * has no booking, so the line's trigger does not reach it.
     *
     * @param lineId the line
     * @return whether an ignored line was taken back
     */
    public boolean reopenIgnored(int lineId) {
        boolean reopened = query("""
                UPDATE finance_statement_line
                SET outcome = NULL
                WHERE id = :id AND outcome = 'IGNORED';""").single(call().bind("id", lineId)).update().changed();
        if (!reopened) return false;
        query("""
                UPDATE finance_statement
                SET status = 'OPEN', completed_at = NULL
                WHERE id = (SELECT statement_id FROM finance_statement_line WHERE id = :id)
                  AND status = 'DONE';""").single(call().bind("id", lineId)).update();
        return true;
    }

    /**
     * Marks a confirmed line as booked on import because it carries the reference of the dues it paid.
     *
     * @param lineId the line
     */
    public void markByReference(int lineId) {
        query("UPDATE finance_statement_line SET by_reference = TRUE WHERE id = :id;")
                .single(call().bind("id", lineId))
                .update();
    }

    /**
     * Marks a statement done once none of its lines is open any more.
     *
     * @param statementId the statement
     */
    public void completeIfSettled(int statementId) {
        query("""
                UPDATE finance_statement
                SET status = 'DONE', completed_at = now()
                WHERE id = :id
                  AND status = 'OPEN'
                  AND NOT EXISTS (SELECT 1
                                  FROM finance_statement_line
                                  WHERE statement_id = :id
                                    AND outcome IS NULL);""").single(call().bind("id", statementId)).update();
    }

    /**
     * Removes an open statement with its lines.
     *
     * @param statementId the statement
     * @return whether an open statement was removed
     */
    public boolean deleteOpen(int statementId) {
        return query("""
                        DELETE FROM finance_statement s
                        WHERE s.id = :id
                          AND s.status = 'OPEN'
                          AND NOT EXISTS (SELECT 1
                                          FROM finance_statement_line l
                                          WHERE l.statement_id = s.id
                                            AND l.outcome IS NOT NULL);""").single(call().bind("id", statementId)).delete().changed();
    }

    /**
     * Whether a booking stands for a statement line already.
     *
     * @param bookingId the booking
     * @return true when a line names it
     */
    public boolean bookingTaken(int bookingId) {
        return exists("SELECT 1 FROM finance_statement_line WHERE booking_id = :id;", call().bind("id", bookingId));
    }

    /**
     * The bookings of an account within a span of days that no statement line stands for yet.
     *
     * @param accountId the account
     * @param from      the first day
     * @param until     the last day
     * @return the bookings, the earliest first
     */
    public List<FinanceBooking> untakenBookings(int accountId, LocalDate from, LocalDate until) {
        return query("""
                SELECT %s
                FROM finance_booking b
                WHERE b.account_id = :account_id
                  AND b.booked_on BETWEEN :from AND :until
                  AND NOT EXISTS (SELECT 1 FROM finance_statement_line l WHERE l.booking_id = b.id)
                ORDER BY b.booked_on, b.id;""", BOOKING_COLUMNS)
                .single(call().bind("account_id", accountId).bind("from", from).bind("until", until))
                .map(FinanceBooking.map())
                .all();
    }

    /**
     * The category and fund of the latest booking on an account with the same payee going the same way, which a new
     * booking of a statement line starts from.
     *
     * @param accountId      the account
     * @param counterpartyId the address book entry, or null
     * @param memberId       the member, or null
     * @param income         whether the money comes in
     * @return the category and fund, empty without such a payee or booking
     */
    public Optional<LatestBooked> latestBooked(
            int accountId, @Nullable Integer counterpartyId, @Nullable Integer memberId, boolean income) {
        if (counterpartyId == null && memberId == null) return Optional.empty();
        return query("""
                SELECT b.category_id, CASE WHEN f.archived THEN NULL ELSE b.fund_id END AS fund_id
                FROM finance_booking b
                         LEFT JOIN finance_fund f ON f.id = b.fund_id
                WHERE b.account_id = :account_id
                  AND b.category_id IS NOT NULL
                  AND (b.counterparty_id = :counterparty_id OR b.member_id = :member_id)
                  AND (b.amount_cents > 0) = :income
                ORDER BY b.booked_on DESC, b.id DESC
                LIMIT 1;""")
                .single(call().bind("account_id", accountId)
                        .bind("counterparty_id", counterpartyId)
                        .bind("member_id", memberId)
                        .bind("income", income))
                .map(row -> new LatestBooked(row.getInt("category_id"), row.getObject("fund_id", Integer.class)))
                .first();
    }

    /**
     * What the latest booking with a payee was booked on.
     *
     * @param categoryId its category
     * @param fundId     its fund, null where that fund is archived since
     */
    public record LatestBooked(int categoryId, @Nullable Integer fundId) {}
}
