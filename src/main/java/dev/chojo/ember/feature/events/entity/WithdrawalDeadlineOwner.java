/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.entity;

/** What a withdrawal deadline belongs to, and the column of its table that names it. */
public enum WithdrawalDeadlineOwner {
    /** An appointment, every date of it. */
    EVENT("event_id"),
    /** An event group, placed before its first part. */
    EVENT_GROUP("event_group_id"),
    /** A template, whose appointments start with the rule. */
    TEMPLATE("event_template_id");

    private final String column;

    WithdrawalDeadlineOwner(String column) {
        this.column = column;
    }

    /** The column of {@code event_withdrawal_deadline} that names the owner. */
    public String column() {
        return column;
    }
}
