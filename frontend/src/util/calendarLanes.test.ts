/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {assignLanes} from './calendarLanes'

/** Bars are stacked into the first lane that is free when they start. */
describe('assignLanes', () => {
    it('stacks overlapping bars and reuses a lane once its bar has ended', () => {
        expect(assignLanes([{start: 1, end: 3}, {start: 2, end: 4}, {start: 4, end: 5}, {start: 5, end: 6}])).toEqual([0, 1, 0, 1])
    })

    it('keeps a bar starting on the last day of another out of its lane', () => {
        expect(assignLanes([{start: 1, end: 3}, {start: 3, end: 3}])).toEqual([0, 1])
    })
})
