/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {LabelTerm, MatchItem} from '@/api/generated/schema'
import {addEmptyTerm, newId, randomToken, removeUntakenTerm, termText, untakenTerms} from '../pictureTerms'

/**
 * The settings of a question in which a term is matched to each of several pictures, with every list
 * present, which is the shape the editor works on. The server stores the same fields and may send the
 * lists as null.
 */
export type ImageMatchDraft = {
    items: MatchItem[]
    terms: LabelTerm[]
    pointsPerCorrect: number
}

/** The settings a new matching question starts from: no pictures yet, one point each. */
export function emptyImageMatch(): ImageMatchDraft {
    return {items: [], terms: [], pointsPerCorrect: 1}
}

/**
 * Reads the loosely typed question settings as a matching question, filling in what is missing so a
 * question saved while it was being set up opens like a new one.
 */
export function readImageMatch(config: Record<string, unknown>): ImageMatchDraft {
    const items = Array.isArray(config.items) ? (config.items as MatchItem[]) : []
    const terms = Array.isArray(config.terms) ? (config.terms as LabelTerm[]) : []
    const points = typeof config.pointsPerCorrect === 'number' && config.pointsPerCorrect > 0 ? config.pointsPerCorrect : 1
    return {items, terms, pointsPerCorrect: points}
}

/** What a matching question is worth: each picture scores its points once. */
export function imageMatchPoints(config: Record<string, unknown>): number {
    const draft = readImageMatch(config)
    return draft.items.length * draft.pointsPerCorrect
}

function takenIds(draft: ImageMatchDraft): string[] {
    return [...draft.items.map(item => item.id), ...draft.terms.map(term => term.id)]
}

function takenTermIds(draft: ImageMatchDraft): string[] {
    return draft.items.map(item => item.termId)
}

/**
 * Adds a picture, still without its file, together with the empty term that belongs to it. No id of the
 * two equals another id of the draft or each other.
 *
 * @returns the new draft and the id of the picture
 */
export function addItem(draft: ImageMatchDraft, random: () => string = randomToken): {draft: ImageMatchDraft; itemId: string} {
    const termId = newId(takenIds(draft), random)
    const itemId = newId([...takenIds(draft), termId], random)
    return {
        draft: {
            ...draft,
            items: [...draft.items, {id: itemId, pictureKey: null, termId}],
            terms: [...draft.terms, {id: termId, text: ''}],
        },
        itemId,
    }
}

/** Removes a picture together with the term that belongs to it. */
/**
 * The term a picture file suggests: its name without the extension, with dashes and underscores read as spaces,
 * as people name a file after what it shows.
 */
export function termFromFileName(fileName: string): string {
    return fileName.replace(/\.[^.]+$/, '').replace(/[_-]+/g, ' ').replace(/\s+/g, ' ').trim()
}

/** Adds a pair whose term already carries a text, as a picked file suggests it. */
export function addNamedItem(draft: ImageMatchDraft, text: string, random: () => string = randomToken): {draft: ImageMatchDraft; itemId: string} {
    const added = addItem(draft, random)
    const termId = added.draft.items.find(item => item.id === added.itemId)!.termId
    return {
        draft: {...added.draft, terms: added.draft.terms.map(term => (term.id === termId ? {...term, text} : term))},
        itemId: added.itemId,
    }
}

export function removeItem(draft: ImageMatchDraft, itemId: string): ImageMatchDraft {
    const item = draft.items.find(candidate => candidate.id === itemId)
    if (!item) return draft
    return {
        ...draft,
        items: draft.items.filter(candidate => candidate.id !== itemId),
        terms: draft.terms.filter(term => term.id !== item.termId),
    }
}

/** Gives a picture the stored file under a key, or takes its file away with null. */
export function setPictureKey(draft: ImageMatchDraft, itemId: string, pictureKey: string | null): ImageMatchDraft {
    return {...draft, items: draft.items.map(item => (item.id === itemId ? {...item, pictureKey} : item))}
}

/** Adds an empty term no picture takes, which the learner is offered as a wrong choice. */
export function addDistractor(draft: ImageMatchDraft): ImageMatchDraft {
    return addEmptyTerm(draft, takenIds(draft))
}

/** Removes a term no picture takes. A term a picture takes goes only with its picture. */
export function removeDistractor(draft: ImageMatchDraft, termId: string): ImageMatchDraft {
    return removeUntakenTerm(draft, termId, takenTermIds(draft))
}

/** The terms no picture takes, in the order they were added. */
export function distractorTerms(draft: ImageMatchDraft): LabelTerm[] {
    return untakenTerms(draft.terms, takenTermIds(draft))
}

/** The text of the term a picture takes, empty while it has none. */
export function termTextOf(draft: ImageMatchDraft, item: MatchItem): string {
    return termText(draft.terms, item.termId)
}

/** The keys of the stored files the pictures show. */
export function pictureKeys(draft: ImageMatchDraft): string[] {
    return draft.items.flatMap(item => (item.pictureKey ? [item.pictureKey] : []))
}

/**
 * The stored files a saved question showed and no longer shows, which can be deleted once the change is
 * saved. Only keys the question named before are offered, so nothing the question did not use is touched.
 */
export function unusedPictureKeys(before: readonly string[], after: readonly string[]): string[] {
    const kept = new Set(after)
    return [...new Set(before)].filter(key => !kept.has(key))
}
