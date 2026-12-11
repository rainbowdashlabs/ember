/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mail.entity;

/** The step of a reimbursement a plain mail reports to a member who left while it ran. */
public enum ReimbursementMailStep {
    /** It was approved and waits to be paid out. */
    APPROVED("reimbursement-approved"),
    /** It was paid out. */
    PAID("reimbursement-paid"),
    /** It was turned down. */
    REJECTED("reimbursement-rejected");

    private final String subjectKey;

    ReimbursementMailStep(String subjectKey) {
        this.subjectKey = subjectKey;
    }

    /**
     * The key of the mail's subject.
     *
     * @return the key
     */
    public String subjectKey() {
        return subjectKey;
    }
}
