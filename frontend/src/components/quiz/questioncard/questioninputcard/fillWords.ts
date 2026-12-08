/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {shuffle} from '@/util/shuffle'

function strings(value: unknown): string[] {
    return Array.isArray(value) ? value.filter((entry): entry is string => typeof entry === 'string') : []
}

/**
 * The words a gap question offers to choose from, or none when its gaps are typed.
 *
 * <p>The gaps take words from a list exactly when wrong words are given, which only make sense in a list
 * to choose from. A test hands out the word list already, as `wordBank` in the order of the attempt, and
 * an empty one where the gaps are typed. Training and
 * the public teaser receive the full configuration, so the list is built here from the answers and
 * the wrong words and put in a random order, since the configured order would put the answers first.
 *
 * @param config the question's configuration in either shape
 * @param order  how a list built from the full configuration is put in order, random unless asked otherwise
 */
export function wordListOf(config: Record<string, unknown>, order: (words: string[]) => string[] = shuffle): string[] {
    if (Array.isArray(config.wordBank)) return strings(config.wordBank)
    if (strings(config.distractors).length === 0) return []
    return order([...strings(config.answers), ...strings(config.distractors)])
}

/**
 * Per word of the list, whether a gap already holds it. A word the list carries twice counts as placed
 * once for every gap that holds it, from its first place in the list on.
 *
 * @param words  the word list in the order shown
 * @param chosen the word each gap holds, empty where a gap holds none
 */
export function usedWordFlags(words: string[], chosen: string[]): boolean[] {
    const remaining = new Map<string, number>()
    for (const word of chosen) {
        if (word) remaining.set(word, (remaining.get(word) ?? 0) + 1)
    }
    return words.map(word => {
        const left = remaining.get(word) ?? 0
        if (left === 0) return false
        remaining.set(word, left - 1)
        return true
    })
}
