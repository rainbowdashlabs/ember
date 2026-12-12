/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.entity;

/**
 * Who generates a document in which role.
 */
public enum GenerationWay {
    /** A manager, for one member or for many in a run. */
    MANAGER,
    /** The member or their guardian, from the templates offered for self service. */
    SELF_SERVICE,
    /** A participant of an appointment or their guardian, as a document the appointment asks to bring. */
    APPOINTMENT,
    /** A witness, for the person in front of them, who signs it on the spot. */
    WITNESS,
    /** A procedure, for the member it is about, as one of its steps asks it to be signed. */
    PROCEDURE,
    /** A lending manager or the lending itself, for a loan of the station, as its rental agreement. */
    LOAN
}
