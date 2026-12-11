/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api;

import dev.chojo.ember.api.refusal.GeneralRefusal;
import dev.chojo.ember.api.refusal.Refusal;
import io.javalin.http.Context;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

/**
 * Shared helpers for route handlers, factoring out the boilerplate that otherwise
 * repeats across nearly every endpoint: reading an integer path parameter and
 * loading a station-scoped entity while enforcing that it belongs to the caller's
 * station.
 */
public final class RouteSupport {
    private RouteSupport() {}

    /**
     * Reads an integer path parameter, throwing the framework's validation error when
     * it is missing or not an integer.
     */
    public static int pathInt(Context ctx, String name) {
        return ctx.pathParamAsClass(name, Integer.class).get();
    }

    /**
     * Reads a UUID path parameter. Answers {@code 404} when the value is not a valid UUID -
     * a malformed identifier can never address an existing resource, and this avoids
     * leaking whether the parameter format alone was the problem.
     */
    public static UUID pathUuid(Context ctx, String name) {
        try {
            return UUID.fromString(ctx.pathParam(name));
        } catch (IllegalArgumentException e) {
            throw GeneralRefusal.ADDRESS_NOT_AN_IDENTIFIER.raise();
        }
    }

    /**
     * Shortcut for resolving the caller's session, so handlers read as
     * {@code session(ctx).stationId()} instead of repeating the static factory call.
     */
    public static UserSession session(Context ctx) {
        return UserSession.from(ctx);
    }

    /**
     * Confirms an already-loaded entity's owning station matches the caller's, answering
     * {@code 404} on mismatch so cross-station resource existence is not revealed. For
     * helpers that hold the entity and session directly, where
     * {@link #requireOwnedOrNotFound} does not fit.
     */
    public static void requireSameStation(UserSession session, int entityStationId) {
        Integer stationId = session.stationId();
        if (stationId == null || entityStationId != stationId) {
            throw GeneralRefusal.NOT_YOURS_TO_OPEN.raise();
        }
    }

    /**
     * Loads an entity by id and confirms it belongs to the caller's station, returning it.
     *
     * <p>A missing entity and one belonging to another station answer the same {@code 404}. The
     * variant that answered {@code 403} on a mismatch is gone: it showed a caller that the id exists
     * somewhere on the instance, which is the one thing an ownership check is meant not to reveal, and
     * having both meant the weaker one was picked by whoever wrote the handler next.
     *
     * @param finder    the repository/service lookup for the entity type
     * @param stationOf extracts the owning station id from the entity
     */
    public static <T> T requireOwnedOrNotFound(
            Context ctx, int id, IntFunction<Optional<T>> finder, ToIntFunction<T> stationOf) {
        T entity = finder.apply(id).orElseThrow(GeneralRefusal.NOT_HERE_OR_NOT_YOURS::raise);
        Integer stationId = UserSession.from(ctx).stationId();
        if (stationId == null || stationOf.applyAsInt(entity) != stationId) {
            throw GeneralRefusal.NOT_HERE_OR_NOT_YOURS.raise();
        }
        return entity;
    }

    /**
     * A whole number the query may name.
     *
     * @param ctx     the request
     * @param name    the query parameter
     * @param refusal what a value that is no whole number is refused with
     * @return the number, or null where the query leaves it out or blank
     */
    public static @Nullable Integer queryInt(Context ctx, String name, Refusal refusal) {
        String value = ctx.queryParam(name);
        if (value == null || value.isBlank()) return null;
        try {
            return Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw refusal.raise();
        }
    }

    /**
     * A whole number the query may name, as a long.
     *
     * @param ctx     the request
     * @param name    the query parameter
     * @param refusal what a value that is no whole number is refused with
     * @return the number, or null where the query leaves it out or blank
     */
    public static @Nullable Long queryLong(Context ctx, String name, Refusal refusal) {
        String value = ctx.queryParam(name);
        if (value == null || value.isBlank()) return null;
        try {
            return Long.parseLong(value.strip());
        } catch (NumberFormatException e) {
            throw refusal.raise();
        }
    }
}
