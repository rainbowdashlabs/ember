/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api.refusal;

import io.javalin.http.HttpStatus;

/**
 * The named refusals of {@link Refusal.Area#FINANCE}: holders, accounts, bookings and invoices.
 *
 * <p>A new refusal of this area goes at the end with the next free number, which is one above
 * the highest number here and in {@link RetiredRefusals}.
 */
public enum FinanceRefusal implements Refusal {
    /** A holder that is not at this station, or not at all. */
    HOLDER_NOT_HERE(1, HttpStatus.NOT_FOUND, "That holder is not here"),

    /** A holder saved without a name. */
    HOLDER_NAME_MISSING(2, HttpStatus.BAD_REQUEST, "A holder needs a name"),

    /** A holder removed while accounts still belong to it. */
    HOLDER_STILL_HOLDS_ACCOUNTS(3, HttpStatus.CONFLICT, "Accounts still belong to this holder, so it was not removed"),

    /** An account that is not at this station, or that the reader may not see. */
    ACCOUNT_NOT_HERE(4, HttpStatus.NOT_FOUND, "That account is not here"),

    /** An account saved without a name. */
    ACCOUNT_NAME_MISSING(5, HttpStatus.BAD_REQUEST, "An account needs a name"),

    /** An account given a holder of another station, or one that does not exist. */
    ACCOUNT_HOLDER_NOT_HERE(6, HttpStatus.BAD_REQUEST, "The holder chosen for the account is not here"),

    /** An IBAN that is not one, or whose check digits do not fit. */
    IBAN_NOT_VALID(7, HttpStatus.BAD_REQUEST, "That is not a valid IBAN"),

    /** Bookkeepers or viewers naming a group, tag or member of another station. */
    ACCOUNT_AUDIENCE_ELSEWHERE(
            8, HttpStatus.BAD_REQUEST, "The people chosen for the account are not all of this station"),

    /** A booking or payment on an account the reader only reads. */
    ACCOUNT_NOT_BOOKED_BY_YOU(9, HttpStatus.FORBIDDEN, "You read this account but do not keep its books"),

    /** An account saved without saying what kind of account it is. */
    ACCOUNT_KIND_MISSING(10, HttpStatus.BAD_REQUEST, "An account needs a kind");

    private final Definition definition;

    FinanceRefusal(int number, HttpStatus status, String message) {
        this.definition = new Definition(Area.FINANCE, number, status, message);
    }

    @Override
    public Definition definition() {
        return definition;
    }
}
