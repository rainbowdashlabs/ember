/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * A step of a forwarded reimbursement waiting to be told to the other station.
 *
 * @param id        the queued step
 * @param partnerId this station's partner row of the station to tell
 * @param ref       the reimbursement at the station it was filed with
 * @param step      the step
 * @param reason    why it was rejected, empty otherwise
 */
public record ReimbursementReport(int id, int partnerId, int ref, ReimbursementStep step, String reason) {}
