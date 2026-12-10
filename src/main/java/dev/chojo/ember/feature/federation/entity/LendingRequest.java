/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import de.chojo.sadu.mapper.rowmapper.RowMapping;
import de.chojo.sadu.queries.converter.StandardValueConverter;
import dev.chojo.ember.feature.lending.entity.BorrowerKind;
import org.jspecify.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * A loan of the lending station's gear, from the request through handing over to the return.
 *
 * <p>The borrower is another station, a member of the lending station or a guest ({@link BorrowerKind}).
 * Between stations the peer columns ({@code requestingStationUid}, {@code owningStationUid}) carry the
 * stations' stable UUIDs rather than local integer ids, so a request still resolves correctly after one
 * or both stations have moved to a different Ember instance. A station is resolved local by
 * {@code SELECT 1 FROM station WHERE uid = ?}; if no row matches, the station lives on a remote
 * instance reached via {@code federation_partner}. A loan to a member or a guest has no requesting
 * station: it names the borrower by id and keeps a copy of their name, which outlives the borrower.
 *
 * <p>What the request is for travels as {@code occasion}, a copy of the appointment's name taken when
 * it was sent, and never as a link. Why a request is being made is the question that decides a yes,
 * and a title plus a window answers it; everything else on an appointment, the sign-ups, the fields
 * and the description, is no business of another station and may be restricted in the first place.
 * The appointment itself is named only at the requesting station, for counting what a need has.
 *
 * <p>A request between stations on two instances is kept on both of them, and the two copies know
 * each other by {@code uid}. Between two stations of one instance there is one row, which both read.
 *
 * @param requestingStationUid the borrowing station, or {@code null} for a loan to a member or a guest
 * @param eventId              the appointment at the requesting station, or {@code null}
 * @param eventDate            the date of that appointment, or {@code null}
 * @param occasion             what the request is for, as the owning station reads it
 * @param uid                  the identity the request carries between the two stations
 * @param borrowerKind         who borrows
 * @param borrowerMemberId     the borrowing member, or {@code null} for other loans and once the member is gone
 * @param borrowerGuestId      the borrowing guest, or {@code null} for other loans and once the guest is gone
 * @param borrowerName         the member's or guest's name as copied for the loan, or {@code null} for a station
 * @param estimateCents        the non-binding price of the loan in cents, or {@code null} where none applies
 */
public record LendingRequest(
        int id,
        @Nullable UUID requestingStationUid,
        UUID owningStationUid,
        LendingStatus status,
        LocalDate requestedDateFrom,
        LocalDate requestedDateTo,
        @Nullable Integer createdBy,
        Instant createdAt,
        Instant updatedAt,
        @Nullable Integer eventId,
        @Nullable LocalDate eventDate,
        String occasion,
        UUID uid,
        BorrowerKind borrowerKind,
        @Nullable Integer borrowerMemberId,
        @Nullable Integer borrowerGuestId,
        @Nullable String borrowerName,
        @Nullable Integer estimateCents) {

    /**
     * A loan between two stations whose identity between them does not matter to the caller, which
     * gets a fresh one.
     */
    public LendingRequest(
            int id,
            UUID requestingStationUid,
            UUID owningStationUid,
            LendingStatus status,
            LocalDate requestedDateFrom,
            LocalDate requestedDateTo,
            @Nullable Integer createdBy,
            Instant createdAt,
            Instant updatedAt,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            String occasion) {
        this(
                id,
                requestingStationUid,
                owningStationUid,
                status,
                requestedDateFrom,
                requestedDateTo,
                createdBy,
                createdAt,
                updatedAt,
                eventId,
                eventDate,
                occasion,
                UUID.randomUUID());
    }

    /** A loan between two stations under the identity both copies share. */
    public LendingRequest(
            int id,
            UUID requestingStationUid,
            UUID owningStationUid,
            LendingStatus status,
            LocalDate requestedDateFrom,
            LocalDate requestedDateTo,
            @Nullable Integer createdBy,
            Instant createdAt,
            Instant updatedAt,
            @Nullable Integer eventId,
            @Nullable LocalDate eventDate,
            String occasion,
            UUID uid) {
        this(
                id,
                requestingStationUid,
                owningStationUid,
                status,
                requestedDateFrom,
                requestedDateTo,
                createdBy,
                createdAt,
                updatedAt,
                eventId,
                eventDate,
                occasion,
                uid,
                BorrowerKind.STATION,
                null,
                null,
                null,
                null);
    }

    /**
     * Whether another station borrows, which is the only kind of loan partners and the transport ever
     * see.
     *
     * @return true for a loan between two stations
     */
    @JsonIgnore
    public boolean isStationLoan() {
        return borrowerKind == BorrowerKind.STATION;
    }

    /**
     * Whether the given station is one of the stations the request is between.
     *
     * @param stationUid the station
     * @return true for the borrowing and the lending station; a loan to a member or a guest has only
     * the lending one
     */
    public boolean isParty(UUID stationUid) {
        return stationUid.equals(requestingStationUid) || owningStationUid.equals(stationUid);
    }

    /**
     * The station on the other side of the request from the given one.
     *
     * @param stationUid one of the stations of the request
     * @return the other one, or {@code null} where no station is on the other side: a loan to a member or
     * a guest, seen from the lending station
     */
    public @Nullable UUID otherParty(UUID stationUid) {
        return stationUid.equals(requestingStationUid) ? owningStationUid : requestingStationUid;
    }

    public static RowMapping<LendingRequest> map() {
        return row -> new LendingRequest(
                row.getInt("id"),
                row.get("requesting_station_uid", StandardValueConverter.UUID_STRING),
                row.get("owning_station_uid", StandardValueConverter.UUID_STRING),
                row.getEnum("status", LendingStatus.class),
                row.getObject("requested_date_from", LocalDate.class),
                row.getObject("requested_date_to", LocalDate.class),
                row.getObject("created_by", Integer.class),
                row.get("created_at", INSTANT_TIMESTAMP),
                row.get("updated_at", INSTANT_TIMESTAMP),
                row.getObject("event_id", Integer.class),
                row.getObject("event_date", LocalDate.class),
                row.getString("occasion"),
                row.get("uid", StandardValueConverter.UUID_STRING),
                row.getEnum("borrower_kind", BorrowerKind.class),
                row.getObject("borrower_member_id", Integer.class),
                row.getObject("borrower_guest_id", Integer.class),
                row.getString("borrower_name"),
                row.getObject("estimate_cents", Integer.class));
    }
}
