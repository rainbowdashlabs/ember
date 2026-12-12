/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.federation.entity.LendingStatus;
import dev.chojo.ember.feature.lending.entity.LendingGuest;
import dev.chojo.ember.feature.lending.entity.LoanBorrower;
import dev.chojo.ember.feature.lending.entity.PendingRental;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The guests of a station's public rental and their requests waiting for a confirmation: a guest asking again keeps
 * their row, a guest is deleted only while no loan of theirs runs, and a waiting request counts only while it can
 * still be confirmed.
 */
class LendingGuestRepositoryTest extends RepositoryTestBase {

    private static final LendingGuestRepository GUESTS = new LendingGuestRepository();
    private static final LendingRepository LENDING = new LendingRepository();

    private static Station station;

    @BeforeAll
    static void setup() {
        station = stationRepo.create("LendingGuests");
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
    }

    private static String mail() {
        return "guest-" + UUID.randomUUID() + "@example.org";
    }

    private static PendingRental pending(String mail) {
        return new PendingRental(
                0,
                station.id(),
                "Gast",
                mail,
                null,
                "[]",
                "[]",
                LocalDate.of(2027, 5, 1),
                LocalDate.of(2027, 5, 2),
                "Sommerfest",
                null,
                Instant.now(),
                null,
                null,
                null,
                Instant.now(),
                null);
    }

    private static int loanOf(LendingGuest guest, LendingStatus status) {
        var loan = LENDING.createBorrowerLoan(
                station.uid(),
                new LoanBorrower.Guest(guest.id(), guest.name()),
                LocalDate.of(2027, 5, 1),
                LocalDate.of(2027, 5, 2),
                null,
                "",
                null);
        LENDING.updateRequestStatus(loan.id(), status);
        return loan.id();
    }

    private static void ageGuest(LendingGuest guest, int days) {
        query("UPDATE lending_guest SET last_used_at = now() - make_interval(days => :days) WHERE id = :id;")
                .single(call().bind("days", days).bind("id", guest.id()))
                .update();
        query("UPDATE lending_request SET updated_at = now() - make_interval(days => :days)"
                        + " WHERE borrower_guest_id = :id;")
                .single(call().bind("days", days).bind("id", guest.id()))
                .update();
    }

    /**
     * A guest asking again with the same address in another case keeps their row and confirmation, takes the new
     * name, and keeps the phone number and answers they left out this time.
     */
    @Test
    void aGuestAskingAgainKeepsTheirRow() {
        String mail = mail();
        var first = GUESTS.saveConfirmed(station.id(), "Erika", mail, "0170 1", "[\"Ja\"]");
        var again = GUESTS.saveConfirmed(station.id(), " Erika Muster ", mail.toUpperCase(), null, "[]");

        assertEquals(first.id(), again.id());
        assertEquals("Erika Muster", again.name());
        assertEquals("0170 1", again.phone());
        assertEquals("[\"Ja\"]", again.answers());
        assertEquals(first.mailConfirmedAt(), again.mailConfirmedAt());
        assertEquals(
                first.id(),
                GUESTS.findByMail(station.id(), mail.toUpperCase())
                        .orElseThrow()
                        .id());
        assertEquals("Erika Muster", GUESTS.findById(first.id()).orElseThrow().name());
        assertTrue(GUESTS.findByStation(station.id()).stream().anyMatch(guest -> guest.id() == first.id()));
        assertTrue(GUESTS.findByMail(station.id(), mail()).isEmpty());
    }

    /** A guest with a loan that still runs is neither deleted at their wish nor by the retention. */
    @Test
    void aGuestWithARunningLoanStays() {
        var guest = GUESTS.saveConfirmed(station.id(), "Laufend", mail(), null, "[]");
        int loan = loanOf(guest, LendingStatus.LENT);
        ageGuest(guest, 400);

        assertTrue(GUESTS.hasRunningLoan(guest.id()));
        assertFalse(GUESTS.deleteNow(guest.id()));
        GUESTS.deleteExpired(30);
        assertTrue(GUESTS.findById(guest.id()).isPresent());

        LENDING.updateRequestStatus(loan, LendingStatus.RETURNED);
        assertFalse(GUESTS.hasRunningLoan(guest.id()));
    }

    /**
     * Deleting a guest at their own wish takes their waiting requests with them and empties what their loans kept of
     * them beyond the name.
     */
    @Test
    void aGuestDeletedAtTheirWishTakesTheirWaitingRequests() {
        String mail = mail();
        var guest = GUESTS.saveConfirmed(station.id(), "Weg", mail, null, "[]");
        int loan = loanOf(guest, LendingStatus.RETURNED);
        assertTrue(GUESTS.createPending(pending(mail), "hash-" + UUID.randomUUID(), 3, 24));

        assertTrue(GUESTS.deleteNow(guest.id()));

        assertTrue(GUESTS.findById(guest.id()).isEmpty());
        assertEquals(0, GUESTS.countPending(station.id(), mail, 24));
        assertEquals("", LENDING.findRequestById(loan).orElseThrow().occasion());
        assertFalse(GUESTS.deleteNow(guest.id()));
    }

    /** The retention deletes a guest whose last loan ended longer ago than kept, and keeps a recent one. */
    @Test
    void theRetentionDeletesGuestsPastTheirTime() {
        var old = GUESTS.saveConfirmed(station.id(), "Alt", mail(), null, "[]");
        loanOf(old, LendingStatus.RETURNED);
        ageGuest(old, 400);
        var recent = GUESTS.saveConfirmed(station.id(), "Neu", mail(), null, "[]");

        assertTrue(GUESTS.deleteExpired(365) >= 1);

        assertTrue(GUESTS.findById(old.id()).isEmpty());
        assertTrue(GUESTS.findById(recent.id()).isPresent());
    }

    /**
     * A waiting request is kept up to the limit per address, found by its link while it can be confirmed, removed
     * once taken, and swept once too old.
     */
    @Test
    void waitingRequestsCountUpToTheirLimit() {
        String mail = mail();
        String hash = "hash-" + UUID.randomUUID();
        assertTrue(GUESTS.createPending(pending(mail), hash, 2, 24));
        assertTrue(GUESTS.createPending(pending(mail.toUpperCase()), "hash-" + UUID.randomUUID(), 2, 24));
        assertFalse(GUESTS.createPending(pending(mail), "hash-" + UUID.randomUUID(), 2, 24));
        assertEquals(2, GUESTS.countPending(station.id(), mail, 24));

        var found = GUESTS.findPending(hash, 24).orElseThrow();
        assertEquals("Sommerfest", found.occasion());
        assertTrue(GUESTS.deletePending(found.id()));
        assertFalse(GUESTS.deletePending(found.id()));
        assertTrue(GUESTS.findPending(hash, 24).isEmpty());

        query(
                        "UPDATE lending_guest_pending SET created_at = now() - INTERVAL '3 days' WHERE lower(mail) = lower(:mail);")
                .single(call().bind("mail", mail))
                .update();
        assertEquals(0, GUESTS.countPending(station.id(), mail, 24));
        assertTrue(GUESTS.deleteUnconfirmed(24) >= 1);
        assertEquals(0, GUESTS.countPending(station.id(), mail, 1000));
    }
}
