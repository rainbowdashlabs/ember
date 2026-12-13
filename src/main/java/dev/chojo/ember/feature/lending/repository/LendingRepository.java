/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import de.chojo.sadu.queries.api.call.Call;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.feature.federation.entity.BlockPiece;
import dev.chojo.ember.feature.federation.entity.InventoryBlock;
import dev.chojo.ember.feature.federation.entity.LendingMessage;
import dev.chojo.ember.feature.federation.entity.LendingRequest;
import dev.chojo.ember.feature.federation.entity.LendingRequestItem;
import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.federation.entity.LentOutItem;
import dev.chojo.ember.feature.inventory.repository.ItemCustodySql;
import dev.chojo.ember.feature.lending.entity.LinePrice;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.LoanLine;
import dev.chojo.ember.feature.lending.entity.LoanMessage;
import dev.chojo.ember.feature.lending.entity.PendingRental;
import dev.chojo.ember.feature.lending.entity.ReservedBlock;
import dev.chojo.ember.feature.lending.entity.SenderKind;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static dev.chojo.ember.util.sql.SqlSupport.count;
import static dev.chojo.ember.util.sql.SqlSupport.findById;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/**
 * Data access for inventory lending requests, messages, and blocks. Peer references on the
 * lending tables are stored as {@code uuid} (the station's stable cross-instance identity);
 * inventory and station_member references stay as local integer FKs because they are by
 * definition local to whichever instance hosts the row.
 */
@Singleton
public class LendingRepository {
    private static final String LENDING_REQUEST_COLUMNS = """
            id, requesting_station_uid, owning_station_uid, status, requested_date_from, \
            requested_date_to, created_by, created_at, updated_at, event_id, event_date, occasion, uid, \
            borrower_kind, borrower_member_id, borrower_guest_id, borrower_name, estimate_cents""";
    private static final String LENDING_REQUEST_ITEM_COLUMNS =
            "id, request_id, inventory_id, item_id, art_id, quantity, need_id, label";
    private static final String LENDING_MESSAGE_COLUMNS =
            "id, request_id, sender_station_uid, sender_member_id, message, is_system, created_at";
    private static final String LOAN_MESSAGE_COLUMNS =
            "id, request_id, sender_kind, sender_station_uid, sender_member_id, message, is_system, created_at";
    /** A block with its chosen pieces as an array, read from {@code inventory_block b}. */
    private static final String INVENTORY_BLOCK_SELECT = """
            SELECT b.id, b.station_id, b.inventory_id, b.art_id, b.quantity, b.block_from, b.block_to, b.reason, b.event_date, b.need_id,
                   coalesce((SELECT array_agg(bi.item_id ORDER BY bi.item_id)
                             FROM inventory_block_item bi
                             WHERE bi.block_id = b.id), '{}') AS item_ids
            FROM inventory_block b""";

    /**
     * The requests a station that moved away shares with a station still running here, with the moved
     * station's uid bound as {@code :moved}.
     */
    private static final String LEFT_BEHIND_REQUESTS = """
            SELECT r.id
            FROM lending_request r
                     JOIN station other
                     ON other.uid = CASE
                                        WHEN r.owning_station_uid = :moved::uuid THEN r.requesting_station_uid
                                        ELSE r.owning_station_uid
                         END
            WHERE (r.owning_station_uid = :moved::uuid OR r.requesting_station_uid = :moved::uuid)
              AND other.moved_away_at IS NULL""";

    public LendingRequest createRequest(
            UUID requestingStationUid,
            UUID owningStationUid,
            LocalDate dateFrom,
            LocalDate dateTo,
            int createdBy,
            Integer eventId,
            LocalDate eventDate,
            String occasion) {
        return createRequest(
                UUID.randomUUID(),
                requestingStationUid,
                owningStationUid,
                dateFrom,
                dateTo,
                createdBy,
                eventId,
                eventDate,
                occasion);
    }

    /**
     * Writes a request down under the identity it carries between the two stations.
     *
     * @param uid       the identity both copies of the request share
     * @param createdBy the member who asked, or {@code null} where that member is on another instance
     * @return the stored request
     */
    public LendingRequest createRequest(
            UUID uid,
            UUID requestingStationUid,
            UUID owningStationUid,
            LocalDate dateFrom,
            LocalDate dateTo,
            @Nullable Integer createdBy,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            String occasion) {
        return insertReturning(
                """
                INSERT INTO lending_request(uid, requesting_station_uid, owning_station_uid, status, requested_date_from, requested_date_to, created_by, event_id, event_date, occasion)
                VALUES (:uid::uuid, :requesting_station_uid::uuid, :owning_station_uid::uuid, :status, :date_from, :date_to, :created_by, :event_id, :event_date, :occasion)
                RETURNING %s;""",
                call().bind("uid", uid, StandardValueConverter.UUID_STRING)
                        .bind("requesting_station_uid", requestingStationUid, StandardValueConverter.UUID_STRING)
                        .bind("owning_station_uid", owningStationUid, StandardValueConverter.UUID_STRING)
                        .bind("status", LendingStatus.REQUESTED)
                        .bind("date_from", dateFrom)
                        .bind("date_to", dateTo)
                        .bind("created_by", createdBy)
                        .bind("event_id", eventId)
                        .bind("event_date", eventDate)
                        .bind("occasion", occasion == null ? "" : occasion),
                LendingRequest.map(),
                LENDING_REQUEST_COLUMNS);
    }

    /**
     * Writes down a loan of the station's gear to one of its members or to a guest. It starts as
     * requested and names no requesting station; the borrower's name is copied onto it for its history.
     *
     * @param owningStationUid the station that lends
     * @param borrower         who borrows
     * @param dateFrom         the first day
     * @param dateTo           the last day
     * @param createdBy        the member who made the loan, or {@code null}
     * @param occasion         what the loan is for, or an empty text
     * @param estimateCents    the non-binding price of the whole loan, or {@code null}
     * @return the stored loan
     */
    public LendingRequest createBorrowerLoan(
            UUID owningStationUid,
            LoanBorrower borrower,
            LocalDate dateFrom,
            LocalDate dateTo,
            @Nullable Integer createdBy,
            String occasion,
            @Nullable Integer estimateCents) {
        Integer memberId = borrower instanceof LoanBorrower.Member member ? member.memberId() : null;
        Integer guestId = borrower instanceof LoanBorrower.Guest guest ? guest.guestId() : null;
        return insertReturning(
                """
                INSERT INTO lending_request(uid, owning_station_uid, status, requested_date_from, requested_date_to,
                                            created_by, occasion, borrower_kind, borrower_member_id, borrower_guest_id,
                                            borrower_name, estimate_cents)
                VALUES (:uid::uuid, :owning_station_uid::uuid, :status, :date_from, :date_to, :created_by, :occasion,
                        :borrower_kind, :borrower_member_id, :borrower_guest_id, :borrower_name, :estimate_cents)
                RETURNING %s;""",
                call().bind("uid", UUID.randomUUID(), StandardValueConverter.UUID_STRING)
                        .bind("owning_station_uid", owningStationUid, StandardValueConverter.UUID_STRING)
                        .bind("status", LendingStatus.REQUESTED)
                        .bind("date_from", dateFrom)
                        .bind("date_to", dateTo)
                        .bind("created_by", createdBy)
                        .bind("occasion", occasion)
                        .bind("borrower_kind", borrower.kind())
                        .bind("borrower_member_id", memberId)
                        .bind("borrower_guest_id", guestId)
                        .bind("borrower_name", borrower.name())
                        .bind("estimate_cents", estimateCents),
                LendingRequest.map(),
                LENDING_REQUEST_COLUMNS);
    }

