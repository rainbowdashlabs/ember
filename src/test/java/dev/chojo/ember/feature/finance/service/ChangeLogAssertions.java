/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.members.entity.NameParts;

import java.util.Map;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Checks on the finance change log shared by the finance service tests. */
final class ChangeLogAssertions {
    private static final FinanceChangeRepository changes = new FinanceChangeRepository();

    private ChangeLogAssertions() {}

    /**
     * Asserts that a removed booking lives on in the change log as one full copy, recorded by the member named.
     *
     * @param booking    the booking as it was before its removal
     * @param memberName the name of the member who removed it
     * @return the entry
     */
    static FinanceChange assertDeletedCopy(FinanceBooking booking, String memberName) {
        var deleted = changes.ofSubject(booking.stationId(), ChangeSubject.BOOKING, booking.id()).stream()
                .filter(change -> change.action() == ChangeAction.DELETED)
                .toList();
        assertEquals(1, deleted.size(), deleted::toString);
        var entry = deleted.getFirst();
        assertEquals(Integer.valueOf(booking.accountId()), entry.accountId());
        assertEquals(Integer.valueOf(booking.year()), entry.bookingYear());
        assertEquals(Integer.valueOf(booking.number()), entry.bookingNumber());
        assertEquals(ChangeActorKind.MEMBER, entry.actorKind());
        assertEquals(memberName, entry.actorName());
        assertNull(entry.after());
        var before = Objects.requireNonNull(entry.before());
        assertEquals(booking.year(), number(before, "year"));
        assertEquals(booking.number(), number(before, "number"));
        assertEquals(booking.amountCents(), number(before, "amountCents"));
        assertEquals(booking.bookedOn().toString(), before.get("bookedOn"));
        assertEquals(booking.purpose(), before.get("purpose"));
        assertNotNull(before.get("category"));
        assertNotNull(before.get("fund"));
        return entry;
    }

    /**
     * The name the change log records for whoever acts in a session: the account they signed in with, in the form that
     * shows who somebody is.
     *
     * @param session the session
     * @return the name
     */
    static String actorName(StationSession session) {
        return NameParts.of(session.user().account()).identified();
    }

    /**
     * A whole number field of an entry, read the same however the stored JSON gave it back.
     *
     * @param fields the fields
     * @param name   the field
     * @return the number
     */
    static long number(Map<String, Object> fields, String name) {
        return ((Number) Objects.requireNonNull(fields.get(name), name)).longValue();
    }
}
