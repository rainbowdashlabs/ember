/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import type {MergedField} from '@/api/generated/schema'
import {actsFor, caredTabKind, leavesOpen} from './caredTab'

function question(readonly: boolean, readonlyAtStation = false): MergedField {
    return {readonly, readonlyAtStation} as MergedField
}

describe('caredTab', () => {
    it('is the whole profile of a lister and an extra tab only for a register reader who writes some answers', () => {
        expect(caredTabKind(true, false)).toBe('profile')
        expect(caredTabKind(true, true)).toBe('profile')
        expect(caredTabKind(false, true)).toBe('cared')
        expect(caredTabKind(false, false)).toBeNull()
    })

    it('counts a form as open where a question is neither locked nor kept by the association', () => {
        expect(leavesOpen([question(true), question(false)])).toBe(true)
        expect(leavesOpen([question(true), question(false, true)])).toBe(false)
        expect(leavesOpen([])).toBe(false)
    })

    it('acts for oneself and for the wards, and for nobody else', () => {
        expect(actsFor(3, 3, [])).toBe(true)
        expect(actsFor(7, 3, [7, 9])).toBe(true)
        expect(actsFor(8, 3, [7, 9])).toBe(false)
    })
})
