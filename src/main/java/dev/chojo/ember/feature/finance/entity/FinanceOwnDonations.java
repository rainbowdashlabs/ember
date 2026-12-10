/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/**
 * What the reader and the children they look after gave, per holder and year, with the receipts issued and whether
 * more can be drawn.
 *
 * @param years                the donations per holder and year, the latest year first
 * @param addressFields        the names of the profile fields the donor's address is read from, in order; empty
 *                             when no field is set for the address in the finance settings
 * @param missingAddressFields the names of those fields when every one of them is empty for the reader, whose
 *                             address every receipt drawn here prints; empty otherwise
 */
public record FinanceOwnDonations(
        List<FinanceDonationYear> years, List<String> addressFields, List<String> missingAddressFields) {}
