/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {refOfHit} from './pickedDocuments'
import type {KbFile} from '@/api/generated/schema'

const file = {id: 12} as KbFile

/** A hit is named for the agent the way its wiki tools name documents. */
describe('refOfHit', () => {
    it('names an own document by its id', () => {
        expect(refOfHit({file, sourceStationUid: null})).toBe('wiki:12')
    })

    it('names a partner document by its partner and its id there', () => {
        expect(refOfHit({file, sourceStationUid: 'abc'})).toBe('partner:abc:12')
    })
})
