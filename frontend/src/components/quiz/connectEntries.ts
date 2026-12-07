/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {indexOrder} from './attemptOrder'

/** One pair of a matching question. */
export interface ConnectPair {
    left: string
    right: string
}

/** The side of a matching question its distractors stand on. */
export type ConnectSide = 'LEFT' | 'RIGHT'

function pairsOf(config: Record<string, unknown>): ConnectPair[] {
    return Array.isArray(config.pairs) ? (config.pairs as ConnectPair[]) : []
}

/** The entries of a matching question that pair with nothing. */
export function distractorsOf(config: Record<string, unknown>): string[] {
    return Array.isArray(config.distractors) ? (config.distractors as string[]) : []
}

/** The side the distractors stand on, right when the question does not name one. */
export function distractorSideOf(config: Record<string, unknown>): ConnectSide {
    return config.distractorSide === 'LEFT' ? 'LEFT' : 'RIGHT'
}

/**
 * The left entries in config order: the pairs' left terms followed by left distractors, or the entries a test
 * sends without its solution. An answer names a left entry by its place here.
 */
export function leftEntriesOf(config: Record<string, unknown>): string[] {
    if (Array.isArray(config.leftItems)) return config.leftItems as string[]
    const pairs = pairsOf(config).map(pair => pair.left)
    return distractorSideOf(config) === 'LEFT' ? [...pairs, ...distractorsOf(config)] : pairs
}

/** The right entries in config order: the pairs' right terms followed by right distractors. */
export function rightEntriesOf(config: Record<string, unknown>): string[] {
    if (Array.isArray(config.rightItems)) return config.rightItems as string[]
    const pairs = pairsOf(config).map(pair => pair.right)
    return distractorSideOf(config) === 'RIGHT' ? [...pairs, ...distractorsOf(config)] : pairs
}

/** Whether left distractors stand among the left entries, which then need a mixed order to stay hidden. */
export function hasLeftDistractors(config: Record<string, unknown>): boolean {
    return distractorSideOf(config) === 'LEFT' && distractorsOf(config).length > 0
}

/** The config places in the given order, or in config order when the order does not name each entry once. */
export function orderedPlaces(order: readonly number[] | undefined, count: number): number[] {
    return indexOrder(order, count)
}