    /**
     * Replaces the name a deleted member left on the loans they borrowed with a placeholder, forgets their billing
     * address and lets go of the member, so the loans stay in the station's history without naming the person.
     *
     * @param memberId    the member being deleted
     * @param placeholder what the loans show instead of the name
     * @return how many loans named the member
     */
    public int forgetBorrowingMember(int memberId, String placeholder) {
        return query("""
                UPDATE lending_request
                SET borrower_name = :placeholder, borrower_member_id = NULL, billing_address = NULL
                WHERE borrower_member_id = :member_id;""")
                .single(call().bind("member_id", memberId).bind("placeholder", placeholder))
                .update()
                .rows();
    }

    /**
     * The open requests one appointment has sent, which cancelling it has to withdraw.
     *
     * @param eventId the appointment
     * @return the requests that have not been settled yet
     */
    public List<LendingRequest> findOpenRequestsForEvent(int eventId) {
        return query("""
                SELECT %s FROM lending_request
                WHERE event_id = :event_id AND status IN ('REQUESTED', 'APPROVED')
                ORDER BY id;""", LENDING_REQUEST_COLUMNS)
                .single(call().bind("event_id", eventId))
                .map(LendingRequest.map())
                .all();
    }

    public Optional<LendingRequest> findRequestById(int id) {
        return findById("lending_request", LENDING_REQUEST_COLUMNS, id, LendingRequest.map());
    }

    /**
     * Keeps the hash of the link a guest manages a loan with.
     *
     * @param loanId    the loan
     * @param tokenHash the SHA-256 of the link's token
     */
    public void setGuestToken(int loanId, String tokenHash) {
        query("UPDATE lending_request SET guest_token_hash = :hash WHERE id = :id;")
                .single(call().bind("id", loanId).bind("hash", tokenHash))
                .update();
    }

    /**
     * Rewrites the days, the lines and the price expected of a loan while nobody answered it yet.
     *
     * @param requestId     the loan
     * @param dateFrom      the first day
     * @param dateTo        the last day
     * @param estimateCents the price expected, or {@code null}
     * @param lines         the lines with their prices
     * @return whether the loan was rewritten, false when it was answered already
     */
    public boolean replaceRequestedLines(
            int requestId,
            LocalDate dateFrom,
            LocalDate dateTo,
            @Nullable Integer estimateCents,
            List<LoanLine> lines) {
        return Transactions.call(() -> {
            boolean changed = query("""
                    UPDATE lending_request
                    SET requested_date_from = :date_from, requested_date_to = :date_to,
                        estimate_cents = :estimate, updated_at = now()
                    WHERE id = :id AND status = 'REQUESTED';""")
                    .single(call().bind("id", requestId)
                            .bind("date_from", dateFrom)
                            .bind("date_to", dateTo)
                            .bind("estimate", estimateCents))
                    .update()
                    .changed();
            if (!changed) return false;
            query("DELETE FROM lending_request_item WHERE request_id = :id;")
                    .single(call().bind("id", requestId))
                    .delete();
            for (var line : lines) {
                addRequestItem(
                        requestId,
                        line.inventoryId(),
                        line.itemId(),
                        line.artId(),
                        line.quantity(),
                        null,
                        new OfferedIds(line.inventoryId(), line.artId(), line.itemId()),
                        line.price());
            }
            return true;
        });
    }

    /**
     * When the guest of a loan agreed to the rental terms and the privacy notice.
     *
     * @param loanId the loan
     * @return the time, or {@code null} where the loan was entered by the management
     */
    public @Nullable Instant findGuestConsentAt(int loanId) {
        return query("SELECT consent_at FROM lending_request WHERE id = :id;")
                .single(call().bind("id", loanId))
                .map(row -> row.get("consent_at", INSTANT_TIMESTAMP))
                .first()
                .orElse(null);
    }

    /**
     * Keeps what a guest agreed to when they asked through the public rental, and the hashed address they asked
     * from.
     *
     * @param loanId  the loan
     * @param request the confirmed request
     */
    public void setGuestConsent(int loanId, PendingRental request) {
        query("""
                UPDATE lending_request
                SET consent_at = :consent_at, consent_terms_hash = :terms_hash, consent_privacy_link = :privacy_link,
                    submitter_hash = :submitter_hash
                WHERE id = :id;""")
                .single(call().bind("id", loanId)
                        .bind("consent_at", request.consentAt(), INSTANT_TIMESTAMP)
                        .bind("terms_hash", request.consentTermsHash())
                        .bind("privacy_link", request.consentPrivacyLink())
                        .bind("submitter_hash", request.submitterHash()))
                .update();
    }

    /**
     * Whether a loan carries a guest's link yet.
     *
     * @param loanId the loan
     * @return whether a link is kept for it
     */
    public boolean hasGuestToken(int loanId) {
        return query("SELECT guest_token_hash IS NOT NULL AS has FROM lending_request WHERE id = :id;")
                .single(call().bind("id", loanId))
                .map(row -> row.getBoolean("has"))
                .first()
                .orElse(false);
    }

    /**
     * The loan a guest's link belongs to.
     *
     * @param tokenHash the SHA-256 of the link's token
     * @return the loan, if the link still belongs to one
     */
    public Optional<LendingRequest> findByGuestTokenHash(String tokenHash) {
        return query("SELECT %s FROM lending_request WHERE guest_token_hash = :hash;", LENDING_REQUEST_COLUMNS)
                .single(call().bind("hash", tokenHash))
                .map(LendingRequest.map())
                .first();
    }

    /**
     * The loans a member borrows, newest first.
     *
     * @param memberIds the members, such as a member and the people in their care
     * @return the loans
     */
    public List<LendingRequest> findRequestsOfBorrowingMembers(Collection<Integer> memberIds) {
        if (memberIds.isEmpty()) return List.of();
        return query("""
                SELECT %s FROM lending_request
                WHERE borrower_kind = 'MEMBER' AND borrower_member_id = ANY(:members::INT[])
                ORDER BY requested_date_from DESC, id DESC;""", LENDING_REQUEST_COLUMNS)
                .single(call().bind("members", List.copyOf(memberIds), PostgreSqlTypes.INTEGER))
                .map(LendingRequest.map())
                .all();
    }

