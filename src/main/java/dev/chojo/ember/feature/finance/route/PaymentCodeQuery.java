/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.route;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import io.javalin.http.Context;
import org.jspecify.annotations.Nullable;

/** What the routes drawing a payment code read from the query: the amount asked for. */
final class PaymentCodeQuery {
    private PaymentCodeQuery() {}

    /**
     * The amount a payment code is drawn over.
     *
     * @param ctx the request
     * @return the amount in euro cents, null where the query leaves it out
     */
    static @Nullable Long amountOf(Context ctx) {
        String amount = ctx.queryParam("amountCents");
        if (amount == null || amount.isBlank()) return null;
        try {
            return Long.parseLong(amount.strip());
        } catch (NumberFormatException e) {
            throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        }
    }
}
