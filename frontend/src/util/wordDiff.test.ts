/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {wordDiff} from './wordDiff'

/** A rewrite is shown as the words that stayed, went and came. */
describe('wordDiff', () => {
    it('marks the words that changed and keeps the rest', () => {
        expect(wordDiff('Ein C-Schlauch ist 20 Meter lang', 'Ein C-Schlauch ist 15 Meter lang')).toEqual([
            {text: 'Ein C-Schlauch ist ', kind: 'same'},
            {text: '20', kind: 'removed'},
            {text: '15', kind: 'added'},
            {text: ' Meter lang', kind: 'same'},
        ])
    })

    it('shows a text that came or went whole', () => {
        expect(wordDiff('', 'neu')).toEqual([{text: 'neu', kind: 'added'}])
        expect(wordDiff('alt', '')).toEqual([{text: 'alt', kind: 'removed'}])
        expect(wordDiff('gleich', 'gleich')).toEqual([{text: 'gleich', kind: 'same'}])
    })
})
