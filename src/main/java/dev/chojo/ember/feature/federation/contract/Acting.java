/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.federation.contract;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;

/**
 * The body of a federation call made on behalf of a person on the calling station, as an endpoint marked
 * {@link FederationEndpoint#withActor()} takes it. The serving station records who acted from it.
 *
 * @param actor the person on the calling station
 * @param body  what the call carries, null for an endpoint that takes nothing besides the person
 * @param <T>   the type of what the call carries
 */
public record Acting<T>(FederationActor actor, @Nullable T body) {

    /**
     * The generic type of an envelope carrying a body of the given type, as a JSON mapper reads it.
     *
     * @param body the type of what the call carries
     * @return {@code Acting<body>}
     */
    public static Type typeOf(Class<?> body) {
        return new Of(body);
    }

    private record Of(Class<?> body) implements ParameterizedType {
        @Override
        public Type[] getActualTypeArguments() {
            return new Type[] {body};
        }

        @Override
        public Type getRawType() {
            return Acting.class;
        }

        @Override
        public @Nullable Type getOwnerType() {
            return null;
        }
    }
}
