/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.quiz.entity;

/**
 * A quiz attempt that counts a person's entry in a protocol run.
 *
 * @param memberId  the person
 * @param testId    the test the attempt belongs to
 * @param attemptId the attempt
 */
public record RunAttempt(int memberId, int testId, int attemptId) {}
