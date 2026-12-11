/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.time.Instant;

/**
 * An appointment a member may name on a reimbursement as the one the money was laid out for.
 *
 * @param id        the appointment
 * @param name      its name
 * @param startTime when it starts, or for a recurring one when it first took place
 */
public record ReimbursementEvent(int id, String name, Instant startTime) {}
