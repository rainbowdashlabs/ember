/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {emptyRestriction} from '@/components/input/restriction'
import {namesAnybody, runAudienceOf} from './runAudience'

describe('runAudienceOf', () => {
    it('leaves out empty parts and keeps the mode', () => {
        const selection = {...emptyRestriction(), groupIds: [7], mode: 'OR' as const}

        expect(runAudienceOf(selection)).toEqual({
            memberIds: undefined,
            userTypes: undefined,
            groupIds: [7],
            tagIds: undefined,
            mode: 'OR',
        })
    })
})

describe('namesAnybody', () => {
    it('is false for an empty selection and true once one member is named', () => {
        expect(namesAnybody(emptyRestriction())).toBe(false)
        expect(namesAnybody({...emptyRestriction(), memberIds: [4]})).toBe(true)
    })
})
