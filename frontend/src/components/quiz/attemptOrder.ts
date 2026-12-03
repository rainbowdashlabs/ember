/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {QuizQuestionType, type QuestionOrder} from '@/api/generated/schema'

/**
 * The order an attempt shows a question's options in, as the server shuffled it for that attempt.
 *
 * <p>The server shuffles every attempt the same way it shuffles a printed sheet, so the screen, the
 * grading page and the paper show one attempt alike. The browser only follows that order. An order that
 * does not fit the question (an older attempt, or a question changed since) is ignored and the
 * configured order is shown instead.
 */

/** The order of a question in an attempt, or null when the attempt gives none. */
export function orderOf(orders: readonly QuestionOrder[] | null | undefined, questionId: number): QuestionOrder | null {
    return orders?.find(order => order.questionId === questionId) ?? null
}

/** The configured order of a list of the given length: 0, 1, 2 and on. */
export function configOrder(length: number): number[] {
    return Array.from({length}, (_, index) => index)
}

/** The given indices when they are exactly the positions of a list of the given length, else the configured order. */
export function indexOrder(indices: readonly number[] | null | undefined, length: number): number[] {
    if (!indices || indices.length !== length) return configOrder(length)
    const sorted = [...indices].sort((a, b) => a - b)
    return sorted.every((value, index) => value === index) ? [...indices] : configOrder(length)
}

/** A list put in the order of the given ids, when they name exactly its entries; else the list as it is. */
export function byIds<T>(list: readonly T[], ids: readonly string[] | null | undefined, idOf: (entry: T) => unknown): T[] {
    if (!ids || ids.length !== list.length) return [...list]
    const byId = new Map(list.map(entry => [idOf(entry), entry]))
    const ordered = ids.map(id => byId.get(id))
    return ordered.every(entry => entry !== undefined) && new Set(ids).size === ids.length
        ? ordered as T[]
        : [...list]
}

function idOf(entry: unknown): unknown {
    return typeof entry === 'object' && entry !== null ? (entry as {id?: unknown}).id : undefined
}

function reordered(list: unknown, ids: readonly string[]): unknown {
    return Array.isArray(list) ? byIds(list, ids, idOf) : list
}

/** The words of a gap question in the attempt's order, when they are exactly the words of its list. */
function wordsInOrder(wordBank: unknown, words: readonly string[]): unknown {
    if (!Array.isArray(wordBank) || words.length !== wordBank.length) return wordBank
    const sorted = (list: readonly unknown[]) => [...list].map(String).sort()
    const expected = sorted(words)
    const same = sorted(wordBank).every((word, index) => word === expected[index])
    return same ? [...words] : wordBank
}

/**
 * A question's configuration with what it lists in the attempt's order: the terms of a picture
 * question, the pictures of a matching question, and the word list of a gap question. Every other
 * configuration is handed back as it is, since its order lives in indices the answer refers to.
 */
export function inAttemptOrder(
    type: QuizQuestionType,
    config: Record<string, unknown>,
    order: QuestionOrder | null,
): Record<string, unknown> {
    if (!order) return config
    if (type === QuizQuestionType.IMAGE_LABEL) return {...config, terms: reordered(config.terms, order.terms)}
    if (type === QuizQuestionType.IMAGE_MATCH) {
        return {...config, terms: reordered(config.terms, order.terms), items: reordered(config.items, order.items)}
    }
    if (type === QuizQuestionType.FILL_IN_THE_BLANK && order.words.length > 0) {
        return {...config, wordBank: wordsInOrder(config.wordBank, order.words)}
    }
    return config
}
