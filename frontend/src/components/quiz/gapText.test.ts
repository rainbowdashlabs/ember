/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {gapAnswersOf, gapTextProblem, gapVariantsOf, parseGapText, shownGapAnswer} from './gapText'

/** A gap text holds its answers in square brackets, read the way the server reads them. */
describe('gapText', () => {
    it('splits a text into its words and numbered gaps', () => {
        expect(parseGapText('Ein C-Schlauch ist [15 Meter] lang, ein B-Schlauch [ 20 Meter ].')).toEqual([
            {gap: false, text: 'Ein C-Schlauch ist '},
            {gap: true, answer: '15 Meter', number: 1},
            {gap: false, text: ' lang, ein B-Schlauch '},
            {gap: true, answer: '20 Meter', number: 2},
            {gap: false, text: '.'},
        ])
    })

    it('reads a bracket that is not closed as text', () => {
        expect(parseGapText('Druck [bar')).toEqual([{gap: false, text: 'Druck [bar'}])
        expect(gapAnswersOf('a [b] c [d')).toEqual(['b'])
    })

    it('names why a text cannot be saved', () => {
        expect(gapTextProblem('')).toBe('noGap')
        expect(gapTextProblem('Ohne Lücke ___')).toBe('noGap')
        expect(gapTextProblem('Eine [] leere Lücke')).toBe('emptyGap')
        expect(gapTextProblem('Eine [?] offene Lücke')).toBe('unknownGap')
        expect(gapTextProblem('Eine [volle] Lücke')).toBeNull()
    })
})

describe('gap variants', () => {
    it('splits a gap at the bar, shows the first variant and keeps each as right', () => {
        const text = 'Die Feuerwehr löscht [Brände | Feuer] und rettet [Menschen].'

        expect(gapAnswersOf(text)).toEqual(['Brände', 'Menschen'])
        expect(gapVariantsOf(text)).toEqual([['Brände', 'Feuer'], ['Menschen']])
        expect(shownGapAnswer('|Feuer')).toBe('Feuer')
        expect(gapTextProblem('Die [|] Wehr.')).toBe('emptyGap')
    })
})
