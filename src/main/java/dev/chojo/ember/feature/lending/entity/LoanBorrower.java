/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

/**
 * The member or guest a loan is opened for. A loan to a station is opened through the station's
 * request instead, since it names a station and may travel to another instance.
 */
public sealed interface LoanBorrower {

    /** The kind of borrower, never {@link BorrowerKind#STATION}. */
    BorrowerKind kind();

    /** The borrower's name, copied onto the loan for its history. */
    String name();

    /**
     * A member of the lending station.
     *
     * @param memberId the member
     * @param name     what the member is called now
     */
    record Member(int memberId, String name) implements LoanBorrower {
        @Override
        public BorrowerKind kind() {
            return BorrowerKind.MEMBER;
        }
    }

    /**
     * Somebody from outside.
     *
     * @param guestId the guest
     * @param name    what the guest gave as their name
     */
    record Guest(int guestId, String name) implements LoanBorrower {
        @Override
        public BorrowerKind kind() {
            return BorrowerKind.GUEST;
        }
    }
}
