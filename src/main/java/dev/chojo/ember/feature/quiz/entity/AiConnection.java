/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

/**
 * What a call to an AI vendor is made with: the vendor, the key picked for the caller and the model resolved for
 * the station.
 *
 * @param vendor the vendor called
 * @param apiKey the caller's own key, or the station's when the caller has none
 * @param model  the model asked for, the station's chosen one, or the vendor's default
 */
public record AiConnection(AiVendor vendor, String apiKey, String model) {
    @Override
    public String toString() {
        return "AiConnection{vendor=" + vendor + ", model=" + model + '}';
    }
}
