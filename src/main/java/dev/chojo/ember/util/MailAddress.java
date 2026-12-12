/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import dev.chojo.ember.api.refusal.Refusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.jspecify.annotations.Nullable;

/**
 * The check an address gets before a relay is asked to carry a message to it.
 *
 * <p>Deliberately shallow: whether an address exists is something only the receiving side knows,
 * and a stricter pattern would refuse addresses that are perfectly valid. This catches the typo
 * and the empty field, and leaves the rest to the provider.
 *
 * <p>{@link #isValid(String)} is the strict check for an address Ember sends to on its own, where nobody is there to
 * correct a typo the relay would bounce.
 */
public final class MailAddress {
    /** The longest address the mail standard allows. */
    public static final int LIMIT = 254;

    private MailAddress() {}

    /**
     * Whether an address is one mail can go to: a single address in the strict form of the mail standard.
     *
     * @param address the address, or null
     * @return true for a single, complete address
     */
    public static boolean isValid(@Nullable String address) {
        if (address == null || address.isBlank() || address.length() > LIMIT) return false;
        try {
            new InternetAddress(address, true).validate();
            return address.contains("@");
        } catch (AddressException e) {
            return false;
        }
    }

    /**
     * Returns the address with surrounding space removed.
     *
     * @param value   the address as it was typed
     * @param refusal what the caller refuses with when the value is no address, naming the value
     * @return the address, trimmed
     * @throws RefusalResponse when the value is plainly not an address
     */
    public static String require(String value, Refusal refusal) {
        String trimmed = value == null ? "" : value.trim();
        int at = trimmed.indexOf('@');
        if (at <= 0 || at == trimmed.length() - 1 || trimmed.contains(" ")) {
            throw refusal.raise(trimmed);
        }
        return trimmed;
    }
}
