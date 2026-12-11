/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {chipTextAsFormula, formulaAsChipText, formulaAsStoredText, formulaAsText, ifParts, ifToken, readsAsFormula, textAsFormula} from './templateFormulas'

/** Formulas of a template as text with chips, and back. */
describe('template formulas', () => {
    it('writes the keys of a condition as chips and back, texts and functions left alone', () => {
        const formula = 'profile.16 != "a.b" && !empty(member.email|short) || true'
        const chips = formulaAsChipText(formula)

        expect(chips).toBe('{{profile.16}} != "a.b" && !empty({{member.email|short}}) || true')
        expect(chipTextAsFormula(chips)).toBe(formula)
        expect(chipTextAsFormula('{{coalesce(a, b)}} == "x"')).toBe('coalesce(a, b) == "x"')
    })

    it('turns a text with placeholders into the formula that prints it, and back', () => {
        expect(textAsFormula('Hallo {{member.firstName}}!')).toBe('concat("Hallo ", member.firstName, "!")')
        expect(textAsFormula('Sie sagte "Ja"')).toBe('"Sie sagte \\"Ja\\""')
        expect(textAsFormula('{{member.lastName}}')).toBe('member.lastName')
        expect(textAsFormula('')).toBe('""')
        expect(textAsFormula('{{member.firstName}} {{member.lastName}}')).toBe('concat(member.firstName, " ", member.lastName)')
        expect(formulaAsText('concat(member.firstName, " ", member.lastName)')).toBe('{{member.firstName}} {{member.lastName}}')

        expect(formulaAsText('concat("Hallo ", member.firstName, "!")')).toBe('Hallo {{member.firstName}}!')
        expect(formulaAsText('"Sie sagte \\"Ja\\""')).toBe('Sie sagte "Ja"')
        expect(formulaAsText('coalesce(a, b)')).toBeNull()
        expect(formulaAsStoredText('coalesce(a, b)')).toBe('{{coalesce(a, b)}}')
        expect(formulaAsStoredText('x}} y')).toBe('{{concat(x}} y)}}')
        expect(formulaAsText('age(member.birthDate) + 1')).toBeNull()
    })

    it('splits an if into its parts and puts them together again', () => {
        expect(ifParts('a == "x, y", concat("b", c), "d"')).toEqual({condition: 'a == "x, y"', then: 'concat("b", c)', otherwise: '"d"'})
        expect(ifParts('a, "b"')).toEqual({condition: 'a', then: '"b"', otherwise: null})
        expect(ifParts('a')).toBeNull()
        expect(ifToken({condition: 'a', then: '"b"', otherwise: null})).toBe('if(a, "b")')
        expect(ifToken({condition: 'a', then: '"b"', otherwise: 'c'})).toBe('if(a, "b", c)')
    })

    it('stores a formula as plain text where it can, as one function, or inside concat', () => {
        expect(formulaAsStoredText('concat("Herr ", member.lastName)')).toBe('Herr {{member.lastName}}')
        expect(formulaAsStoredText('join(", ", a, b)')).toBe('{{join(", ", a, b)}}')
        expect(formulaAsStoredText('age(member.birthDate) + 1')).toBe('{{concat(age(member.birthDate) + 1)}}')
        expect(formulaAsStoredText('  ')).toBe('')
    })

    it('reads a text as a formula only where it is one function placeholder and nothing else', () => {
        expect(readsAsFormula('{{join(", ", a, b)}}')).toBe(true)
        expect(readsAsFormula('{{age(member.birthDate)}}')).toBe(true)
        expect(readsAsFormula('x {{join(", ", a, b)}}')).toBe(false)
        expect(readsAsFormula('{{if(a, "b")}}')).toBe(false)
        expect(readsAsFormula('{{member.firstName}}')).toBe(false)
        expect(readsAsFormula('')).toBe(false)
    })
})
