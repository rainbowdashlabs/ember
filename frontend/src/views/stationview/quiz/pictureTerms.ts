/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LabelTerm} from '@/api/generated/schema'

/**
 * The settings of a picture question whose answers are terms: places on a picture to label, or
 * pictures to match. Each term is taken by at most one place or picture; a term nobody takes is offered
 * to the learner as a wrong choice.
 */
export type TermHolder = {terms: LabelTerm[]}

const ID_ALPHABET = 'abcdefghijklmnopqrstuvwxyz0123456789'
const ID_LENGTH = 12

/**
 * A random string of letters and digits. It carries nothing of the text it names, because the id of a
 * place or a picture reaches the learner and must not give the answer away.
 */
export function randomToken(): string {
    const bytes = new Uint8Array(ID_LENGTH)
    crypto.getRandomValues(bytes)
    return Array.from(bytes, byte => ID_ALPHABET[byte % ID_ALPHABET.length]).join('')
}

/** A new random id that none of the taken ones equals. */
export function newId(taken: Iterable<string>, random: () => string = randomToken): string {
    const used = new Set(taken)
    let id = random()
    while (used.has(id)) id = random()
    return id
}

/** Changes the text of a term. */
export function renameTerm<T extends TermHolder>(holder: T, termId: string, text: string): T {
    return {...holder, terms: holder.terms.map(term => (term.id === termId ? {...term, text} : term))}
}

/** Adds an empty term whose id none of the taken ids equals. */
export function addEmptyTerm<T extends TermHolder>(holder: T, taken: Iterable<string>): T {
    return {...holder, terms: [...holder.terms, {id: newId(taken), text: ''}]}
}

/** Removes a term nobody takes. A term that is taken goes only with what takes it. */
export function removeUntakenTerm<T extends TermHolder>(holder: T, termId: string, takenTermIds: readonly string[]): T {
    if (takenTermIds.includes(termId)) return holder
    return {...holder, terms: holder.terms.filter(term => term.id !== termId)}
}

/** The terms nobody takes, in the order they were added. */
export function untakenTerms(terms: readonly LabelTerm[], takenTermIds: readonly string[]): LabelTerm[] {
    const taken = new Set(takenTermIds)
    return terms.filter(term => !taken.has(term.id))
}

/** The text of a term, empty while there is none. */
export function termText(terms: readonly LabelTerm[], termId: string): string {
    return terms.find(term => term.id === termId)?.text ?? ''
}

/** The ids of the terms whose text is still empty, which the server refuses to save. */
export function missingTerms(holder: TermHolder): Set<string> {
    return new Set(holder.terms.filter(term => term.text.trim() === '').map(term => term.id))
}

/** Whether every term has a text, which is what lets the question be saved. */
export function termsComplete(holder: TermHolder): boolean {
    return missingTerms(holder).size === 0
}

/**
 * Whether two terms read the same, ignoring case and the spaces around them. Empty terms are left out,
 * since those are reported as missing instead.
 */
export function hasRepeatedTerms(holder: TermHolder): boolean {
    const texts = holder.terms.map(term => term.text.trim().toLocaleLowerCase()).filter(text => text !== '')
    return new Set(texts).size < texts.length
}
