/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, beforeEach, describe, expect, it} from 'vitest'
import {endFollower} from './endFollower'

const originalZone = process.env.TZ

beforeEach(() => {
    process.env.TZ = 'Europe/Berlin'
})
afterEach(() => {
    process.env.TZ = originalZone
})

/**
 * Changing only the start of an appointment used to leave its end behind, and the form then refused it
 * for ending before it begins until the end was changed as well.
 */
/** A start and end with the end following each start set through it. */
function span(startAt: string, endAt: string) {
    const held = {start: startAt, end: endAt}
    const follow = endFollower(() => held.end, moved => (held.end = moved))
    return {
        held,
        setStart(value: string) {
            follow(held.start, value)
            held.start = value
        },
    }
}

describe('endFollower', () => {
    it('moves the end by as much as the start', () => {
        const range = span('2026-11-16T18:00', '2026-11-16T21:00')

        range.setStart('2026-11-20T19:00')

        expect(range.held.end).toBe('2026-11-20T22:00')
    })

    it('keeps the hours of a night that had one more of them when winter time began', () => {
        const range = span('2026-10-24T22:00', '2026-10-25T06:00')

        range.setStart('2026-10-23T22:00')

        expect(range.held.end).toBe('2026-10-24T07:00')
    })

    it('moves nothing while there is no end yet', () => {
        const range = span('2026-11-16T18:00', '')

        range.setStart('2026-11-20T18:00')

        expect(range.held.end).toBe('')
    })

    it('follows a year typed digit by digit from where it began', () => {
        const range = span('2026-11-16T18:00', '2026-11-16T21:00')

        for (const typed of ['0002', '0020', '0202', '2027']) range.setStart(`${typed}-11-16T18:00`)

        expect(range.held.end).toBe('2027-11-16T21:00')
    })
})
