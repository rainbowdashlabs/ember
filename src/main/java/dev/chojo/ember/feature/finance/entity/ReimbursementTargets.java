/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/**
 * Where whoever sorts reimbursements may assign them.
 *
 * @param accounts the station's own accounts with their funds
 * @param partners the accounts partner stations share whose books the reader keeps through the share
 */
public record ReimbursementTargets(List<ReimbursementTarget> accounts, List<PartnerReimbursementTarget> partners) {}
