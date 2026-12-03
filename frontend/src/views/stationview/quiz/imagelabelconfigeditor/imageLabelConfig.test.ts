/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {LabelMode} from '@/api/generated/schema'
import {DEFAULT_RADIUS} from './labelGeometry'
import {
    addDistractor,
    addPlace,
    distractorTerms,
    emptyImageLabel,
    imageLabelPoints,
    type ImageLabelDraft,
    movePlace,
    newLabelId,
    readImageLabel,
    removeDistractor,
    removePlace,
    setZone,
    termTextOf,
    withMode,
} from './imageLabelConfig'
import {hasRepeatedTerms, missingTerms, randomToken, renameTerm, termsComplete} from '../pictureTerms'

function twoPlaces(mode: LabelMode = LabelMode.MARKERS): ImageLabelDraft {
    return {
        mode,
        places: [
            {id: 'p1', termId: 't1', x: 0.1, y: 0.2, zone: null},
            {id: 'p2', termId: 't2', x: 0.5, y: 0.5, zone: {x: 0.5, y: 0.5, rx: 0.1, ry: 0.2}},
        ],
        terms: [{id: 't1', text: 'Saugkorb'}, {id: 't2', text: 'Kupplung'}, {id: 't3', text: 'Strahlrohr'}],
        pointsPerCorrect: 2,
    }
}

describe('readImageLabel', () => {
    it('fills in what a config being set up leaves out', () => {
        expect(readImageLabel({})).toEqual(emptyImageLabel())
        expect(readImageLabel({mode: null, places: null, terms: null, pointsPerCorrect: 0})).toEqual(emptyImageLabel())
    })

    it('keeps what is there', () => {
        const draft = twoPlaces(LabelMode.ZONES)
        expect(readImageLabel(draft)).toEqual(draft)
    })
})

describe('imageLabelPoints', () => {
    it('scores each place once', () => {
        expect(imageLabelPoints(twoPlaces())).toBe(4)
        expect(imageLabelPoints({places: [{id: 'a'}], pointsPerCorrect: 0.5})).toBe(0.5)
        expect(imageLabelPoints({})).toBe(0)
    })
})

describe('ids', () => {
    it('are random strings of letters and digits', () => {
        const first = randomToken()
        expect(first).toMatch(/^[a-z0-9]{12}$/)
        expect(randomToken()).not.toBe(first)
    })

    it('never repeat an id of a place or a term', () => {
        const rolls = ['p1', 't3', 'fresh']
        expect(newLabelId(twoPlaces(), () => rolls.shift() ?? 'x')).toBe('fresh')
    })
})

describe('addPlace', () => {
    it('adds a marker with an empty term of its own, never sharing an id', () => {
        const {draft, placeId} = addPlace(emptyImageLabel(), {x: 0.3, y: 0.4})
        const place = draft.places[0]
        expect(place).toMatchObject({id: placeId, x: 0.3, y: 0.4, zone: null})
        expect(draft.terms).toEqual([{id: place?.termId, text: ''}])
        expect(place?.termId).not.toBe(placeId)
    })

    it('gives a place in zone mode a small zone around the point', () => {
        const {draft} = addPlace(withMode(emptyImageLabel(), LabelMode.ZONES), {x: 0.3, y: 0.4})
        expect(draft.places[0]?.zone).toEqual({x: 0.3, y: 0.4, rx: DEFAULT_RADIUS, ry: DEFAULT_RADIUS})
    })

    it('puts a place with a drawn zone at its centre', () => {
        const zone = {x: 0.6, y: 0.7, rx: 0.1, ry: 0.05}
        const {draft} = addPlace(emptyImageLabel(), {x: 0, y: 0}, zone)
        expect(draft.places[0]).toMatchObject({x: 0.6, y: 0.7, zone})
    })
})

describe('moving and zones', () => {
    it('moves a marker', () => {
        expect(movePlace(twoPlaces(), 'p1', {x: 0.9, y: 0.9}).places[0]).toMatchObject({x: 0.9, y: 0.9, zone: null})
    })

    it('takes a zone along with its place', () => {
        const moved = movePlace(twoPlaces(), 'p2', {x: 0.2, y: 0.3}).places[1]
        expect(moved?.zone).toEqual({x: 0.2, y: 0.3, rx: 0.1, ry: 0.2})
    })

    it('centres a place on the zone it is given', () => {
        const zone = {x: 0.4, y: 0.6, rx: 0.2, ry: 0.1}
        expect(setZone(twoPlaces(), 'p1', zone).places[0]).toMatchObject({x: 0.4, y: 0.6, zone})
    })
})

describe('removePlace', () => {
    it('takes the term of the place along and leaves the rest', () => {
        const draft = removePlace(twoPlaces(), 'p1')
        expect(draft.places.map(place => place.id)).toEqual(['p2'])
        expect(draft.terms.map(term => term.id)).toEqual(['t2', 't3'])
    })
})

describe('distractors', () => {
    it('are the terms no place takes', () => {
        expect(distractorTerms(twoPlaces()).map(term => term.id)).toEqual(['t3'])
    })

    it('are added empty and removed alone', () => {
        const added = addDistractor(twoPlaces())
        expect(distractorTerms(added)).toHaveLength(2)
        expect(removeDistractor(added, 't3').terms.map(term => term.id)).not.toContain('t3')
    })

    it('never take a place term with them', () => {
        expect(removeDistractor(twoPlaces(), 't1')).toEqual(twoPlaces())
    })
})

describe('terms', () => {
    it('are renamed and read per place', () => {
        const draft = renameTerm(twoPlaces(), 't1', 'Verteiler')
        const [first] = draft.places
        expect(first && termTextOf(draft, first)).toBe('Verteiler')
    })
})

describe('withMode', () => {
    it('gives every place a zone when switching to zones and keeps them when switching back', () => {
        const zones = withMode(twoPlaces(), LabelMode.ZONES)
        expect(zones.places[0]?.zone).toEqual({x: 0.1, y: 0.2, rx: DEFAULT_RADIUS, ry: DEFAULT_RADIUS})
        expect(zones.places[1]?.zone).toEqual({x: 0.5, y: 0.5, rx: 0.1, ry: 0.2})
        expect(withMode(zones, LabelMode.MARKERS)).toEqual({...zones, mode: LabelMode.MARKERS})
    })
})

describe('missingTerms', () => {
    it('collects the terms still without text', () => {
        const draft = renameTerm(addDistractor(twoPlaces()), 't1', '  ')
        const missing = missingTerms(draft)
        expect(missing.has('t1')).toBe(true)
        expect(missing.size).toBe(2)
        expect(termsComplete(draft)).toBe(false)
    })

    it('is empty once every term has a text', () => {
        expect(missingTerms(twoPlaces()).size).toBe(0)
        expect(termsComplete(twoPlaces())).toBe(true)
        expect(termsComplete(emptyImageLabel())).toBe(true)
    })
})

describe('hasRepeatedTerms', () => {
    it('finds two terms reading the same, ignoring case and spaces', () => {
        expect(hasRepeatedTerms(twoPlaces())).toBe(false)
        expect(hasRepeatedTerms(renameTerm(twoPlaces(), 't3', ' saugkorb '))).toBe(true)
    })

    it('leaves empty terms out', () => {
        expect(hasRepeatedTerms(addDistractor(addDistractor(twoPlaces())))).toBe(false)
    })
})
