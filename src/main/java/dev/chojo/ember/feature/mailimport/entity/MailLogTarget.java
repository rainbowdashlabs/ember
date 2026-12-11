/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.mailimport.entity;

import java.util.List;

/**
 * Where an entry of the import log belongs, which decides who reads it: the documents, the finance inbox, or
 * both for a message no rule took in a mailbox whose rules file into both.
 */
public enum MailLogTarget {
    /** An entry of a rule filing into the documents, or of unmatched mail in a mailbox filing only there. */
    DOCUMENTS,
    /** An entry of a rule filing into the finance inbox, or of unmatched mail in a mailbox filing only there. */
    FINANCE_INBOX,
    /** Unmatched mail in a mailbox whose rules file into both, read by the readers of either. */
    UNSORTED;

    /**
     * The log target of a rule's entries.
     *
     * @param target where the rule files
     * @return the matching log target
     */
    public static MailLogTarget of(MailRuleTarget target) {
        return switch (target) {
            case DOCUMENTS -> DOCUMENTS;
            case FINANCE_INBOX -> FINANCE_INBOX;
        };
    }

    /**
     * Where a message no rule took belongs: with the target all enabled rules of its mailbox share, or with both
     * where they differ. A mailbox with no enabled rule keeps such mail with the documents, as before.
     *
     * @param rules the mailbox's rules
     * @return the log target
     */
    public static MailLogTarget unmatched(List<MailRule> rules) {
        var targets = rules.stream()
                .filter(MailRule::enabled)
                .map(MailRule::target)
                .distinct()
                .toList();
        if (targets.size() > 1) return UNSORTED;
        return targets.isEmpty() ? DOCUMENTS : of(targets.getFirst());
    }
}
