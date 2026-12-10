/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.feature.lending.entity.LendingAudience;
import io.javalin.http.Context;

/** The lending level a call is about, read from its {@code audience} query parameter. */
final class LendingAudienceParam {
    private LendingAudienceParam() {}

    /**
     * The level of a call, partners where the parameter is missing.
     *
     * @param ctx the call
     * @return the level
     * @throws dev.chojo.ember.api.refusal.RefusalResponse for a value that is no level
     */
    static LendingAudience of(Context ctx) {
        String value = ctx.queryParam("audience");
        if (value == null || value.isBlank()) return LendingAudience.PARTNERS;
        try {
            return LendingAudience.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw FederationRefusal.LENDING_AUDIENCE_UNKNOWN.raise();
        }
    }

    /**
     * The level of a call that has to name one.
     *
     * @param ctx the call
     * @return the level
     * @throws dev.chojo.ember.api.refusal.RefusalResponse where the parameter is missing or no level
     */
    static LendingAudience required(Context ctx) {
        String value = ctx.queryParam("audience");
        if (value == null || value.isBlank()) throw FederationRefusal.LENDING_AUDIENCE_UNKNOWN.raise();
        return of(ctx);
    }
}
