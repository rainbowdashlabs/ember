/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.agent.runtime;

import dev.chojo.ember.conf.file.elements.Agent;

import java.time.Duration;

/**
 * The limits of one run.
 *
 * @param maxTurns              how many times the run may ask the model
 * @param readBudgetCharacters  how many characters of documents the run may read in all
 * @param readPageCharacters    how many characters one read returns at most
 * @param maxDuration           how long the run may take
 */
public record AgentLimits(int maxTurns, int readBudgetCharacters, int readPageCharacters, Duration maxDuration) {

    /** The limits the instance's configuration sets. */
    public static AgentLimits of(Agent config) {
        return new AgentLimits(
                config.maxTurns(), config.readBudgetCharacters(), config.readPageCharacters(), config.maxDuration());
    }

    /** A fresh read budget with these limits, for the context of a new run. */
    public ReadBudget newReadBudget() {
        return new ReadBudget(readBudgetCharacters, readPageCharacters);
    }
}
