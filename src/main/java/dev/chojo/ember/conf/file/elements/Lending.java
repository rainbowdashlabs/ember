/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.conf.file.elements;

import dev.chojo.ocular.override.Env;
import dev.chojo.ocular.override.Overwrite;
import dev.chojo.ocular.override.OverwritePrefix;

@SuppressWarnings({"FieldCanBeLocal", "FieldMayBeFinal", "CanBeFinal"})
@OverwritePrefix("LENDING")
public class Lending {

    private static final int MIN_GUEST_RETENTION_DAYS = 1;
    private static final int MAX_GUEST_RETENTION_DAYS = 3650;

    /**
     * How many days a guest and the answers they gave are kept after their last loan was closed, declined or
     * withdrawn. A station may keep them for fewer days, never for more. Read as at least one day and at most ten
     * years.
     */
    @Overwrite(env = @Env)
    private int guestRetentionDays = 180;

    public int guestRetentionDays() {
        return Math.clamp(guestRetentionDays, MIN_GUEST_RETENTION_DAYS, MAX_GUEST_RETENTION_DAYS);
    }

    @Override
    public String toString() {
        return "Lending{guestRetentionDays=" + guestRetentionDays() + '}';
    }
}