    /**
     * The prices copied onto the lines of a loan when it was made, by line.
     *
     * @param requestId the loan
     * @return the price of each line that has one
     */
    public Map<Integer, LinePrice> findLinePrices(int requestId) {
        return query("""
                SELECT id, price_day_cents, price_weekend_cents, price_week_cents, price_rental_cents, price_note
                FROM lending_request_item
                WHERE request_id = :request_id
                  AND num_nonnulls(price_day_cents, price_weekend_cents, price_week_cents, price_rental_cents) > 0;""")
                .single(call().bind("request_id", requestId))
                .map(row -> Map.entry(
                        row.getInt("id"),
                        new LinePrice(
                                row.getObject("price_day_cents", Integer.class),
                                row.getObject("price_weekend_cents", Integer.class),
                                row.getObject("price_week_cents", Integer.class),
                                row.getObject("price_rental_cents", Integer.class),
                                row.getString("price_note"))))
                .all()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    /**
     * This instance's copy of a request, found by the identity both copies share.
     *
     * @param uid the request's identity between the two stations
     * @return the request, if this instance holds a copy
     */
    public Optional<LendingRequest> findRequestByUid(UUID uid) {
        return query("""
                SELECT %s FROM lending_request
                WHERE uid = :uid::uuid;""", LENDING_REQUEST_COLUMNS)
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING))
                .map(LendingRequest.map())
                .first();
    }

    /**
     * Removes a request this instance wrote down and could not deliver.
     *
     * @param uid the request's identity between the two stations
     * @return true when a row went
     */
    public boolean deleteRequest(UUID uid) {
        return query("DELETE FROM lending_request WHERE uid = :uid::uuid;")
                .single(call().bind("uid", uid, StandardValueConverter.UUID_STRING))
                .delete()
                .changed();
    }

    /**
     * Names the lines of a request, in the order they were written, with what the lending station
     * calls them.
     *
     * @param requestId the request
     * @param labels    one name per line, in line order
     */
    public void labelItems(int requestId, List<String> labels) {
        var items = findItemsByRequest(requestId);
        for (int i = 0; i < items.size() && i < labels.size(); i++) {
            query("UPDATE lending_request_item SET label = :label WHERE id = :id;")
                    .single(call().bind("id", items.get(i).id()).bind("label", labels.get(i)))
                    .update();
        }
    }

    public List<LendingRequest> findRequestsByStation(UUID stationUid) {
        return query("""
                SELECT %s
                FROM
                    lending_request
                WHERE requesting_station_uid = :station_uid::uuid
                   OR owning_station_uid = :station_uid::uuid
                ORDER BY created_at DESC;""", LENDING_REQUEST_COLUMNS)
                .single(call().bind("station_uid", stationUid, StandardValueConverter.UUID_STRING))
                .map(LendingRequest.map())
                .all();
    }

    /** Notes that the borrowing station was reminded of a request, so it is reminded once on its own. */
    public void markReminded(int requestId) {
        query("UPDATE lending_request SET reminded_at = now() WHERE id = :id;")
                .single(call().bind("id", requestId))
                .update();
    }

    /**
     * The lent requests of stations on this instance whose last day was before today at that station,
     * in its own time zone, and whose borrowing station was not reminded yet.
     */
    public List<LendingRequest> findOverdueUnreminded() {
        return query("""
                SELECT %s
                FROM lending_request r
                WHERE r.status = 'LENT'
                  AND r.reminded_at IS NULL
                  AND EXISTS (SELECT 1 FROM station s
                              WHERE s.uid = r.owning_station_uid
                                AND s.moved_away_at IS NULL
                                AND r.requested_date_to < station_day(s.timezone));""", LENDING_REQUEST_COLUMNS)
                .single(call())
                .map(LendingRequest.map())
                .all();
    }

    /**
     * The loans to members of stations on this instance whose last day was before today at that station
     * and that nobody was notified of as overdue yet.
     *
     * @return the loans, the longest overdue first
     */
    public List<LendingRequest> findMemberLoansOverdueUnnotified() {
        return query("""
                SELECT %s
                FROM lending_request r
                WHERE r.status = 'LENT'
                  AND r.borrower_kind = 'MEMBER'
                  AND r.borrower_member_id IS NOT NULL
                  AND r.overdue_notified_at IS NULL
                  AND EXISTS (SELECT 1 FROM station s
                              WHERE s.uid = r.owning_station_uid
                                AND s.moved_away_at IS NULL
                                AND r.requested_date_to < station_day(s.timezone))
                ORDER BY r.requested_date_to, r.id;""", LENDING_REQUEST_COLUMNS)
                .single(call())
                .map(LendingRequest.map())
                .all();
    }

    /**
     * Marks a member's loan as notified of being overdue, unless that was done already or the gear came back in
     * the meantime.
     *
     * @param requestId the loan
     * @return {@code true} when this call marked it, so exactly one caller sends the notification
     */
    public boolean markOverdueNotified(int requestId) {
        return query("""
                UPDATE lending_request
                SET overdue_notified_at = now()
                WHERE id = :id
                  AND status = 'LENT'
                  AND overdue_notified_at IS NULL;""").single(call().bind("id", requestId)).update().changed();
    }

    /**
     * Moves a request on only from a status the step is allowed from, so a step the table refuses, or one
     * another move got to first, changes nothing.
     *
     * @param id     the request
     * @param status the status it moves to
     * @return {@code true} when this call moved it
     */
    public boolean moveStatus(int id, LendingStatus status) {
        return moveStatus(id, LendingStatus.predecessorsOf(status), status);
    }

    /**
     * Moves a request on only from one of the given statuses.
     *
     * @param id       the request
     * @param expected the statuses it may be in now
     * @param status   the status it moves to
     * @return {@code true} when this call moved it
     */
    public boolean moveStatus(int id, Set<LendingStatus> expected, LendingStatus status) {
        var from = expected.stream().map(Enum::name).toList();
        if (from.isEmpty()) return false;
        return query("""
                UPDATE lending_request SET status = :status, updated_at = now()
                WHERE id = :id AND status = ANY(:from::TEXT[]);""")
                .single(call().bind("id", id).bind("status", status).bind("from", from, PostgreSqlTypes.TEXT))
                .update()
                .changed();
    }

    public boolean updateRequestStatus(int id, LendingStatus status) {
        return query("UPDATE lending_request SET status = :status, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("status", status))
                .update()
                .changed();
    }

    /**
     * Adds a line to a request, labelled with what it names at this moment: the kind of thing, the
     * piece or the inventory, in that order, and nothing where it names none of them here. The label
     * outlives the gear, so the line still shows what it asked for once its references are emptied.
     *
     * @return the stored line
     */
    public LendingRequestItem addRequestItem(
            int requestId,
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId,
            int quantity,
            @Nullable Integer needId) {
        return addRequestItem(
                requestId, inventoryId, itemId, artId, quantity, needId, new OfferedIds(inventoryId, artId, itemId));
    }

    /**
     * Adds a line to a request as {@link #addRequestItem(int, Integer, Integer, Integer, int, Integer)}
     * does, keeping what was asked for in the lending station's own ids apart from the references,
     * for a lending station whose gear is not here to reference.
     *
     * @param offered what the line asks for in the lending station's ids
     * @return the stored line
     */
    public LendingRequestItem addRequestItem(
            int requestId,
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId,
            int quantity,
            @Nullable Integer needId,
            OfferedIds offered) {
        return addRequestItem(requestId, inventoryId, itemId, artId, quantity, needId, offered, null);
    }

    /**
     * Adds a line as {@link #addRequestItem(int, Integer, Integer, Integer, int, Integer, OfferedIds)}
     * does, with the price it is lent at.
     *
     * @param price the price copied from the terms, or {@code null} for none
     * @return the stored line
     */
    public LendingRequestItem addRequestItem(
            int requestId,
            @Nullable Integer inventoryId,
            @Nullable Integer itemId,
            @Nullable Integer artId,
            int quantity,
            @Nullable Integer needId,
            OfferedIds offered,
            @Nullable LinePrice price) {
        return insertReturning(
                """
                INSERT INTO lending_request_item(request_id, inventory_id, item_id, art_id, quantity, need_id, label,
                                                            offered_inventory_id, offered_art_id, offered_item_id,
                                                            price_day_cents, price_weekend_cents, price_week_cents,
                                                            price_rental_cents, price_note)
                VALUES (:request_id, :inventory_id, :item_id, :art_id, :quantity, :need_id,
                        coalesce((SELECT name FROM inventory_art WHERE id = :art_id),
                                 (SELECT name FROM inventory_item WHERE id = :item_id),
                                 (SELECT name FROM inventory WHERE id = :inventory_id),
                                 ''),
                        :offered_inventory_id, :offered_art_id, :offered_item_id,
                        :price_day_cents, :price_weekend_cents, :price_week_cents, :price_rental_cents, :price_note)
                RETURNING %s;""",
                call().bind("request_id", requestId)
                        .bind("inventory_id", inventoryId)
                        .bind("item_id", itemId)
                        .bind("art_id", artId)
                        .bind("quantity", quantity)
                        .bind("need_id", needId)
                        .bind("offered_inventory_id", offered.inventoryId())
                        .bind("offered_art_id", offered.artId())
                        .bind("offered_item_id", offered.itemId())
                        .bind("price_day_cents", price == null ? null : price.dayCents())
                        .bind("price_weekend_cents", price == null ? null : price.weekendCents())
                        .bind("price_week_cents", price == null ? null : price.weekCents())
                        .bind("price_rental_cents", price == null ? null : price.rentalCents())
                        .bind("price_note", price == null ? null : price.note()),
                LendingRequestItem.map(),
                LENDING_REQUEST_ITEM_COLUMNS);
    }

    /**
     * What a line asks for in the lending station's own ids.
     *
     * @param inventoryId the inventory, or {@code null}
     * @param artId       the kind, or {@code null}
     * @param itemId      the piece, or {@code null}
     */
    public record OfferedIds(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId) {}

    /** The lines of a request as the borrowing station asked for them, in the lending station's ids. */
    public List<OfferedLine> findOfferedLines(int requestId) {
        return query("""
                SELECT offered_inventory_id, offered_art_id, offered_item_id, quantity, label
                FROM lending_request_item
                WHERE request_id = :request_id
                ORDER BY id;""")
                .single(call().bind("request_id", requestId))
                .map(row -> new OfferedLine(
                        row.getObject("offered_inventory_id", Integer.class),
                        row.getObject("offered_art_id", Integer.class),
                        row.getObject("offered_item_id", Integer.class),
                        row.getInt("quantity"),
                        row.getString("label")))
                .all();
    }

    /**
     * One line of a request in the lending station's ids.
     *
     * @param inventoryId the inventory asked for, or {@code null} on a line written before it was kept
     * @param artId       the kind asked for, or {@code null}
     * @param itemId      the piece asked for, or {@code null}
     * @param quantity    how many
     * @param label       what the line is called
     */
    public record OfferedLine(
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            @Nullable Integer itemId,
            int quantity,
            String label) {}

    /**
     * The requests for a station's gear that hold it on some day of a window, declined ones left out:
     * agreed gear on its own days, and gear handed over until it is back, to today at the station.
     *
     * @param owningStationUid the station whose gear it is
     * @param from             the first day of the window
     * @param to               the last day of the window
     * @return the requests, oldest first
     */
    public List<LendingRequest> findRequestsTouching(UUID owningStationUid, LocalDate from, LocalDate to) {
        return query("""
                SELECT %s
                FROM lending_request r
                WHERE r.owning_station_uid = :own::uuid
                  AND r.status <> 'DECLINED'
                  AND r.requested_date_from <= :last_day
                  AND (CASE WHEN r.status = 'LENT' THEN greatest(r.requested_date_to, %s)
                            ELSE r.requested_date_to END) >= :first_day
                ORDER BY r.id;""", LENDING_REQUEST_COLUMNS, ItemCustodySql.loanDay("r"))
                .single(call().bind("own", owningStationUid, StandardValueConverter.UUID_STRING)
                        .bind("first_day", from)
                        .bind("last_day", to))
                .map(LendingRequest.map())
                .all();
    }

    /**
     * The lines among the given ones that asked for a kind or a piece which was deleted since: the line still knows
     * what it was offered, but no longer points at it.
     *
     * @param lineIds the lines
     * @return the ids of those lines
     */
    public Set<Integer> findLinesWhoseGearIsGone(Collection<Integer> lineIds) {
        if (lineIds.isEmpty()) return Set.of();
        return Set.copyOf(query("""
                        SELECT id FROM lending_request_item
                        WHERE id = ANY(:ids::INT[])
                          AND ((offered_art_id IS NOT NULL AND art_id IS NULL)
                            OR (offered_item_id IS NOT NULL AND item_id IS NULL));""")
                .single(call().bind("ids", List.copyOf(lineIds), PostgreSqlTypes.INTEGER))
                .map(row -> row.getInt("id"))
                .all());
    }

    /**
     * The lines of several requests at once.
     *
     * @param requestIds the requests
     * @return the lines, by request id, each request's in order
     */
    public Map<Integer, List<LendingRequestItem>> findItemsByRequests(Collection<Integer> requestIds) {
        if (requestIds.isEmpty()) return Map.of();
        return query(
                        "SELECT %s FROM lending_request_item WHERE request_id = ANY(:ids::INT[]) ORDER BY id;",
                        LENDING_REQUEST_ITEM_COLUMNS)
                .single(call().bind("ids", List.copyOf(requestIds), PostgreSqlTypes.INTEGER))
                .map(LendingRequestItem.map())
                .all()
                .stream()
                .collect(Collectors.groupingBy(LendingRequestItem::requestId));
    }

    public List<LendingRequestItem> findItemsByRequest(int requestId) {
        return query(
                        "SELECT %s FROM lending_request_item WHERE request_id = :request_id ORDER BY id;",
                        LENDING_REQUEST_ITEM_COLUMNS)
                .single(call().bind("request_id", requestId))
                .map(LendingRequestItem.map())
                .all();
    }

    /**
     * One line of a request.
     *
     * @param requestItemId the line
     * @return the line, or empty when it is gone
     */
    public Optional<LendingRequestItem> findRequestItem(int requestItemId) {
        return query("SELECT %s FROM lending_request_item WHERE id = :id;", LENDING_REQUEST_ITEM_COLUMNS)
                .single(call().bind("id", requestItemId))
                .map(LendingRequestItem.map())
                .first();
    }

    /**
     * Sets one more piece aside for a line.
     *
     * <p>Adding rather than replacing, which is the whole reason the assignment left the request line:
     * a line asking for four blue radios is answered with four of them, and a single column could only
     * ever hold the last one written.
     *
     * <p>Setting the same piece aside twice is not an error and reports success, because what the
     * caller asked for is true afterwards either way.
     *
     * @param requestItemId  the line
     * @param assignedItemId the piece
     * @return {@code true} when the piece is set aside for that line
     */
    public boolean assignItem(int requestItemId, int assignedItemId) {
        return query("""
                INSERT INTO lending_request_item_assignment(request_item_id, item_id)
                VALUES (:request_item_id, :item_id)
                ON CONFLICT (request_item_id, item_id) DO UPDATE SET item_id = excluded.item_id;""")
                .single(call().bind("request_item_id", requestItemId).bind("item_id", assignedItemId))
                .insert()
                .changed();
    }

    /**
     * The pieces a request holds, line by line in order and each line's by id, with their names.
     *
     * @param requestId the request
     * @return the pieces
     */
    public List<HeldPiece> findHeldPieces(int requestId) {
        return query("""
                SELECT ii.id, ii.name, ii.internal_id
                FROM lending_request_item ri
                JOIN lending_request_item_assignment a ON a.request_item_id = ri.id
                JOIN inventory_item ii ON ii.id = a.item_id
                WHERE ri.request_id = :request_id
                ORDER BY ri.id, ii.id;""")
                .single(call().bind("request_id", requestId))
                .map(row -> new HeldPiece(row.getInt("id"), row.getString("name"), row.getString("internal_id")))
                .all();
    }

    /**
     * One piece a request holds.
     *
     * @param itemId     the piece
     * @param name       its name
     * @param internalId its identifier at the lending station, or {@code null}
     */
    public record HeldPiece(
            int itemId, String name, @Nullable String internalId) {}

    /**
     * The pieces set aside for one line.
     *
     * @param requestItemId the line
     * @return the piece IDs, in a stable order
     */
    public List<Integer> findAssignedItems(int requestItemId) {
        return query("""
                SELECT item_id FROM lending_request_item_assignment
                WHERE request_item_id = :request_item_id ORDER BY item_id;""")
                .single(call().bind("request_item_id", requestItemId))
                .map(row -> row.getInt("item_id"))
                .all();
    }

    /**
     * Takes a piece back out of a line.
     *
     * @param requestItemId  the line
     * @param assignedItemId the piece
     * @return {@code true} if a row went
     */
    public boolean unassignItem(int requestItemId, int assignedItemId) {
        return query("""
                DELETE FROM lending_request_item_assignment
                WHERE request_item_id = :request_item_id AND item_id = :item_id;""")
                .single(call().bind("request_item_id", requestItemId).bind("item_id", assignedItemId))
                .delete()
                .changed();
    }

    public List<LentOutItem> findLentOutByInventory(int inventoryId, UUID owningStationUid) {
        return query("""
                SELECT
                    ri.id                 AS request_item_id,
                    r.id                  AS request_id,
                    ri.item_id,
                    ri.quantity,
                    a.item_id             AS assigned_item_id,
                    r.status,
                    r.requested_date_from AS date_from,
                    r.requested_date_to   AS date_to,
                    coalesce(s.name, r.borrower_name, '') AS requesting_station_name,
                    r.borrower_member_id
                FROM
                    lending_request_item ri
                        JOIN lending_request r
                        ON r.id = ri.request_id
                        LEFT JOIN lending_request_item_assignment a
                        ON a.request_item_id = ri.id
                        LEFT JOIN station s
                        ON s.uid = r.requesting_station_uid
                WHERE ri.inventory_id = :inventory_id
                  AND r.owning_station_uid = :owning_station_uid::uuid
                  AND r.status IN ('APPROVED', 'LENT')
                ORDER BY r.requested_date_to ASC;""")
                .single(call().bind("inventory_id", inventoryId)
                        .bind("owning_station_uid", owningStationUid, StandardValueConverter.UUID_STRING))
                .map(LentOutItem.map())
                .all();
    }

    public LendingMessage createMessage(
            int requestId, UUID senderStationUid, @Nullable Integer senderMemberId, String message, boolean isSystem) {
        return insertReturning(
                """
                INSERT INTO lending_message(request_id, sender_station_uid, sender_member_id, message, is_system)
                VALUES (:request_id, :sender_station_uid::uuid, :sender_member_id, :message, :is_system)
                RETURNING %s;""",
                call().bind("request_id", requestId)
                        .bind("sender_station_uid", senderStationUid, StandardValueConverter.UUID_STRING)
                        .bind("sender_member_id", senderMemberId)
                        .bind("message", message)
                        .bind("is_system", isSystem),
                LendingMessage.map(),
                LENDING_MESSAGE_COLUMNS);
    }

    public List<LendingMessage> findMessagesByRequest(int requestId) {
        return query("""
                        SELECT %s FROM lending_message
                        WHERE request_id = :request_id AND sender_kind = 'STATION'
                        ORDER BY created_at;""", LENDING_MESSAGE_COLUMNS)
                .single(call().bind("request_id", requestId))
                .map(LendingMessage.map())
                .all();
    }

    /**
     * Writes a message on a loan of any kind: one of a station, or one of the member or guest who borrows.
     *
     * @param requestId        the loan
     * @param senderKind       who writes
     * @param senderStationUid the station writing, or {@code null} for the borrower
     * @param senderMemberId   the member writing, or {@code null} for a system message or a guest
     * @param message          the text
     * @param isSystem         whether it records a step rather than somebody's words
     * @return the stored message
     */
    public LoanMessage createLoanMessage(
            int requestId,
            SenderKind senderKind,
            @Nullable UUID senderStationUid,
            @Nullable Integer senderMemberId,
            String message,
            boolean isSystem) {
        return insertReturning(
                """
                INSERT INTO lending_message(request_id, sender_kind, sender_station_uid, sender_member_id, message, is_system)
                VALUES (:request_id, :sender_kind, :sender_station_uid::uuid, :sender_member_id, :message, :is_system)
                RETURNING %s;""",
                call().bind("request_id", requestId)
                        .bind("sender_kind", senderKind)
                        .bind("sender_station_uid", senderStationUid == null ? null : senderStationUid.toString())
                        .bind("sender_member_id", senderMemberId)
                        .bind("message", message)
                        .bind("is_system", isSystem),
                LoanMessage.map(),
                LOAN_MESSAGE_COLUMNS);
    }

    /**
     * Every message on a loan, whoever wrote it, oldest first.
     *
     * @param requestId the loan
     * @return the messages
     */
    public List<LoanMessage> findLoanMessages(int requestId) {
        return query(
                        "SELECT %s FROM lending_message WHERE request_id = :request_id ORDER BY created_at, id;",
                        LOAN_MESSAGE_COLUMNS)
                .single(call().bind("request_id", requestId))
                .map(LoanMessage.map())
                .all();
    }

    /**
     * Returns only messages sent by the given station for a lending request.
     * Used for distributed message storage where each station stores only its own messages.
     */
    public List<LendingMessage> findLocalMessages(int requestId, UUID stationUid) {
        return query("""
                SELECT %s
                FROM
                    lending_message
                WHERE request_id = :request_id
                  AND sender_kind = 'STATION'
                  AND sender_station_uid = :station_uid::uuid
                ORDER BY created_at;""", LENDING_MESSAGE_COLUMNS)
                .single(call().bind("request_id", requestId)
                        .bind("station_uid", stationUid, StandardValueConverter.UUID_STRING))
                .map(LendingMessage.map())
                .all();
    }

    /**
     * Writes a block and the pieces it names, in one go.
     *
     * @param stationId   the station holding the gear back
     * @param inventoryId the inventory, or {@code null} for everything
     * @param artId       the kind, or {@code null}
     * @param itemIds     the chosen pieces, empty for none
     * @param quantity    how many pieces, or {@code null} for all
     * @param blockFrom   the first day
     * @param blockTo     the last day
     * @param reason      why
     * @return the block as written
     */
    public InventoryBlock createBlock(
            int stationId,
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            List<Integer> itemIds,
            @Nullable Integer quantity,
            LocalDate blockFrom,
            LocalDate blockTo,
            String reason) {
        return createBlock(
                stationId, inventoryId, artId, itemIds, quantity, blockFrom, blockTo, reason, null, null, null);
    }

    /**
     * Writes a block reserving gear for an appointment of the station, picked for none of its lines.
     *
     * @param eventId   the appointment the gear is reserved for, or {@code null} for a block set by hand
     * @param eventDate the date of that appointment, or {@code null} for the appointment as a whole
     * @return the block as written
     */
    public InventoryBlock createBlock(
            int stationId,
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            List<Integer> itemIds,
            @Nullable Integer quantity,
            LocalDate blockFrom,
            LocalDate blockTo,
            String reason,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate) {
        return createBlock(
                stationId, inventoryId, artId, itemIds, quantity, blockFrom, blockTo, reason, eventId, eventDate, null);
    }

    /**
     * Writes a block as {@link #createBlock(int, Integer, Integer, List, Integer, LocalDate, LocalDate, String)}
     * does, reserving the gear for an appointment of the station, which takes the block away again when
     * it is cancelled or deleted.
     *
     * <p>A reservation for an appointment of a series carries the date it is for, so calling off that one
     * date gives it back; a block without a date reserves for the appointment as a whole and stays when one
     * date is called off.
     *
     * @param eventId   the appointment the gear is reserved for, or {@code null} for a block set by hand
     * @param eventDate the date of that appointment, or {@code null} for the appointment as a whole
     * @param needId    the line of the appointment the reservation answers, or {@code null}
     * @return the block as written
     */
    public InventoryBlock createBlock(
            int stationId,
            @Nullable Integer inventoryId,
            @Nullable Integer artId,
            List<Integer> itemIds,
            @Nullable Integer quantity,
            LocalDate blockFrom,
            LocalDate blockTo,
            String reason,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            @Nullable Integer needId) {
        return Transactions.call(() -> {
            int id = query("""
                            INSERT INTO inventory_block(station_id, inventory_id, art_id, quantity, block_from, block_to, reason,
                                                        event_id, event_date, need_id)
                            VALUES (:station_id, :inventory_id, :art_id, :quantity, :block_from, :block_to, :reason,
                                    :event_id, :event_date, :need_id)
                            RETURNING id;""")
                    .single(call().bind("station_id", stationId)
                            .bind("inventory_id", inventoryId)
                            .bind("art_id", artId)
                            .bind("quantity", quantity)
                            .bind("block_from", blockFrom)
                            .bind("block_to", blockTo)
                            .bind("reason", reason)
                            .bind("event_id", eventId)
                            .bind("event_date", eventDate)
                            .bind("need_id", needId))
                    .map(row -> row.getInt("id"))
                    .first()
                    .orElseThrow();
            if (!itemIds.isEmpty()) {
                query("""
                        INSERT INTO inventory_block_item(block_id, item_id)
                        SELECT :block_id, item_id FROM unnest(:item_ids::INT[]) AS chosen(item_id)
                        ON CONFLICT DO NOTHING;""")
                        .single(call().bind("block_id", id).bind("item_ids", itemIds, PostgreSqlTypes.INTEGER))
                        .insert();
            }
            return findBlock(id).orElseThrow();
        });
    }

    /**
     * One block by its id.
     *
     * @param id the block
     * @return the block, or empty where there is none
     */
    public Optional<InventoryBlock> findBlock(int id) {
        return query(INVENTORY_BLOCK_SELECT + " WHERE b.id = :id;")
                .single(call().bind("id", id))
                .map(InventoryBlock.map())
                .first();
    }

    /**
     * The pieces the station's blocks name, with their names, read at once.
     *
     * @param stationId the station
     * @return the pieces by block id, in the order of their ids
     */
    public Map<Integer, List<BlockPiece>> findBlockPieces(int stationId) {
        return query("""
                        SELECT bi.block_id, ii.id AS item_id, ii.art_id, ii.name, ii.internal_id
                        FROM inventory_block_item bi
                        JOIN inventory_block b ON b.id = bi.block_id
                        JOIN inventory_item ii ON ii.id = bi.item_id
                        WHERE b.station_id = :station_id
                        ORDER BY bi.block_id, ii.id;""")
                .single(call().bind("station_id", stationId))
                .map(row -> new BlockPiece(
                        row.getInt("block_id"),
                        row.getInt("item_id"),
                        row.getObject("art_id", Integer.class),
                        row.getString("name"),
                        row.getString("internal_id")))
                .all()
                .stream()
                .collect(Collectors.groupingBy(BlockPiece::blockId, LinkedHashMap::new, Collectors.toList()));
    }

    public List<InventoryBlock> findBlocksByStation(int stationId) {
        return query(INVENTORY_BLOCK_SELECT + " WHERE b.station_id = :station_id ORDER BY b.block_from, b.id;")
                .single(call().bind("station_id", stationId))
                .map(InventoryBlock.map())
                .all();
    }

    /**
     * The blocks reserving gear for one date of an appointment: those for that date and those for the
     * appointment as a whole.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return the blocks, oldest first
     */
    public List<ReservedBlock> findBlocksOfEvent(int eventId, LocalDate date) {
        RowMapping<InventoryBlock> block = InventoryBlock.map();
        return query(INVENTORY_BLOCK_SELECT + " " + """
                 WHERE b.event_id = :event_id
                   AND (b.event_date IS NULL OR b.event_date = :event_date)
                 ORDER BY b.id;""")
                .single(call().bind("event_id", eventId).bind("event_date", date))
                .map(row -> new ReservedBlock(
                        block.map(row),
                        row.getObject("event_date", LocalDate.class),
                        row.getObject("need_id", Integer.class)))
                .all();
    }

    /**
     * Takes away one block reserving gear for an appointment, only through that appointment.
     *
     * @param blockId the block
     * @param eventId the appointment it has to reserve for
     * @return whether a block went
     */
    public boolean deleteBlockOfEvent(int blockId, int eventId) {
        return query("DELETE FROM inventory_block WHERE id = :id AND event_id = :event_id;")
                .single(call().bind("id", blockId).bind("event_id", eventId))
                .delete()
                .changed();
    }

    /**
     * Takes away every block reserving gear for an appointment, for all of its dates.
     *
     * @param eventId the appointment
     * @return how many blocks went
     */
    public int deleteBlocksOfEvent(int eventId) {
        return query("DELETE FROM inventory_block WHERE event_id = :event_id;")
                .single(call().bind("event_id", eventId))
                .delete()
                .rows();
    }

    /**
     * Takes away the blocks reserving gear for one date of an appointment. A block for the appointment as
     * a whole stays.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return how many blocks went
     */
    public int deleteBlocksOfEventDate(int eventId, LocalDate date) {
        return query("DELETE FROM inventory_block WHERE event_id = :event_id AND event_date = :event_date;")
                .single(call().bind("event_id", eventId).bind("event_date", date))
                .delete()
                .rows();
    }

    /**
     * Deletes a block of the given station. The station is part of the statement rather than
     * checked by the caller, so a block belonging to another station cannot be deleted however
     * this is called: a block is what holds equipment back from a partner, and one deleted
     * silently reopens the owning station's inventory.
     */
    public boolean deleteBlock(int id, int stationId) {
        return query("DELETE FROM inventory_block WHERE id = :id AND station_id = :station_id;")
                .single(call().bind("id", id).bind("station_id", stationId))
                .delete()
                .changed();
    }

    public List<InventoryBlock> findActiveBlocks(int stationId, LocalDate dateFrom, LocalDate dateTo) {
        return query(INVENTORY_BLOCK_SELECT + """
                 WHERE b.station_id = :station_id
                  AND b.block_from <= :date_to AND b.block_to >= :date_from
                ORDER BY b.block_from, b.id;""")
                .single(call().bind("station_id", stationId)
                        .bind("date_from", dateFrom)
                        .bind("date_to", dateTo))
                .map(InventoryBlock.map())
                .all();
    }

    /**
     * Turns the requests a station that moved away shared with stations of this instance into the
     * copies those stations keep of a request to a station on another instance.
     *
     * <p>Between two stations of one instance a request is one row both read; the moved station
     * took its own copy along. What stays here is the partner's copy, and it may no longer name
     * anything of the moved station's, whose rows here are a read-only remnant that will be deleted:
     * every line keeps its label, the lines and pieces of the moved station's gear, its needs, who
     * of it asked and for which appointment are let go, and its messages, which moved with it, go.
     *
     * @param movedStationUid the station that moved away
     * @return how many requests were turned into a partner's copy
     */
    public int leaveBehind(UUID movedStationUid) {
        query("""
                UPDATE lending_request_item ri
                SET label = coalesce((SELECT a.name FROM inventory_art a WHERE a.id = ri.art_id),
                                     (SELECT i.name FROM inventory_item i WHERE i.id = ri.item_id),
                                     (SELECT v.name FROM inventory v WHERE v.id = ri.inventory_id),
                                     '')
                WHERE ri.label = ''
                  AND ri.request_id IN (%s);""", LEFT_BEHIND_REQUESTS).single(moved(movedStationUid)).update();
        query("""
                DELETE FROM lending_request_item_assignment a
                USING lending_request_item ri, lending_request r
                WHERE a.request_item_id = ri.id
                  AND ri.request_id = r.id
                  AND r.owning_station_uid = :moved::uuid
                  AND r.id IN (%s);""", LEFT_BEHIND_REQUESTS).single(moved(movedStationUid)).delete();
        query("""
                UPDATE lending_request_item ri
                SET inventory_id = NULL, item_id = NULL, art_id = NULL
                FROM lending_request r
                WHERE r.id = ri.request_id
                  AND r.owning_station_uid = :moved::uuid
                  AND r.id IN (%s);""", LEFT_BEHIND_REQUESTS).single(moved(movedStationUid)).update();
        query("""
                UPDATE lending_request_item ri
                SET need_id = NULL
                FROM lending_request r
                WHERE r.id = ri.request_id
                  AND r.requesting_station_uid = :moved::uuid
                  AND r.id IN (%s);""", LEFT_BEHIND_REQUESTS).single(moved(movedStationUid)).update();
        query("""
                DELETE FROM lending_message
                WHERE sender_station_uid = :moved::uuid
                  AND request_id IN (%s);""", LEFT_BEHIND_REQUESTS).single(moved(movedStationUid)).delete();
        query("""
                UPDATE lending_request
                SET created_by = NULL, event_id = NULL, event_date = NULL
                WHERE requesting_station_uid = :moved::uuid
                  AND id IN (%s);""", LEFT_BEHIND_REQUESTS).single(moved(movedStationUid)).update();
        return count("SELECT count(*) AS cnt FROM (%s) left_behind;", moved(movedStationUid), LEFT_BEHIND_REQUESTS);
    }

    private static Call moved(UUID movedStationUid) {
        return call().bind("moved", movedStationUid, StandardValueConverter.UUID_STRING);
    }

    /**
     * Joins a line that arrived with a moved station into the line of the same position on the
     * request its partner keeps here: whatever the kept line leaves empty is taken from the arrived
     * one, the pieces set aside on the arrived line and the borrowed copies that came on it move over,
     * and the arrived line goes.
     *
     * @param arrivedLineId the line that arrived
     * @param keptLineId    the line it joins
     */
    public void joinLine(int arrivedLineId, int keptLineId) {
        query("""
                UPDATE lending_request_item kept
                SET inventory_id = coalesce(kept.inventory_id, arrived.inventory_id),
                    item_id      = coalesce(kept.item_id, arrived.item_id),
                    art_id       = coalesce(kept.art_id, arrived.art_id),
                    need_id      = coalesce(kept.need_id, arrived.need_id),
                    label        = coalesce(nullif(kept.label, ''), arrived.label)
                FROM lending_request_item arrived
                WHERE kept.id = :kept
                  AND arrived.id = :arrived;""").single(arrivedAndKept(arrivedLineId, keptLineId)).update();
        query("""
                INSERT INTO lending_request_item_assignment(request_item_id, item_id)
                SELECT :kept, item_id FROM lending_request_item_assignment WHERE request_item_id = :arrived
                ON CONFLICT (request_item_id, item_id) DO NOTHING;""").single(arrivedAndKept(arrivedLineId, keptLineId)).insert();
        query("UPDATE inventory_item SET loan_request_item_id = :kept WHERE loan_request_item_id = :arrived;")
                .single(arrivedAndKept(arrivedLineId, keptLineId))
                .update();
        query("DELETE FROM lending_request_item WHERE id = :arrived;")
                .single(call().bind("arrived", arrivedLineId))
                .delete();
    }

    private static Call arrivedAndKept(int arrivedId, int keptId) {
        return call().bind("arrived", arrivedId).bind("kept", keptId);
    }

    /**
     * Moves a line to another request, keeping everything it names.
     *
     * @param lineId    the line
     * @param requestId the request it belongs to from now on
     */
    public void moveLine(int lineId, int requestId) {
        query("UPDATE lending_request_item SET request_id = :request_id WHERE id = :id;")
                .single(call().bind("id", lineId).bind("request_id", requestId))
                .update();
    }

    /**
     * Joins a request that arrived with a moved station into the copy its partner keeps here: the
     * messages move over, whatever the kept request leaves empty is taken from the arrived one, and the
     * state changed later wins. The lines are joined before this, one by one.
     *
     * @param arrivedRequestId the request that arrived
     * @param keptRequestId    the request it joins
     */
    public void joinRequest(int arrivedRequestId, int keptRequestId) {
        query("UPDATE lending_message SET request_id = :kept WHERE request_id = :arrived;")
                .single(arrivedAndKept(arrivedRequestId, keptRequestId))
                .update();
        query("""
                UPDATE lending_request kept
                SET created_by = coalesce(kept.created_by, arrived.created_by),
                    event_id   = coalesce(kept.event_id, arrived.event_id),
                    event_date = coalesce(kept.event_date, arrived.event_date),
                    occasion   = coalesce(nullif(kept.occasion, ''), arrived.occasion),
                    status     = CASE WHEN arrived.updated_at > kept.updated_at THEN arrived.status ELSE kept.status END,
                    updated_at = greatest(kept.updated_at, arrived.updated_at)
                FROM lending_request arrived
                WHERE kept.id = :kept
                  AND arrived.id = :arrived;""").single(arrivedAndKept(arrivedRequestId, keptRequestId)).update();
        query("DELETE FROM lending_request WHERE id = :arrived;")
                .single(call().bind("arrived", arrivedRequestId))
                .delete();
    }

    /**
     * Names the stations of a request by their rows here wherever its gear named them only by uid,
     * now that both run on this instance: the borrowed copies name their owner, and the owner's
     * pieces with the partner name the partner holding them.
     *
     * @param requestId the request both stations share now
     */
    public void nameStationsHere(int requestId) {
        query("""
                UPDATE inventory_item ii
                SET owner_station_id = s.id
                FROM lending_request_item ri, lending_request r, station s
                WHERE ii.loan_request_item_id = ri.id
                  AND ri.request_id = r.id
                  AND r.id = :request_id
                  AND s.uid = r.owning_station_uid
                  AND s.moved_away_at IS NULL
                  AND ii.owner_station_id IS NULL;""").single(call().bind("request_id", requestId)).update();
        query("""
                UPDATE inventory_item ii
                SET custody_partner_station_id = s.id
                FROM lending_request_item_assignment a, lending_request_item ri,
                     lending_request r, station s
                WHERE a.item_id = ii.id
                  AND a.request_item_id = ri.id
                  AND ri.request_id = r.id
                  AND r.id = :request_id
                  AND s.uid = r.requesting_station_uid
                  AND s.moved_away_at IS NULL
                  AND ii.custody = 'WITH_PARTNER'
                  AND ii.custody_partner_station_id IS NULL;""").single(call().bind("request_id", requestId)).update();
    }

    public int countActionableRequests(UUID stationUid) {
        return count("""
                SELECT count(*) AS cnt FROM lending_request
                WHERE owning_station_uid = :station_uid::uuid AND status = 'REQUESTED';""", call().bind("station_uid", stationUid, StandardValueConverter.UUID_STRING));
    }

    /**
     * The address a loan's invoice goes to.
     *
     * @param requestId the loan
     * @return the address, empty until known
     */
    public Optional<String> billingAddress(int requestId) {
        return query("SELECT billing_address FROM lending_request WHERE id = :id;")
                .single(call().bind("id", requestId))
                .map(row -> Optional.ofNullable(row.getString("billing_address")))
                .first()
                .flatMap(found -> found);
    }

    /**
     * Writes the address a loan's invoice goes to.
     *
     * @param requestId the loan
     * @param address   the address, or {@code null} to forget it
     */
    public void setBillingAddress(int requestId, @Nullable String address) {
        query("UPDATE lending_request SET billing_address = :address WHERE id = :id;")
                .single(call().bind("id", requestId).bind("address", address))
                .update();
    }

    /**
     * Locks a loan for the rest of the transaction, so changes to its charges and its invoice wait for each other.
     *
     * @param requestId the loan
     */
    public void lockRequest(int requestId) {
        query("SELECT id FROM lending_request WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", requestId))
                .map(row -> row.getInt("id"))
                .first();
    }
}
