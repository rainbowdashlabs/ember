/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */

/**
 * The steps of a guest signing a rental agreement in front of a witness, in their order: the witness looks at the
 * loan, hands the device over, the guest reads and agrees, draws, and hands it back, and the witness confirms.
 */
export const WITNESS_LOAN_STEPS = ['overview', 'handOver', 'read', 'draw', 'takeBack', 'confirm'] as const

/** One step of signing a rental agreement in front of a witness. */
export type WitnessLoanStep = (typeof WITNESS_LOAN_STEPS)[number]

/** The steps the guest holds the device for. */
const HANDED_OVER: ReadonlySet<WitnessLoanStep> = new Set<WitnessLoanStep>(['handOver', 'read', 'draw', 'takeBack'])

/** Whether the guest holds the device at this step. */
export function loanHandedOver(step: WitnessLoanStep): boolean {
    return HANDED_OVER.has(step)
}

/** Where a step stands, counted from one. */
export function loanStepPosition(step: WitnessLoanStep): number {
    return WITNESS_LOAN_STEPS.indexOf(step) + 1
}
