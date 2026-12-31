/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.events.entity;

import java.util.List;

/**
 * What a calendar file holds that can become breaks of a station.
 *
 * @param entries the all-day entries, in order of their first day
 * @param leftOut how many entries cannot become a break: timed, repeating, called off, without a title,
 *                longer than a year, or listed twice
 */
public record CalendarBreaks(List<CalendarBreak> entries, int leftOut) {}
