/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import java.util.List;

/**
 * The donations of the reader or of a child they look after, per holder and year.
 *
 * @param memberId the member who gave
 * @param name     their official name
 * @param ward     whether a child the reader looks after gave, not the reader
 * @param years    their donations per holder and year, the latest year first
 */
public record FinanceDonorDonations(int memberId, String name, boolean ward, List<FinanceDonationYear> years) {}
