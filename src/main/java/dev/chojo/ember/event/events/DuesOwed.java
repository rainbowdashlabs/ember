/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

import java.util.List;

/** Members owe dues under a plan, either because the plan was set up or because they were added to it. */
public record DuesOwed(int stationId, int planId, String planName, List<Integer> memberIds) implements DomainEvent {}
