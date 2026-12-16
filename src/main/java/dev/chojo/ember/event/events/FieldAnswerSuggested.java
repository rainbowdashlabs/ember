/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.event.events;

import dev.chojo.ember.event.DomainEvent;

/**
 * A member, or whoever looks after them, suggested a new answer to a read-only profile field. The people who write
 * that field for the member are asked to decide.
 *
 * @param stationId   the member's station
 * @param memberId    the member whose answer it is
 * @param fieldId     the station field
 * @param suggestedBy the member who suggested it
 */
public record FieldAnswerSuggested(int stationId, int memberId, int fieldId, int suggestedBy) implements DomainEvent {}
