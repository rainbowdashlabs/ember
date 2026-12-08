/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {LabelMode} from '@/api/generated/schema'
import {shuffle} from '@/util/shuffle'
import {clampFraction, positionStyle, type LabelPoint} from '@/components/quiz/labelGeometry'

/** A numbered place on the picture, as fractions of the picture's width and height. */
export interface LabelMarker {
    id: string
    x: number
    y: number
}

/** A term the learner puts on the picture. */
export interface LabelTerm {
    id: string
    text: string
}

/** What the labelling input draws: the mode, the markers (none when the places are zones) and the terms in display order. */
export interface LabelView {
    mode: LabelMode
    places: LabelMarker[]
    terms: LabelTerm[]
}

/** Where one term was put: on a marker, or at a point of the picture when the places are zones. */
export interface LabelPlacement {
    placeId?: string
    x?: number
    y?: number
}

/** The answer of a labelling question: the placement of every placed term, by the term's id. */
export interface LabelAnswer {
    placements: Record<string, LabelPlacement>
}

/** An answer with no term placed yet. */
export function emptyLabelAnswer(): LabelAnswer {
    return {placements: {}}
}

function isRecord(value: unknown): value is Record<string, unknown> {
    return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function readMarkers(raw: unknown): LabelMarker[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(place => typeof place.id === 'string')
        .map(place => ({id: place.id as string, x: clampFraction(Number(place.x)), y: clampFraction(Number(place.y))}))
}

function readTerms(raw: unknown): LabelTerm[] {
    if (!Array.isArray(raw)) return []
    return raw.filter(isRecord)
        .filter(term => typeof term.id === 'string')
        .map(term => ({id: term.id as string, text: String(term.text ?? '')}))
}

/**
 * Whether a configuration is the full one with the solution in it, as training and the public teaser
 * receive it, rather than the view a test hands out.
 */
export function isFullLabelConfig(config: Record<string, unknown>): boolean {
    if ('pointsPerCorrect' in config) return true
    return Array.isArray(config.places) && config.places.some(place => isRecord(place) && 'termId' in place)
}

/**
 * Turns either shape of a labelling configuration into what the input draws.
 *
 * <p>A test hands out the view already: the markers without their terms, no places at all for zones, and
 * the terms in the order the server shuffled them. Training and the public teaser receive the full
 * configuration instead, so the solution is dropped here, the places are left out for zones, and the
 * terms are put in a random order, because the configured order would give away which term belongs to
 * the first marker.
 *
 * @param config the question's configuration in either shape
 * @param order  how the terms of a full configuration are put in order, random unless a test asks otherwise
 * @returns the view the input draws
 */
export function toLabelView(
    config: Record<string, unknown>,
    order: (terms: LabelTerm[]) => LabelTerm[] = shuffle,
): LabelView {
    const mode = config.mode === LabelMode.ZONES ? LabelMode.ZONES : LabelMode.MARKERS
    const places = mode === LabelMode.ZONES ? [] : readMarkers(config.places)
    const terms = readTerms(config.terms)
    return {mode, places, terms: isFullLabelConfig(config) ? order(terms) : terms}
}

/** Reads a stored answer defensively; anything not shaped like one becomes an empty answer. */
export function parseLabelAnswer(parsed: unknown): LabelAnswer {
    if (!isRecord(parsed) || !isRecord(parsed.placements)) return emptyLabelAnswer()
    const placements: Record<string, LabelPlacement> = {}
    for (const [termId, placement] of Object.entries(parsed.placements)) {
        if (!isRecord(placement)) continue
        if (typeof placement.placeId === 'string') placements[termId] = {placeId: placement.placeId}
        else if (typeof placement.x === 'number' && typeof placement.y === 'number') {
            placements[termId] = {x: clampFraction(placement.x), y: clampFraction(placement.y)}
        }
    }
    return {placements}
}

/** The id of the term put on a marker, or null when the marker is free. */
export function termOnMarker(answer: LabelAnswer, placeId: string): string | null {
    const entry = Object.entries(answer.placements).find(([, placement]) => placement.placeId === placeId)
    return entry ? entry[0] : null
}

/**
 * Puts a term on a marker. A marker holds one term, so a term already on it goes back to the list, and
 * the placed term leaves wherever it was before.
 */
export function placeOnMarker(answer: LabelAnswer, termId: string, placeId: string): LabelAnswer {
    const placements: Record<string, LabelPlacement> = {}
    for (const [id, placement] of Object.entries(answer.placements)) {
        if (id !== termId && placement.placeId !== placeId) placements[id] = placement
    }
    placements[termId] = {placeId}
    return {placements}
}

/** Puts a term at a point of the picture, held inside the picture. */
export function placeAtPoint(answer: LabelAnswer, termId: string, point: LabelPoint): LabelAnswer {
    return {placements: {...answer.placements, [termId]: {x: clampFraction(point.x), y: clampFraction(point.y)}}}
}

/** Takes a term off the picture, back to the list. */
export function removePlacement(answer: LabelAnswer, termId: string): LabelAnswer {
    return {placements: Object.fromEntries(Object.entries(answer.placements).filter(([id]) => id !== termId))}
}

/** The point a term was put at, or null when it is on a marker or not placed. */
export function pointOf(answer: LabelAnswer, termId: string): LabelPoint | null {
    const placement = answer.placements[termId]
    if (placement?.x === undefined || placement.y === undefined) return null
    return {x: placement.x, y: placement.y}
}

/** How close another point has to be, up or down, to share a chip's row and so limit its width. */
const SAME_ROW = 0.12

/** The widest a chip gets, as a share of the picture, when nothing stands beside it. */
const WIDEST_CHIP = 0.45

/** The narrowest a chip gets, so a term stays readable however close its neighbours are. */
const NARROWEST_CHIP = 0.14

/**
 * Where a term's chip sits: centred under its marker or pin, so it covers neither the number nor a marker
 * beside it. Near the left or right edge it lines up with the point instead of running off the picture,
 * and near the bottom it goes above. It is never wider than the gap to the nearest other point in its
 * row, so two chips side by side do not cover each other; a longer term wraps onto a second line.
 */
export function chipStyle(point: LabelPoint, neighbours: readonly LabelPoint[] = []): Record<string, string> {
    const horizontal = point.x < 0.15 ? '-0.9rem' : point.x > 0.85 ? 'calc(-100% + 0.9rem)' : '-50%'
    const vertical = point.y > 0.85 ? 'calc(-100% - 1.1rem)' : '1.1rem'
    const gaps = neighbours
        .filter(other => other !== point && Math.abs(other.y - point.y) < SAME_ROW && other.x !== point.x)
        .map(other => Math.abs(other.x - point.x))
    const nearest = Math.min(WIDEST_CHIP, ...gaps.map(gap => gap - 0.02))
    return {
        ...positionStyle(point),
        transform: `translate(${horizontal}, ${vertical})`,
        maxWidth: `${Math.round(Math.max(nearest, NARROWEST_CHIP) * 100)}%`,
    }
}
