/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {addEmptyTerm, newId, removeUntakenTerm, termText, untakenTerms} from './pictureTerms'

const terms = [{id: 'a', text: 'Axt'}, {id: 'b', text: 'Beil'}]

describe('pictureTerms', () => {
    it('rolls again until an id is free', () => {
        const rolls = ['a', 'b', 'c']
        expect(newId(['a', 'b'], () => rolls.shift() ?? 'x')).toBe('c')
    })

    it('adds an empty term with a free id', () => {
        const added = addEmptyTerm({terms}, ['a', 'b', 'p'])
        expect(added.terms).toHaveLength(3)
        expect(['a', 'b', 'p']).not.toContain(added.terms[2]?.id)
        expect(added.terms[2]?.text).toBe('')
    })

    it('lists and removes only untaken terms', () => {
        expect(untakenTerms(terms, ['a'])).toEqual([{id: 'b', text: 'Beil'}])
        expect(removeUntakenTerm({terms}, 'a', ['a']).terms).toHaveLength(2)
        expect(removeUntakenTerm({terms}, 'b', ['a']).terms).toEqual([{id: 'a', text: 'Axt'}])
    })

    it('reads a term text, empty for an unknown id', () => {
        expect(termText(terms, 'b')).toBe('Beil')
        expect(termText(terms, 'z')).toBe('')
    })
})
