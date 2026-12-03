/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import type {PracticalRun} from '@/api/generated/schema'
import {parseThreshold, releasesAttempts, runChoices} from './practicalSettings'

const RUN: PracticalRun = {id: 4, name: 'Frühjahr', protocol: 'Leistungsabzeichen', date: '2026-04-11', open: true}

/** The threshold reads as none or a whole percent, and only a change of run with counted attempts asks first. */
describe('practicalSettings', () => {
    it.each([
        ['', {value: null, valid: true}],
        [' ', {value: null, valid: true}],
        [0, {value: 0, valid: true}],
        ['100', {value: 100, valid: true}],
        [101, {value: null, valid: false}],
        ['-1', {value: null, valid: false}],
        ['50.5', {value: null, valid: false}],
    ])('reads the threshold %o', (raw, expected) => {
        expect(parseThreshold(raw)).toEqual(expected)
    })

    it('asks first only when the run changes and attempts count an entry', () => {
        const settings = {runId: 4, run: RUN, passThreshold: null, linkedAttempts: 2}
        expect(releasesAttempts(settings, 4)).toBe(false)
        expect(releasesAttempts(settings, 7)).toBe(true)
        expect(releasesAttempts(settings, null)).toBe(true)
        expect(releasesAttempts({...settings, linkedAttempts: 0}, 7)).toBe(false)
    })

    it('keeps a run closed since in the choices', () => {
        const closed = {...RUN, id: 2, open: false}
        expect(runChoices([RUN], closed)).toEqual([closed, RUN])
        expect(runChoices([RUN], RUN)).toEqual([RUN])
        expect(runChoices([RUN], null)).toEqual([RUN])
    })
})
