/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.entity;

import dev.chojo.ember.feature.station.entity.StationModule;

/** Where a mail rule files the attachments it takes. */
public enum MailRuleTarget {
    /** Into the document store, as documents. */
    DOCUMENTS(StationModule.DOCUMENTS),
    /** Into the finance inbox, as invoices waiting to be checked. */
    FINANCE_INBOX(StationModule.FINANCE);

    private final StationModule module;

    MailRuleTarget(StationModule module) {
        this.module = module;
    }

    /**
     * The module a station needs for a rule of this target to file anything.
     *
     * @return the module
     */
    public StationModule module() {
        return module;
    }
}
