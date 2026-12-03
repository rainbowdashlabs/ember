/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {LabelMode, type LabelPlace, type LabelTerm, type MatchItem} from '@/api/generated/schema'
import {zoneContains, type LabelPoint} from '@/components/quiz/labelGeometry'
import type {LabelAnswer, LabelPlacement} from '../questioncard/questioninputcard/imagelabelinput/imageLabel'
import type {MatchAnswer} from '../questioncard/questioninputcard/imagematchinput/imageMatch'

/**
 * Holds an answer to a picture question against its solution, term by term and picture by picture, the
 * same way the server grades it: on markers a term counts on its own marker only, with zones it counts
 * when its pin lies inside the zone of its own place, and a matched picture counts when it holds its own
 * term. Every list is read defensively, since a question saved while it was being set up may lack one.
 */

/** The solution of a labelling question: the mode, the places with the term each one takes, and every term offered. */
export interface LabelSolution {
    mode: LabelMode
    places: LabelPlace[]
    terms: LabelTerm[]
}

/** How one term of a labelling question went. A distractor left in the list is `unused`, which is right. */
export type TermOutcome = 'correct' | 'wrong' | 'missing' | 'unused'

/** Where the learner put a term: on a marker, at a point (with the zone it landed in, if any), or nowhere. */
export type GivenPlacement =
    | {kind: 'marker'; number: number}
    | {kind: 'point'; point: LabelPoint; zoneNumber: number | null}
    | {kind: 'none'}

/** One term of a labelling question, what the learner did with it, and where it belongs. */
export interface LabelTermReview {
    term: LabelTerm
    /** The number of the place the term belongs to, or null for a distractor. */
    belongsTo: number | null
    given: GivenPlacement
    outcome: TermOutcome
}

/** One picture of a matching question with the term the learner put on it and the one it takes. */
export interface MatchItemReview {
    item: MatchItem
    number: number
    given: LabelTerm | null
    expected: LabelTerm | null
    correct: boolean
}

function isRecord(value: unknown): value is Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function readTerms(raw: unknown): LabelTerm[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(term => typeof term.id === 'string')
        .map(term => ({id: term.id as string, text: String(term.text ?? '')}))
}

function readPlaces(raw: unknown): LabelPlace[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(place => typeof place.id === 'string')
        .map(place => ({
            id: place.id as string,
            termId: String(place.termId ?? ''),
            x: Number(place.x) || 0,
            y: Number(place.y) || 0,
            zone: isRecord(place.zone) ? {
                x: Number(place.zone.x) || 0,
                y: Number(place.zone.y) || 0,
                rx: Number(place.zone.rx) || 0,
                ry: Number(place.zone.ry) || 0,
            } : null,
        }))
}

function readItems(raw: unknown): MatchItem[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(item => typeof item.id === 'string')
        .map(item => ({
            id: item.id as string,
            pictureKey: typeof item.pictureKey === 'string' ? item.pictureKey : null,
            termId: String(item.termId ?? ''),
        }))
}

/** Reads the full configuration of a labelling question, with the solution in it. */
export function readLabelSolution(config: Record<string, unknown>): LabelSolution {
    return {
        mode: config.mode === LabelMode.ZONES ? LabelMode.ZONES : LabelMode.MARKERS,
        places: readPlaces(config.places),
        terms: readTerms(config.terms),
    }
}

/**
 * The number of the zone a point lies in, or null when it lies in none. Where zones overlap, the zone of
 * the term's own place wins when it holds the point, so a pin that counts never reads as lying elsewhere;
 * otherwise the first zone holding it is taken.
 */
export function zoneNumberAt(places: LabelPlace[], point: LabelPoint, ownPlaceId: string | null = null): number | null {
    const holds = (place: LabelPlace) => place.zone !== null && zoneContains(place.zone, point)
    const own = places.findIndex(place => place.id === ownPlaceId)
    if (own >= 0 && holds(places[own]!)) return own + 1
    const index = places.findIndex(holds)
    return index < 0 ? null : index + 1
}

function givenOf(solution: LabelSolution, placement: LabelPlacement | undefined, ownPlaceId: string | null): GivenPlacement {
    if (placement?.placeId !== undefined) {
        const index = solution.places.findIndex(place => place.id === placement.placeId)
        return index < 0 ? {kind: 'none'} : {kind: 'marker', number: index + 1}
    }
    if (placement?.x !== undefined && placement.y !== undefined) {
        const point = {x: placement.x, y: placement.y}
        return {kind: 'point', point, zoneNumber: zoneNumberAt(solution.places, point, ownPlaceId)}
    }
    return {kind: 'none'}
}

/** Whether a placement counts for a place: on its marker, or inside its zone when the places are zones. */
export function placedOn(place: LabelPlace, placement: LabelPlacement | undefined, mode: LabelMode): boolean {
    if (!placement) return false
    if (mode === LabelMode.MARKERS) return placement.placeId === place.id
    if (!place.zone || placement.x === undefined || placement.y === undefined) return false
    return zoneContains(place.zone, {x: placement.x, y: placement.y})
}

function outcomeOf(place: LabelPlace | undefined, given: GivenPlacement, correct: boolean): TermOutcome {
    if (given.kind === 'none') return place ? 'missing' : 'unused'
    return correct ? 'correct' : 'wrong'
}

/**
 * Reviews every term of a labelling question: the terms that belong to a place first, in the order of
 * their places, then the distractors in the order they were added.
 */
export function reviewLabelTerms(solution: LabelSolution, answer: LabelAnswer): LabelTermReview[] {
    const placeOfTerm = new Map(solution.places.map((place, index) => [place.termId, {place, number: index + 1}]))
    const ordered = [
        ...solution.places.map(place => solution.terms.find(term => term.id === place.termId)).filter((term): term is LabelTerm => term !== undefined),
        ...solution.terms.filter(term => !placeOfTerm.has(term.id)),
    ]
    return ordered.map(term => {
        const own = placeOfTerm.get(term.id)
        const placement = answer.placements[term.id]
        const given = givenOf(solution, placement, own?.place.id ?? null)
        const correct = own !== undefined && placedOn(own.place, placement, solution.mode)
        return {term, belongsTo: own?.number ?? null, given, outcome: outcomeOf(own?.place, given, correct)}
    })
}

/** Reviews every picture of a matching question, in the configured order and numbered from one. */
export function reviewMatchItems(config: Record<string, unknown>, answer: MatchAnswer): MatchItemReview[] {
    const terms = new Map(readTerms(config.terms).map(term => [term.id, term]))
    return readItems(config.items).map((item, index) => {
        const givenId = answer.matches[item.id]
        return {
            item,
            number: index + 1,
            given: givenId ? terms.get(givenId) ?? null : null,
            expected: terms.get(item.termId) ?? null,
            correct: givenId === item.termId,
        }
    })
}
