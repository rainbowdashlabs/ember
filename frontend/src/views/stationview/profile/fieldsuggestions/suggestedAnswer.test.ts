/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {decodedAnswer} from './suggestedAnswer'

describe('decodedAnswer', () => {
    it('unwraps a written answer and reads a stored yes or number as text', () => {
        expect(decodedAnswer('"2027-01-01"')).toBe('2027-01-01')
        expect(decodedAnswer('true')).toBe('true')
        expect(decodedAnswer('44')).toBe('44')
    })

    it('reads nothing as empty and keeps what is no JSON document', () => {
        expect(decodedAnswer(null)).toBe('')
        expect(decodedAnswer('')).toBe('')
        expect(decodedAnswer('null')).toBe('')
        expect(decodedAnswer('B, BE')).toBe('B, BE')
    })
})
