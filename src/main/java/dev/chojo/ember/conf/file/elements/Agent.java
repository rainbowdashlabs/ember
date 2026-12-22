/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.conf.file.elements;

import dev.chojo.ocular.override.Env;
import dev.chojo.ocular.override.Overwrite;
import dev.chojo.ocular.override.OverwritePrefix;

import java.time.Duration;

/**
 * Limits of one run of the AI agent. A limit that is reached ends the run with what was found so far, marked as
 * cut short; the reading limits refuse further reading and leave the agent to finish with what it read.
 */
@SuppressWarnings({"FieldCanBeLocal", "FieldMayBeFinal", "CanBeFinal"})
@OverwritePrefix("AGENT")
public class Agent {

    /** How many times one run may ask the model, held to 1 to 200. */
    @Overwrite(env = @Env)
    private int maxTurns = 40;

    /** How many characters of documents one run may read in all, held to 1,000 to 1,000,000. */
    @Overwrite(env = @Env)
    private int readBudgetCharacters = 60_000;

    /** How many characters one read of a document returns at most, held to 1,000 to 100,000. */
    @Overwrite(env = @Env)
    private int readPageCharacters = 12_000;

    /**
     * How many minutes one run may take, held to 1 to 120. The limit is checked before each turn, so a run ends at
     * most one turn later: a turn waits up to two minutes for the vendor and is tried three times.
     */
    @Overwrite(env = @Env)
    private int maxMinutes = 10;

    public int maxTurns() {
        return Math.clamp(maxTurns, 1, 200);
    }

    public int readBudgetCharacters() {
        return Math.clamp(readBudgetCharacters, 1_000, 1_000_000);
    }

    public int readPageCharacters() {
        return Math.clamp(readPageCharacters, 1_000, 100_000);
    }

    public Duration maxDuration() {
        return Duration.ofMinutes(Math.clamp(maxMinutes, 1, 120));
    }

    @Override
    public String toString() {
        return "Agent{maxTurns=" + maxTurns() + ", readBudgetCharacters=" + readBudgetCharacters()
                + ", readPageCharacters=" + readPageCharacters() + ", maxMinutes="
                + maxDuration().toMinutes() + '}';
    }
}
