/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment node */
import {describe, expect, it} from 'vitest'
import {choiceMarks, connectMarks, enumerationMarks, gapMarks, orderMarks, trueFalseMarks} from './answerMarks'

/** The marks follow the grader's rules for every type the grader grades. */
describe('answerMarks', () => {
    it('marks a chosen right option, a chosen wrong one and a right one left out', () => {
        expect(choiceMarks([{correct: true}, {correct: true}, {correct: false}, {correct: false}], new Set([0, 2])))
            .toEqual(['right', 'missed', 'wrong', null])
    })

    it('marks the chosen button of a true or false question and the right one when it was not chosen', () => {
        expect(trueFalseMarks(true, false)).toEqual({true: 'missed', false: 'wrong'})
        expect(trueFalseMarks(false, false)).toEqual({true: null, false: 'right'})
    })

    it('compares gaps trimmed and without regard to case, and names the word of a wrong or empty gap', () => {
        expect(gapMarks(['15 Meter', 'B'], {'0': ' 15 meter ', '1': 'C'}))
            .toEqual([{mark: 'right', expected: '15 Meter'}, {mark: 'wrong', expected: 'B'}])
        expect(gapMarks(['A'], {})).toEqual([{mark: 'missed', expected: 'A'}])
    })

    it('marks ordered items by their place and names the place a wrong one belongs to', () => {
        expect(orderMarks([0, 2, 1])).toEqual([
            {mark: 'right', place: 1}, {mark: 'wrong', place: 3}, {mark: 'wrong', place: 2},
        ])
    })

    it('matches pairs on the text of the right term', () => {
        expect(connectMarks([{left: 'LF', right: 'Löschfahrzeug'}, {left: 'DLK', right: 'Drehleiter'}, {left: 'RW', right: 'Rüstwagen'}],
            {'0': 'Löschfahrzeug', '1': 'Rüstwagen'}))
            .toEqual([
                {mark: 'right', expected: 'Löschfahrzeug', given: 'Löschfahrzeug'},
                {mark: 'wrong', expected: 'Drehleiter', given: 'Rüstwagen'},
                {mark: 'missed', expected: 'Rüstwagen', given: null},
            ])
    })

    it('marks enumeration entries, leaves uncounted ones unmarked and lists the missing answers', () => {
        expect(enumerationMarks(['Mastwurf', 'Ankerstich', 'Achterknoten'], 'ankerstich\nKreuzknoten\n\nMastwurf\nPalstek', {requiredCount: 3}))
            .toEqual({
                entries: [
                    {text: 'ankerstich', mark: 'right'},
                    {text: 'Kreuzknoten', mark: 'wrong'},
                    {text: 'Mastwurf', mark: 'right'},
                    {text: 'Palstek', mark: null},
                ],
                missing: ['Achterknoten'],
                inOrder: null,
            })
        expect(enumerationMarks(['A', 'B'], 'B\nA', {ordered: true})).toMatchObject({entries: [{mark: 'right'}, {mark: 'right'}], inOrder: false})
        expect(enumerationMarks(['A', 'B'], 'A\nB', {ordered: true}).inOrder).toBe(true)
        expect(enumerationMarks(['A', 'B', 'C', 'D', 'E'], 'A\nC\nE', {requiredCount: 3}).missing).toEqual([])
    })
})

describe('gapMarks with variants', () => {
    it('counts a gap right for any of its variants', () => {
        expect(gapMarks(['Brände', 'Menschen'], {'0': 'feuer', '1': 'Tiere'}, [['Brände', 'Feuer'], ['Menschen']]).map(mark => mark.mark))
            .toEqual(['right', 'wrong'])
    })
})
