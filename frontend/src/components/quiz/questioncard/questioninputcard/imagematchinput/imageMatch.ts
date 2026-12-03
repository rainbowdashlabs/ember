/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MatchItemView, TermView} from '@/api/generated/schema'
import {shuffle} from '@/util/shuffle'

/** What the matching input draws: the pictures and the terms, each in display order. */
export interface MatchView {
    items: MatchItemView[]
    terms: TermView[]
}

/** The answer of a matching question: the term put on each picture, by the picture's id. */
export interface MatchAnswer {
    matches: Record<string, string>
}

/** An answer with no term matched yet. */
export function emptyMatchAnswer(): MatchAnswer {
    return {matches: {}}
}

function isRecord(value: unknown): value is Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function readItems(raw: unknown): MatchItemView[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(item => typeof item.id === 'string')
        .map(item => ({id: item.id as string, pictureKey: typeof item.pictureKey === 'string' ? item.pictureKey : null}))
}

function readTerms(raw: unknown): TermView[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(term => typeof term.id === 'string')
        .map(term => ({id: term.id as string, text: String(term.text ?? '')}))
}

/**
 * Whether a configuration is the full one with the solution in it, as training and the public teaser
 * receive it, rather than the view a test hands out.
 */
export function isFullMatchConfig(config: Record<string, unknown>): boolean {
    if ('pointsPerCorrect' in config) return true
    return Array.isArray(config.items) && config.items.some(item => isRecord(item) && 'termId' in item)
}

/**
 * Turns either shape of a matching configuration into what the input draws.
 *
 * <p>A test hands out the view already, with pictures and terms shuffled by the server. Training and
 * the public teaser receive the full configuration, so the solution is dropped here and both lists are
 * put in a random order, because the configured order would pair every picture with the term beside it.
 *
 * @param config the question's configuration in either shape
 * @param order  how the lists of a full configuration are put in order, random unless a test asks otherwise
 * @returns the view the input draws
 */
export function toMatchView(
    config: Record<string, unknown>,
    order: <T>(list: T[]) => T[] = shuffle,
): MatchView {
    const items = readItems(config.items)
    const terms = readTerms(config.terms)
    if (!isFullMatchConfig(config)) return {items, terms}
    return {items: order(items), terms: order(terms)}
}

/** Reads a stored answer defensively; anything not shaped like one becomes an empty answer. */
export function parseMatchAnswer(parsed: unknown): MatchAnswer {
    if (!isRecord(parsed) || !isRecord(parsed.matches)) return emptyMatchAnswer()
    const matches: Record<string, string> = {}
    for (const [itemId, termId] of Object.entries(parsed.matches)) {
        if (typeof termId === 'string' && termId) matches[itemId] = termId
    }
    return {matches}
}

/** The picture a term is on, or null when the term is still in the list. */
export function itemOfTerm(answer: MatchAnswer, termId: string): string | null {
    const entry = Object.entries(answer.matches).find(([, matched]) => matched === termId)
    return entry ? entry[0] : null
}

/**
 * Puts a term on a picture. A picture holds one term, so a term already on it goes back to the list,
 * and the placed term leaves the picture it was on before.
 */
export function matchTerm(answer: MatchAnswer, itemId: string, termId: string): MatchAnswer {
    const matches: Record<string, string> = {}
    for (const [id, matched] of Object.entries(answer.matches)) {
        if (id !== itemId && matched !== termId) matches[id] = matched
    }
    matches[itemId] = termId
    return {matches}
}

/** Takes a term off its picture, back to the list. */
export function unmatchTerm(answer: MatchAnswer, termId: string): MatchAnswer {
    return {matches: Object.fromEntries(Object.entries(answer.matches).filter(([, matched]) => matched !== termId))}
}

/**
 * The letter a picture is shown with: A to Z, then AA, AB and on, as columns of a spreadsheet are named.
 *
 * @param index the picture's position, from zero
 */
export function itemLetter(index: number): string {
    let rest = Math.max(0, Math.floor(index)) + 1
    let letters = ''
    while (rest > 0) {
        const digit = (rest - 1) % 26
        letters = String.fromCharCode(65 + digit) + letters
        rest = Math.floor((rest - 1) / 26)
    }
    return letters
}

/** What a drop did: put the term on a picture, sent it back to the list, or nothing at all. */
export type MatchDrop = {kind: 'matched'; itemId: string; answer: MatchAnswer}
    | {kind: 'returned'; answer: MatchAnswer}
    | {kind: 'none'}

/** The id of the picture an element belongs to, or null when it lies on none. */
export function matchItemAt(element: Element | null): string | null {
    return element?.closest<HTMLElement>('[data-match-item]')?.dataset.matchItem ?? null
}

/**
 * What letting go of a carried term does: on a picture it is matched there; anywhere else a placed
 * term goes back to the list, and one from the list stays where it was.
 *
 * @param answer the answer before the drop
 * @param termId the carried term
 * @param itemId the picture under the pointer, or null
 */
export function resolveDrop(answer: MatchAnswer, termId: string, itemId: string | null): MatchDrop {
    if (itemId) return {kind: 'matched', itemId, answer: matchTerm(answer, itemId, termId)}
    if (itemOfTerm(answer, termId)) return {kind: 'returned', answer: unmatchTerm(answer, termId)}
    return {kind: 'none'}
}
