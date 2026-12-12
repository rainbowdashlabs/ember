/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

/** How the borrower signed the rental agreement of a guest loan. */
public enum AgreementSigningWay {
    /** On the page the station mailed to the guest's confirmed address. */
    LINK,
    /** On site, in front of a member of the station who witnessed it. */
    WITNESSED
}
