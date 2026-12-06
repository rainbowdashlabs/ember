/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.transport;

import dev.chojo.ember.api.refusal.BodyRefusal;
import dev.chojo.ember.feature.federation.contract.Acting;
import io.javalin.http.Context;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The body of a federation request, read once and kept on the request. Files travel between stations inside the
 * body as base64, up to 10 MB each, so a body may run to 16 MB here, well above the megabyte every other route reads.
 * The signature check reads it first, and the endpoint parses the same bytes.
 */
public final class FederationBodies {
    /** The largest body a federation request carries. */
    public static final int MAX_BYTES = 16 * 1024 * 1024;

    private static final String ATTRIBUTE = "ember.federation.body";

    private FederationBodies() {}

    /**
     * The body of a federation request as text, read from the stream the first time and kept for later.
     *
     * @param ctx the request
     * @return the body, empty for none
     */
    public static String text(Context ctx) {
        String kept = ctx.attribute(ATTRIBUTE);
        if (kept != null) return kept;
        byte[] raw;
        try (InputStream content = ctx.bodyInputStream()) {
            raw = content.readNBytes(MAX_BYTES + 1);
        } catch (IOException e) {
            throw new UncheckedIOException("The federation request body could not be read", e);
        }
        if (raw.length > MAX_BYTES) throw BodyRefusal.BODY_TOO_LARGE.raise();
        String body = new String(raw, StandardCharsets.UTF_8);
        ctx.attribute(ATTRIBUTE, body);
        return body;
    }

    /**
     * The body of a federation request read as a type, from the bytes the signature check kept.
     *
     * @param ctx  the request
     * @param type what the body holds
     * @param <T>  the type
     * @return the body
     */
    public static <T> T parse(Context ctx, Class<T> type) {
        return ctx.jsonMapper().fromJsonString(text(ctx), type);
    }

    /**
     * The body of a federation request made on behalf of a person, read as {@link Acting} of a type.
     *
     * @param ctx  the request
     * @param type what the envelope carries
     * @return the envelope
     */
    public static Acting<?> parseActing(Context ctx, Class<?> type) {
        return ctx.jsonMapper().fromJsonString(text(ctx), Acting.typeOf(type));
    }
}
