/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {
    emptyMatchAnswer,
    itemLetter,
    itemOfTerm,
    matchItemAt,
    matchTerm,
    parseMatchAnswer,
    resolveDrop,
    toMatchView,
    unmatchTerm,
} from './imageMatch'

const FULL = {
    pointsPerCorrect: 1,
    items: [
        {id: 'i1', pictureKey: 'k1', termId: 't1'},
        {id: 'i2', pictureKey: null, termId: 't2'},
    ],
    terms: [{id: 't1', text: 'Hohlstrahlrohr'}, {id: 't2', text: 'Verteiler'}, {id: 't3', text: 'Kupplung'}],
}

function reverse<T>(list: T[]): T[] {
    return [...list].reverse()
}

describe('toMatchView', () => {
    it('drops the solution from a full configuration and orders both lists', () => {
        const view = toMatchView(FULL, reverse)
        expect(view.items).toEqual([{id: 'i2', pictureKey: null}, {id: 'i1', pictureKey: 'k1'}])
        expect(view.terms.map(term => term.id)).toEqual(['t3', 't2', 't1'])
    })

    it('keeps the order of a test view, which is shuffled already', () => {
        const view = toMatchView(
            {items: [{id: 'b', pictureKey: 'kb'}, {id: 'a', pictureKey: null}], terms: [{id: 'y', text: 'Y'}, {id: 'x', text: 'X'}]},
            () => { throw new Error('a view is not ordered again') },
        )
        expect(view.items.map(item => item.id)).toEqual(['b', 'a'])
        expect(view.terms.map(term => term.id)).toEqual(['y', 'x'])
    })

    it('reads an unusable configuration as empty', () => {
        expect(toMatchView({items: 'no', terms: [{text: 'no id'}]})).toEqual({items: [], terms: []})
    })
})

describe('matching terms', () => {
    it('puts a term on a free picture', () => {
        expect(matchTerm(emptyMatchAnswer(), 'i1', 't1')).toEqual({matches: {i1: 't1'}})
    })

    it('sends the term on an occupied picture back to the list', () => {
        const next = matchTerm(matchTerm(emptyMatchAnswer(), 'i1', 't1'), 'i1', 't2')
        expect(next).toEqual({matches: {i1: 't2'}})
        expect(itemOfTerm(next, 't1')).toBeNull()
    })

    it('moves a matched term from one picture to another', () => {
        const next = matchTerm(matchTerm(emptyMatchAnswer(), 'i1', 't1'), 'i2', 't1')
        expect(next).toEqual({matches: {i2: 't1'}})
        expect(itemOfTerm(next, 't1')).toBe('i2')
    })

    it('takes a term back without touching the others', () => {
        const answer = matchTerm(matchTerm(emptyMatchAnswer(), 'i1', 't1'), 'i2', 't2')
        expect(unmatchTerm(answer, 't1')).toEqual({matches: {i2: 't2'}})
        expect(answer.matches.i1).toBe('t1')
    })
})

describe('parseMatchAnswer', () => {
    it('keeps the pairs that name a term and drops the rest', () => {
        expect(parseMatchAnswer({matches: {i1: 't1', i2: '', i3: 4}})).toEqual({matches: {i1: 't1'}})
    })

    it('reads anything else as an empty answer', () => {
        expect(parseMatchAnswer({text: ''})).toEqual(emptyMatchAnswer())
        expect(parseMatchAnswer(null)).toEqual(emptyMatchAnswer())
    })
})

describe('itemLetter', () => {
    it('names pictures like spreadsheet columns', () => {
        expect(itemLetter(0)).toBe('A')
        expect(itemLetter(25)).toBe('Z')
        expect(itemLetter(26)).toBe('AA')
        expect(itemLetter(27)).toBe('AB')
    })
})

describe('dropping a carried term', () => {
    const placed = matchTerm(emptyMatchAnswer(), 'i1', 't1')

    it('matches a term let go on a picture', () => {
        expect(resolveDrop(placed, 't2', 'i2')).toEqual({kind: 'matched', itemId: 'i2', answer: {matches: {i1: 't1', i2: 't2'}}})
    })

    it('sends a placed term let go beside every picture back to the list', () => {
        expect(resolveDrop(placed, 't1', null)).toEqual({kind: 'returned', answer: emptyMatchAnswer()})
    })

    it('leaves a term from the list where it was', () => {
        expect(resolveDrop(placed, 't2', null)).toEqual({kind: 'none'})
    })

    it('finds the picture from any element inside its tile', () => {
        const tile = document.createElement('button')
        tile.dataset.matchItem = 'i7'
        const inner = document.createElement('span')
        tile.append(inner)
        expect(matchItemAt(inner)).toBe('i7')
        expect(matchItemAt(document.createElement('div'))).toBeNull()
        expect(matchItemAt(null)).toBeNull()
    })
})
