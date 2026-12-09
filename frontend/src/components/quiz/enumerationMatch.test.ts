/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {enumerationInOrder, enumerationPieces, jaroWinkler, matchEnumeration, orderBonusOf} from './enumerationMatch'

const chain = ['Sofortmaßnahmen', 'Notruf', 'Erste Hilfe', 'Rettungsdienst', 'Krankenhaus']
const oneLine = 'Eigenschutz und Absichern, Erste Hilfe und Sofortmaßnahmen, Weitere erste Hilfe, Übergabe an den Rettungsdienst und das KRankenhaus'

describe('matchEnumeration', () => {
    it('takes every filled field as a piece, trimmed', () => {
        expect(enumerationPieces(['a, b', '', ' d '])).toEqual(['a, b', 'd'])
    })

    it('finds several answers in one piece, in any case, each once', () => {
        expect(matchEnumeration(chain, [oneLine], 5).map(piece => piece.named)).toEqual([[2, 0, 3, 4]])
    })

    it('earns the order points only with every expected answer named in its order', () => {
        const inOrder = (fields: string[], expected: number) => enumerationInOrder(matchEnumeration(chain, fields, expected), expected)
        expect(inOrder(['Sofortmaßnahmen', 'Notruf', 'Erste Hilfe', 'Rettungsdienst', 'Krankenhaus'], 5)).toBe(true)
        expect(inOrder(['Sofortmaßnahmen', 'Erste Hilfe', 'Notruf', 'Rettungsdienst', 'Krankenhaus'], 5)).toBe(false)
        expect(inOrder(['Sofortmaßnahmen', 'Notruf'], 5)).toBe(false)
        expect(orderBonusOf({orderedRequired: true})).toBe(1)
        expect(orderBonusOf({orderedRequired: true, orderPoints: 2})).toBe(2)
        expect(orderBonusOf({orderPoints: 2})).toBe(0)
    })

    it('forgives a typo in a longer answer but not a different short word', () => {
        expect(matchEnumeration(['Wasser', 'Sand'], ['Waser', 'Send'], 2).map(piece => piece.named)).toEqual([[0], []])
        expect(jaroWinkler('rettungsdienstes', 'rettungsdienst')).toBeGreaterThan(0.9)
    })

    it('reads only as many pieces as items are expected', () => {
        const pieces = matchEnumeration(['Wasser', 'Schaum'], ['Sand', 'Erde', 'Wasser'], 2)
        expect(pieces.map(piece => piece.read)).toEqual([true, true, false])
        expect(pieces.flatMap(piece => piece.named)).toEqual([])
    })
})
