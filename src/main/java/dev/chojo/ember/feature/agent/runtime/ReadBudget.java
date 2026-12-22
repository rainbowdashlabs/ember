/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

/**
 * How much of the documents one run may still read. Reading tools take their pages from here, so a run never sends
 * more document text to the vendor than its limits allow.
 *
 * <p>A reading tool asks for no more than the document has left from where it reads, so a read that is granted less
 * was really cut by the budget.
 */
public final class ReadBudget {
    private final int pageCharacters;
    private int remaining;
    private boolean exhausted;

    /**
     * @param totalCharacters how many characters the run may read in all
     * @param pageCharacters  how many characters one read returns at most
     */
    public ReadBudget(int totalCharacters, int pageCharacters) {
        this.remaining = totalCharacters;
        this.pageCharacters = pageCharacters;
    }

    /**
     * Takes characters for one read: as many as asked for, but no more than a page and no more than is left.
     *
     * @param wanted how many characters the read would like, at most what the document has left
     * @return how many it may take, zero once the budget is used up
     */
    public synchronized int take(int wanted) {
        int asked = Math.max(0, Math.min(wanted, pageCharacters));
        int granted = Math.min(asked, remaining);
        remaining -= granted;
        if (granted < asked) exhausted = true;
        return granted;
    }

    /** How many characters one read returns at most. */
    public int pageCharacters() {
        return pageCharacters;
    }

    /** Whether a read was cut short or refused because the budget ran out. */
    public synchronized boolean exhausted() {
        return exhausted;
    }
}
