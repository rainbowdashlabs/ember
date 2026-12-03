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
 * <p>A test hands out the word list already, as `wordBank` in the order of the attempt. Training and
 * the public teaser receive the full configuration, so the list is built here from the answers and
 * the wrong words and put in a random order, since the configured order would put the answers first.
 *
 * @param config the question's configuration in either shape
 * @param order  how a list built from the full configuration is put in order, random unless asked otherwise
 */
export function wordListOf(config: Record<string, unknown>, order: (words: string[]) => string[] = shuffle): string[] {
    if (config.useDropdown !== true) return []
    if (Array.isArray(config.wordBank)) return strings(config.wordBank)
    return order([...strings(config.answers), ...strings(config.distractors)])
}
