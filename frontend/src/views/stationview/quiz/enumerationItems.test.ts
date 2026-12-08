/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {expectedItemsOf} from './enumerationItems'

const answers = ['Wasser', 'Schaum', 'Pulver', 'Kohlendioxid', 'Sand']

describe('expectedItemsOf', () => {
    it('counts the expected items, never more than there are answers, and every answer without a number', () => {
        expect(expectedItemsOf({answers, requiredCount: 3})).toBe(3)
        expect(expectedItemsOf({answers, requiredCount: 9})).toBe(5)
        expect(expectedItemsOf({answers, requiredCount: 0})).toBe(5)
        expect(expectedItemsOf({answers})).toBe(5)
    })
})
