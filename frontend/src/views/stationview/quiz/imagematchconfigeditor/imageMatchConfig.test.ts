/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {
    addDistractor,
    addItem,
    distractorTerms,
    emptyImageMatch,
    type ImageMatchDraft,
    imageMatchPoints,
    pictureKeys,
    readImageMatch,
    removeDistractor,
    removeItem,
    setPictureKey,
    termTextOf,
    unusedPictureKeys, addNamedItem, termFromFileName} from './imageMatchConfig'

function twoItems(): ImageMatchDraft {
    return {
        items: [
            {id: 'i1', pictureKey: 'k1', termId: 't1'},
            {id: 'i2', pictureKey: null, termId: 't2'},
        ],
        terms: [{id: 't1', text: 'B-Schlauch'}, {id: 't2', text: 'C-Schlauch'}, {id: 't3', text: 'D-Schlauch'}],
        pointsPerCorrect: 1.5,
    }
}

describe('readImageMatch', () => {
    it('fills in what a config being set up leaves out', () => {
        expect(readImageMatch({})).toEqual(emptyImageMatch())
        expect(readImageMatch({items: null, terms: null, pointsPerCorrect: -1})).toEqual(emptyImageMatch())
    })

    it('keeps what is there', () => {
        expect(readImageMatch(twoItems())).toEqual(twoItems())
    })
})

describe('imageMatchPoints', () => {
    it('scores each picture once', () => {
        expect(imageMatchPoints(twoItems())).toBe(3)
        expect(imageMatchPoints({})).toBe(0)
    })
})

describe('addItem', () => {
    it('adds a picture without a file and an empty term of its own', () => {
        const {draft, itemId} = addItem(emptyImageMatch())
        const item = draft.items[0]
        expect(item).toMatchObject({id: itemId, pictureKey: null})
        expect(draft.terms).toEqual([{id: item?.termId, text: ''}])
        expect(item?.termId).not.toBe(itemId)
    })

    it('never reuses an id of a picture or a term', () => {
        const rolls = ['i1', 't3', 'term', 'term', 'item']
        const {draft, itemId} = addItem(twoItems(), () => rolls.shift() ?? 'x')
        expect(itemId).toBe('item')
        expect(draft.items[2]?.termId).toBe('term')
    })
})

describe('removeItem', () => {
    it('takes the term of the picture along', () => {
        const draft = removeItem(twoItems(), 'i1')
        expect(draft.items.map(item => item.id)).toEqual(['i2'])
        expect(draft.terms.map(term => term.id)).toEqual(['t2', 't3'])
    })
})

describe('pictures', () => {
    it('get and lose their key', () => {
        expect(pictureKeys(setPictureKey(twoItems(), 'i2', 'k2'))).toEqual(['k1', 'k2'])
        expect(pictureKeys(setPictureKey(twoItems(), 'i1', null))).toEqual([])
    })

    it('that are no longer shown are offered for deletion, and only those the question named', () => {
        expect(unusedPictureKeys(['k1', 'k2', 'k2'], ['k2', 'k3'])).toEqual(['k1'])
        expect(unusedPictureKeys([], ['k3'])).toEqual([])
    })
})

describe('distractors', () => {
    it('are the terms no picture takes', () => {
        expect(distractorTerms(twoItems()).map(term => term.id)).toEqual(['t3'])
        expect(distractorTerms(addDistractor(twoItems()))).toHaveLength(2)
    })

    it('are removed alone and never take a picture term with them', () => {
        expect(removeDistractor(twoItems(), 't3').terms).toHaveLength(2)
        expect(removeDistractor(twoItems(), 't1')).toEqual(twoItems())
    })
})

describe('termTextOf', () => {
    it('reads the term of a picture', () => {
        const draft = twoItems()
        const [first] = draft.items
        expect(first && termTextOf(draft, first)).toBe('B-Schlauch')
    })
})

/** Picking several pictures at once adds one pair per picture, named after its file. */
describe('pairs from picked files', () => {
    it('reads a term from a file name', () => {
        expect(termFromFileName('Hydranten-Schild_rot.png')).toBe('Hydranten Schild rot')
        expect(termFromFileName('C-Rohr.final.jpg')).toBe('C Rohr.final')
    })

    it('adds a pair with its term filled in', () => {
        let token = 0
        const {draft, itemId} = addNamedItem(emptyImageMatch(), 'Verteiler', () => `t${token++}`)

        const item = draft.items.find(entry => entry.id === itemId)!
        expect(draft.terms.find(term => term.id === item.termId)?.text).toBe('Verteiler')
    })
})
