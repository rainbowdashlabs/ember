/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {returnToOf} from './returnTo'

/** Only a path within the application is gone back to. */
describe('returnToOf', () => {
    it('takes a path within the application', () => {
        expect(returnToOf({returnTo: '/station/setup/kb-seed'})).toBe('/station/setup/kb-seed')
    })

    it('takes nothing else', () => {
        expect(returnToOf({})).toBeNull()
        expect(returnToOf({returnTo: 'https://example.org'})).toBeNull()
        expect(returnToOf({returnTo: '//example.org'})).toBeNull()
        expect(returnToOf({returnTo: ['/a', '/b']})).toBeNull()
    })
})
