/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {
    chipStyle,
    emptyLabelAnswer,
    parseLabelAnswer,
    placeAtPoint,
    placeOnMarker,
    removePlacement,
    termOnMarker,
    toLabelView,
} from './imageLabel'

const FULL_MARKERS = {
    mode: 'MARKERS',
    pointsPerCorrect: 1,
    places: [
        {id: 'p1', x: 0.1, y: 0.2, zone: null, termId: 't1'},
        {id: 'p2', x: 0.5, y: 0.6, zone: null, termId: 't2'},
    ],
    terms: [{id: 't1', text: 'Pumpe'}, {id: 't2', text: 'Saugstutzen'}, {id: 't3', text: 'Ablenker'}],
}

describe('toLabelView', () => {
    it('drops the solution from a full configuration and orders its terms', () => {
        const view = toLabelView(FULL_MARKERS, terms => [...terms].reverse())
        expect(view.mode).toBe('MARKERS')
        expect(view.places).toEqual([{id: 'p1', x: 0.1, y: 0.2}, {id: 'p2', x: 0.5, y: 0.6}])
        expect(view.terms.map(term => term.id)).toEqual(['t3', 't2', 't1'])
    })

    it('leaves out the places of a full configuration with zones', () => {
        const zones = {...FULL_MARKERS, mode: 'ZONES', places: [{id: 'p1', x: 0.3, y: 0.3, zone: {x: 0.3, y: 0.3, rx: 0.1, ry: 0.1}, termId: 't1'}]}
        expect(toLabelView(zones, terms => terms).places).toEqual([])
    })

    it('keeps the order of a test view, which is shuffled already', () => {
        const view = toLabelView(
            {mode: 'MARKERS', places: [{id: 'p1', x: 0.1, y: 0.1}], terms: [{id: 'b', text: 'B'}, {id: 'a', text: 'A'}]},
            () => { throw new Error('a view is not ordered again') },
        )
        expect(view.terms.map(term => term.id)).toEqual(['b', 'a'])
    })

    it('reads a missing mode as markers and an unusable configuration as empty', () => {
        expect(toLabelView({}, terms => terms)).toEqual({mode: 'MARKERS', places: [], terms: []})
    })

    it('holds positions outside the picture inside it', () => {
        const view = toLabelView({mode: 'MARKERS', places: [{id: 'p', x: -2, y: 7}], terms: []})
        expect(view.places).toEqual([{id: 'p', x: 0, y: 1}])
    })
})

describe('placing terms', () => {
    it('puts a term on a free marker', () => {
        expect(placeOnMarker(emptyLabelAnswer(), 't1', 'p1')).toEqual({placements: {t1: {placeId: 'p1'}}})
    })

    it('sends the term on an occupied marker back to the list', () => {
        const answer = placeOnMarker(emptyLabelAnswer(), 't1', 'p1')
        const next = placeOnMarker(answer, 't2', 'p1')
        expect(next).toEqual({placements: {t2: {placeId: 'p1'}}})
        expect(termOnMarker(next, 'p1')).toBe('t2')
    })

    it('moves a placed term from one marker to another', () => {
        const answer = placeOnMarker(emptyLabelAnswer(), 't1', 'p1')
        expect(placeOnMarker(answer, 't1', 'p2')).toEqual({placements: {t1: {placeId: 'p2'}}})
        expect(termOnMarker(placeOnMarker(answer, 't1', 'p2'), 'p1')).toBeNull()
    })

    it('puts a term at a point held inside the picture', () => {
        expect(placeAtPoint(emptyLabelAnswer(), 't1', {x: 1.4, y: -0.2})).toEqual({placements: {t1: {x: 1, y: 0}}})
    })

    it('takes a term back without touching the others', () => {
        const answer = placeAtPoint(placeOnMarker(emptyLabelAnswer(), 't1', 'p1'), 't2', {x: 0.4, y: 0.4})
        expect(removePlacement(answer, 't1')).toEqual({placements: {t2: {x: 0.4, y: 0.4}}})
        expect(answer.placements.t1).toEqual({placeId: 'p1'})
    })
})

describe('parseLabelAnswer', () => {
    it('reads markers and points and drops what is neither', () => {
        expect(parseLabelAnswer({placements: {a: {placeId: 'p1'}, b: {x: 0.2, y: 0.3}, c: {x: 'no'}, d: 4}}))
            .toEqual({placements: {a: {placeId: 'p1'}, b: {x: 0.2, y: 0.3}}})
    })

    it('reads anything else as an empty answer', () => {
        expect(parseLabelAnswer({text: ''})).toEqual(emptyLabelAnswer())
        expect(parseLabelAnswer(null)).toEqual(emptyLabelAnswer())
    })
})

describe('chipStyle', () => {
    it('puts the chip under its point, lined up with it near an edge and above it near the bottom', () => {
        expect(chipStyle({x: 0.5, y: 0.5}).transform).toBe('translate(-50%, 1.1rem)')
        expect(chipStyle({x: 0.1, y: 0.5}).transform).toBe('translate(-0.9rem, 1.1rem)')
        expect(chipStyle({x: 0.9, y: 0.9}).transform).toBe('translate(calc(-100% + 0.9rem), calc(-100% - 1.1rem))')
        expect(chipStyle({x: 0.25, y: 0.5}).left).toBe('25%')
    })

    it('keeps a chip narrower than the gap to the next point in its row', () => {
        const left = {x: 0.4, y: 0.3}
        const right = {x: 0.58, y: 0.31}
        const below = {x: 0.41, y: 0.6}
        expect(chipStyle(left, [left, right, below]).maxWidth).toBe('16%')
        expect(chipStyle(below, [left, right, below]).maxWidth).toBe('45%')
        expect(chipStyle(left, [left, {x: 0.42, y: 0.3}]).maxWidth).toBe('14%')
    })
})
