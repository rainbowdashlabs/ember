/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.documents.entity;

/**
 * What a document is. Only the station's paperwork is listed and opened through the document store; every other
 * kind is bound to nobody, kept apart from every document list and opened only through the feature that filed it.
 */
public enum DocumentKind {
    /** The station's paperwork, for the members it is bound to. */
    GENERAL,
    /** An invoice kept with the finances. */
    INVOICE,
    /** The rental agreement of a loan, kept with the loan. */
    RENTAL_AGREEMENT;

    /** @return whether the document is kept apart from the document store and opened only through its feature */
    public boolean keptApart() {
        return this != GENERAL;
    }
}
