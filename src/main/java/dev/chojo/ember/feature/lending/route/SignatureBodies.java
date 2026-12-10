/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.route;

import dev.chojo.ember.api.refusal.DocumentRefusal;
import dev.chojo.ember.feature.signing.service.SignatureImages;
import io.javalin.http.Context;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Reads the body of a request that carries a drawn signature, up to the largest picture a signature may be in Base64
 * with room for the rest of the body. The server reads a body only up to a megabyte, which a photographed signature
 * easily passes.
 */
final class SignatureBodies {
    /** The largest body taken: the largest picture in Base64 and some room for the other fields. */
    static final int MAX_BYTES = (SignatureImages.MAX_BYTES + 2) / 3 * 4 + 64 * 1024;

    private SignatureBodies() {}

    /**
     * @param ctx  the request
     * @param type what the body is read into
     * @param <T>  the body's type
     * @return the body
     * @throws dev.chojo.ember.api.refusal.RefusalResponse with {@code SIGNATURE_IMAGE_TOO_LARGE} for a body over
     *                                                     {@link #MAX_BYTES}
     */
    static <T> T read(Context ctx, Class<T> type) {
        byte[] raw;
        try (InputStream content = ctx.bodyInputStream()) {
            raw = content.readNBytes(MAX_BYTES + 1);
        } catch (IOException e) {
            throw new UncheckedIOException("The signature could not be read", e);
        }
        if (raw.length > MAX_BYTES) throw DocumentRefusal.SIGNATURE_IMAGE_TOO_LARGE.raise();
        return ctx.jsonMapper().fromJsonString(new String(raw, StandardCharsets.UTF_8), type);
    }
}
