/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {formulaCompletion, formulaProblem, quotedFormulaText} from './formula'

/** The shape of a formula, read as the server reads it, with the place a mistake starts. */
describe('formula shape', () => {
    it('reads well-formed formulas of either syntax', () => {
        expect(formulaProblem('', 'keys')).toBeNull()
        expect(formulaProblem('profile.16 != "weiblich" && profile.16 != "männlich"', 'keys')).toBeNull()
        expect(formulaProblem('if(age(member.birthDate) >= 18, "ja", concat("x", member.firstName))', 'keys')).toBeNull()
        expect(formulaProblem('age([Geburtsdatum]) * ([Erfahrung] == "fortgeschritten" ? 2 : 1)', 'bracketed')).toBeNull()
        expect(formulaProblem('!empty(a) || in(b, "x", "y") || true', 'keys')).toBeNull()
        expect(formulaProblem('"Sie sagte \\"Ja\\""  == x', 'keys')).toBeNull()
    })

    it('shows why and where a formula cannot be read', () => {
        expect(formulaProblem('a == ', 'keys')).toEqual({error: 'UNEXPECTED_END', position: 5})
        expect(formulaProblem('a "x"', 'keys')).toEqual({error: 'UNEXPECTED_TOKEN', position: 2})
        expect(formulaProblem('1 + "offen', 'keys')).toEqual({error: 'UNCLOSED_TEXT', position: 4})
        expect(formulaProblem('1 + [Name', 'bracketed')).toEqual({error: 'UNCLOSED_REFERENCE', position: 4})
        expect(formulaProblem('1 + abc', 'bracketed')).toEqual({error: 'UNKNOWN_NAME', position: 4})
        expect(formulaProblem('wenn(a, b)', 'keys')).toEqual({error: 'UNKNOWN_FUNCTION', position: 0})
        expect(formulaProblem('empty(a, b)', 'keys')).toEqual({error: 'ARGUMENT_COUNT', position: 0})
        expect(formulaProblem('(1 + 2', 'keys')).toEqual({error: 'UNCLOSED_PARENTHESIS', position: 0})
        expect(formulaProblem('1 # 2', 'keys')).toEqual({error: 'UNEXPECTED_CHARACTER', position: 2})
        expect(formulaProblem('1 + \uFF11', 'keys')).toEqual({error: 'UNEXPECTED_CHARACTER', position: 4})
        expect(formulaProblem('1 +\u00A02', 'keys')).toEqual({error: 'UNEXPECTED_CHARACTER', position: 3})
        expect(formulaProblem('9'.repeat(400), 'keys')).toEqual({error: 'UNEXPECTED_TOKEN', position: 0})
        expect(formulaProblem('('.repeat(200) + '1' + ')'.repeat(200), 'keys')?.error).toBe('TOO_DEEP')
    })
})

/** What the cursor is in the middle of, so the editor offers the right things. */
describe('formula completion', () => {
    it('offers references and functions for a word being typed', () => {
        expect(formulaCompletion('profile.16 != "x" && Gesch', 'keys')).toEqual({kind: 'reference', partial: 'Gesch', start: 21, opened: false})
        expect(formulaCompletion('age([Geb', 'bracketed')).toEqual({kind: 'reference', partial: 'Geb', start: 4, opened: true})
        expect(formulaCompletion('[Alter] * ', 'bracketed')).toEqual({kind: 'none'})
    })

    it('offers the values of a reference after == or != and within in()', () => {
        expect(formulaCompletion('profile.16 == ', 'keys'))
            .toEqual({kind: 'value', reference: 'profile.16', partial: '', start: 14, quoted: false})
        expect(formulaCompletion('profile.16 != "wei', 'keys'))
            .toEqual({kind: 'value', reference: 'profile.16', partial: 'wei', start: 14, quoted: true})
        expect(formulaCompletion('in([Geschlecht], "w", "', 'bracketed'))
            .toEqual({kind: 'value', reference: 'Geschlecht', partial: '', start: 22, quoted: true})
        expect(formulaCompletion('"x" == "', 'keys')).toEqual({kind: 'none'})
    })

    it('offers nothing within a closed text', () => {
        expect(formulaCompletion('a == "Gesch" ', 'keys')).toEqual({kind: 'none'})
    })
})

describe('quotedFormulaText', () => {
    it('escapes quotes and backslashes', () => {
        expect(quotedFormulaText('O\'Brien "Jr" \\')).toBe('"O\'Brien \\"Jr\\" \\\\"')
    })
})
