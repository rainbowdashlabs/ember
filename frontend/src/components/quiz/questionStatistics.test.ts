/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {sharePercent, shareVariant} from './questionStatistics'

/** A share is coloured by how well it went and written as whole percent. */
describe('questionStatistics', () => {
    it('colours a share nearly always right, at least half, or less', () => {
        expect(shareVariant(0.95)).toBe('success')
        expect(shareVariant(0.9)).toBe('success')
        expect(shareVariant(0.5)).toBe('info')
        expect(shareVariant(0.49)).toBe('error')
        expect(shareVariant(0)).toBe('error')
    })

    it('writes a share as whole percent and a dash without one', () => {
        expect(sharePercent(0.624)).toBe('62 %')
        expect(sharePercent(1)).toBe('100 %')
        expect(sharePercent(null)).toBe('–')
        expect(sharePercent(undefined)).toBe('–')
    })
})
