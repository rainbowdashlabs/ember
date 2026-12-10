/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

/**
 * A booking a donation receipt confirms, with what a link to it needs.
 *
 * @param id        the booking
 * @param accountId the account it is booked on
 * @param year      its financial year
 * @param reference its number as it is printed, such as {@code 2026/27-0007}
 */
public record DocumentBooking(int id, int accountId, int year, String reference) {}
