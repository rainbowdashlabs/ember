/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {LabelMode} from '@/api/generated/schema'
import {placedOn, readLabelSolution, reviewLabelTerms, reviewMatchItems, zoneNumberAt} from './pictureReview'

const TERMS = [{id: 't1', text: 'Pumpe'}, {id: 't2', text: 'Saugstutzen'}, {id: 't3', text: 'Ablenker'}]

const MARKERS = readLabelSolution({
    mode: 'MARKERS',
    pointsPerCorrect: 1,
    places: [
        {id: 'p1', x: 0.1, y: 0.2, zone: null, termId: 't1'},
        {id: 'p2', x: 0.5, y: 0.6, zone: null, termId: 't2'},
    ],
    terms: TERMS,
})

const ZONES = readLabelSolution({
    mode: 'ZONES',
    pointsPerCorrect: 1,
    places: [
        {id: 'p1', x: 0.2, y: 0.2, zone: {x: 0.2, y: 0.2, rx: 0.1, ry: 0.1}, termId: 't1'},
        {id: 'p2', x: 0.7, y: 0.7, zone: {x: 0.7, y: 0.7, rx: 0.1, ry: 0.1}, termId: 't2'},
    ],
    terms: TERMS,
})

describe('readLabelSolution', () => {
    it('reads a missing mode as markers and missing lists as empty', () => {
        expect(readLabelSolution({})).toEqual({mode: LabelMode.MARKERS, places: [], terms: []})
    })

    it('keeps the zone of a place and drops places without an id', () => {
        const solution = readLabelSolution({mode: 'ZONES', places: [{x: 1}, {id: 'p', termId: 't', x: 0.1, y: 0.2, zone: {x: 0.1, y: 0.2, rx: 0.05, ry: 0.04}}]})
        expect(solution.places).toEqual([{id: 'p', termId: 't', x: 0.1, y: 0.2, zone: {x: 0.1, y: 0.2, rx: 0.05, ry: 0.04}}])
    })
})

describe('placedOn', () => {
    it('counts a term on markers only on its own marker', () => {
        const place = MARKERS.places[0]!
        expect(placedOn(place, {placeId: 'p1'}, LabelMode.MARKERS)).toBe(true)
        expect(placedOn(place, {placeId: 'p2'}, LabelMode.MARKERS)).toBe(false)
        expect(placedOn(place, {x: 0.1, y: 0.2}, LabelMode.MARKERS)).toBe(false)
        expect(placedOn(place, undefined, LabelMode.MARKERS)).toBe(false)
    })

    it('counts a pin with zones when it lies inside the zone of its place', () => {
        const place = ZONES.places[0]!
        expect(placedOn(place, {x: 0.25, y: 0.22}, LabelMode.ZONES)).toBe(true)
        expect(placedOn(place, {x: 0.4, y: 0.2}, LabelMode.ZONES)).toBe(false)
        expect(placedOn(place, {placeId: 'p1'}, LabelMode.ZONES)).toBe(false)
    })
})

describe('zoneNumberAt', () => {
    it('numbers the zone a point lies in, or none', () => {
        expect(zoneNumberAt(ZONES.places, {x: 0.7, y: 0.65})).toBe(2)
        expect(zoneNumberAt(ZONES.places, {x: 0.45, y: 0.45})).toBeNull()
    })
})

describe('reviewLabelTerms', () => {
    it('marks each term on markers and shows where it belongs', () => {
        const review = reviewLabelTerms(MARKERS, {placements: {t1: {placeId: 'p1'}, t3: {placeId: 'p2'}}})
        expect(review.map(entry => [entry.term.id, entry.belongsTo, entry.given, entry.outcome])).toEqual([
            ['t1', 1, {kind: 'marker', number: 1}, 'correct'],
            ['t2', 2, {kind: 'none'}, 'missing'],
            ['t3', null, {kind: 'marker', number: 2}, 'wrong'],
        ])
    })

    it('marks a term on the wrong marker as wrong and a distractor left out as unused', () => {
        const review = reviewLabelTerms(MARKERS, {placements: {t1: {placeId: 'p2'}, t2: {placeId: 'p1'}}})
        expect(review.map(entry => entry.outcome)).toEqual(['wrong', 'wrong', 'unused'])
    })

    it('reads pins against the zones and names the zone a pin landed in', () => {
        const review = reviewLabelTerms(ZONES, {placements: {t1: {x: 0.2, y: 0.25}, t2: {x: 0.2, y: 0.2}, t3: {x: 0.5, y: 0.5}}})
        expect(review.map(entry => [entry.term.id, entry.given, entry.outcome])).toEqual([
            ['t1', {kind: 'point', point: {x: 0.2, y: 0.25}, zoneNumber: 1}, 'correct'],
            ['t2', {kind: 'point', point: {x: 0.2, y: 0.2}, zoneNumber: 1}, 'wrong'],
            ['t3', {kind: 'point', point: {x: 0.5, y: 0.5}, zoneNumber: null}, 'wrong'],
        ])
    })

    it('names the own zone of a term whose pin lies where its zone overlaps an earlier one', () => {
        const overlapping = readLabelSolution({
            mode: 'ZONES',
            places: [
                {id: 'p1', x: 0.4, y: 0.4, zone: {x: 0.4, y: 0.4, rx: 0.2, ry: 0.2}, termId: 't1'},
                {id: 'p2', x: 0.5, y: 0.5, zone: {x: 0.5, y: 0.5, rx: 0.1, ry: 0.1}, termId: 't2'},
            ],
            terms: TERMS,
        })
        const review = reviewLabelTerms(overlapping, {placements: {t2: {x: 0.5, y: 0.5}, t3: {x: 0.5, y: 0.5}}})
        expect(review.map(entry => [entry.term.id, entry.given, entry.outcome])).toEqual([
            ['t1', {kind: 'none'}, 'missing'],
            ['t2', {kind: 'point', point: {x: 0.5, y: 0.5}, zoneNumber: 2}, 'correct'],
            ['t3', {kind: 'point', point: {x: 0.5, y: 0.5}, zoneNumber: 1}, 'wrong'],
        ])
    })

    it('reads a marker that no longer exists as not placed', () => {
        const review = reviewLabelTerms(MARKERS, {placements: {t1: {placeId: 'gone'}}})
        expect(review[0]?.outcome).toBe('missing')
    })
})

describe('reviewMatchItems', () => {
    const config = {
        pointsPerCorrect: 1,
        items: [{id: 'i1', pictureKey: 'k1', termId: 't1'}, {id: 'i2', pictureKey: null, termId: 't2'}, {id: 'i3', pictureKey: 'k3', termId: 't3'}],
        terms: [...TERMS, {id: 't4', text: 'Falsch'}],
    }

    it('holds each picture with the learner term against its own', () => {
        const review = reviewMatchItems(config, {matches: {i1: 't1', i2: 't4'}})
        expect(review.map(entry => [entry.number, entry.given?.id ?? null, entry.expected?.id, entry.correct])).toEqual([
            [1, 't1', 't1', true],
            [2, 't4', 't2', false],
            [3, null, 't3', false],
        ])
    })

    it('reads an unusable configuration as no pictures', () => {
        expect(reviewMatchItems({}, {matches: {}})).toEqual([])
    })
})
