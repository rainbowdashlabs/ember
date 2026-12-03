/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {LabelMode, type LabelPlace, type LabelTerm, type LabelZone} from '@/api/generated/schema'
import type {LabelPoint} from '@/components/quiz/labelGeometry'
import {defaultZoneAt} from './labelGeometry'
import {addEmptyTerm, newId, randomToken, removeUntakenTerm, termText, untakenTerms} from '../pictureTerms'

/**
 * The settings of a question to label a picture, with every list present and a mode chosen, which is
 * the shape the editor works on. The server stores the same fields and may send them as null.
 */
export type ImageLabelDraft = {
    mode: LabelMode
    places: LabelPlace[]
    terms: LabelTerm[]
    pointsPerCorrect: number
}

/** The settings a new question to label a picture starts from: markers, nothing placed yet, one point each. */
export function emptyImageLabel(): ImageLabelDraft {
    return {mode: LabelMode.MARKERS, places: [], terms: [], pointsPerCorrect: 1}
}

/**
 * Reads the loosely typed question settings as a picture to label, filling in what is missing so a
 * question saved while it was being set up opens like a new one.
 */
export function readImageLabel(config: Record<string, unknown>): ImageLabelDraft {
    const mode = config.mode === LabelMode.ZONES ? LabelMode.ZONES : LabelMode.MARKERS
    const places = Array.isArray(config.places) ? (config.places as LabelPlace[]) : []
    const terms = Array.isArray(config.terms) ? (config.terms as LabelTerm[]) : []
    const points = typeof config.pointsPerCorrect === 'number' && config.pointsPerCorrect > 0 ? config.pointsPerCorrect : 1
    return {mode, places, terms, pointsPerCorrect: points}
}

/** What a question to label a picture is worth: each place scores its points once. */
export function imageLabelPoints(config: Record<string, unknown>): number {
    const draft = readImageLabel(config)
    return draft.places.length * draft.pointsPerCorrect
}

/** A new id no place and no term of the draft holds yet. */
export function newLabelId(draft: ImageLabelDraft, random: () => string = randomToken): string {
    return newId(takenIds(draft), random)
}

function takenIds(draft: ImageLabelDraft): string[] {
    return [...draft.places.map(place => place.id), ...draft.terms.map(term => term.id)]
}

function takenTermIds(draft: ImageLabelDraft): string[] {
    return draft.places.map(place => place.termId)
}

/**
 * Adds a place at a point together with the empty term it takes. In zone mode the place gets the zone it
 * is given, or a small one around the point.
 *
 * @returns the new draft and the id of the place, so the caller can select it
 */
export function addPlace(draft: ImageLabelDraft, point: LabelPoint, zone: LabelZone | null = null): {draft: ImageLabelDraft; placeId: string} {
    const termId = newLabelId(draft)
    const placeId = newLabelId({...draft, terms: [...draft.terms, {id: termId, text: ''}]})
    const placeZone = zone ?? (draft.mode === LabelMode.ZONES ? defaultZoneAt(point) : null)
    const centre = placeZone ? {x: placeZone.x, y: placeZone.y} : point
    const place: LabelPlace = {id: placeId, termId, x: centre.x, y: centre.y, zone: placeZone}
    return {
        draft: {...draft, places: [...draft.places, place], terms: [...draft.terms, {id: termId, text: ''}]},
        placeId,
    }
}

/** Moves a place to a point. A place with a zone takes the zone along, centred on the point. */
export function movePlace(draft: ImageLabelDraft, placeId: string, point: LabelPoint): ImageLabelDraft {
    return mapPlace(draft, placeId, place => ({
        ...place,
        x: point.x,
        y: point.y,
        zone: place.zone ? {...place.zone, x: point.x, y: point.y} : null,
    }))
}

/** Gives a place a zone and puts the place at the zone's centre. */
export function setZone(draft: ImageLabelDraft, placeId: string, zone: LabelZone): ImageLabelDraft {
    return mapPlace(draft, placeId, place => ({...place, x: zone.x, y: zone.y, zone}))
}

/** Removes a place together with the term it takes. */
export function removePlace(draft: ImageLabelDraft, placeId: string): ImageLabelDraft {
    const place = draft.places.find(candidate => candidate.id === placeId)
    if (!place) return draft
    return {
        ...draft,
        places: draft.places.filter(candidate => candidate.id !== placeId),
        terms: draft.terms.filter(term => term.id !== place.termId),
    }
}

/** Adds an empty term no place takes, which the learner is offered as a wrong choice. */
export function addDistractor(draft: ImageLabelDraft): ImageLabelDraft {
    return addEmptyTerm(draft, takenIds(draft))
}

/** Removes a term no place takes. A term a place takes goes only with its place. */
export function removeDistractor(draft: ImageLabelDraft, termId: string): ImageLabelDraft {
    return removeUntakenTerm(draft, termId, takenTermIds(draft))
}

/** The terms no place takes, in the order they were added. */
export function distractorTerms(draft: ImageLabelDraft): LabelTerm[] {
    return untakenTerms(draft.terms, takenTermIds(draft))
}

/** The text of the term a place takes, empty while it has none. */
export function termTextOf(draft: ImageLabelDraft, place: LabelPlace): string {
    return termText(draft.terms, place.termId)
}

/**
 * Switches between markers and zones. Zone mode needs a zone for every place, so a place without one
 * gets a small one around its point; zones a place already has are kept when switching back to markers.
 */
export function withMode(draft: ImageLabelDraft, mode: LabelMode): ImageLabelDraft {
    if (mode === LabelMode.MARKERS) return {...draft, mode}
    return {...draft, mode, places: draft.places.map(place => (place.zone ? place : {...place, zone: defaultZoneAt(place)}))}
}

function mapPlace(draft: ImageLabelDraft, placeId: string, change: (place: LabelPlace) => LabelPlace): ImageLabelDraft {
    return {...draft, places: draft.places.map(place => (place.id === placeId ? change(place) : place))}
}
