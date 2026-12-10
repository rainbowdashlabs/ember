/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {acceptedFrameOrigins, frameAncestorsDirective, pageFraming} from './pageFraming'

/**
 * Who may frame a rendered page and what it leaves in the referrer, decided by its address.
 *
 * @vitest-environment happy-dom
 */
describe('pageFraming', () => {
    const STATION_UID = '0b6d1f0e-8c1a-4b55-9d0e-3f1c2a4b5c6d'

    it.each([
        '/',
        '/login',
        '/public/station/feuerwehr-musterstadt',
        '/public/station/feuerwehr-musterstadt/rental',
        '/station/dashboard/overview',
        '/f/token123',
        '/embedded',
        '/public/rentals',
    ])('lets only this site frame %s and keeps the usual referrer policy', (path) => {
        expect(pageFraming(path)).toEqual({
            sendsFrameOptions: true,
            embedStationUid: null,
            referrerPolicy: 'strict-origin-when-cross-origin',
        })
    })

    it.each(['/public/rental/some-token', '/public/rental/some-token?from=mail', '/public/rental'])(
        'leaves no referrer from the manage page %s, which carries its token',
        (path) => {
            expect(pageFraming(path)).toEqual({
                sendsFrameOptions: true,
                embedStationUid: null,
                referrerPolicy: 'no-referrer',
            })
        },
    )

    it.each([
        `/embed/station/${STATION_UID}/rental`,
        `/embed/station/${STATION_UID}/rental/12`,
        `/embed/station/${STATION_UID}/rental/manage/some-token`,
        `/embed/station/${STATION_UID}/rental?colour=dark`,
        `/embed/station/${STATION_UID}`,
    ])('lets the station of %s widen who may frame it', (path) => {
        expect(pageFraming(path)).toEqual({
            sendsFrameOptions: false,
            embedStationUid: STATION_UID,
            referrerPolicy: 'no-referrer',
        })
    })

    it.each(['/embed', '/embed/station', '/embed/station/a%20b/rental', '/embed/station/a.b/rental'])(
        'finds no station in %s, so only this site may frame it',
        (path) => {
            expect(pageFraming(path).embedStationUid).toBeNull()
            expect(pageFraming(path).sendsFrameOptions).toBe(false)
        },
    )
})

describe('acceptedFrameOrigins', () => {
    it('keeps well formed https origins, lower case and each once', () => {
        expect(acceptedFrameOrigins([
            'https://feuerwehr-musterstadt.de',
            'HTTPS://Feuerwehr-Musterstadt.de',
            ' https://www.example.org:8443 ',
            'https://*.example.org',
            'https://*.feuerwehr.musterstadt.de',
        ])).toEqual([
            'https://feuerwehr-musterstadt.de',
            'https://www.example.org:8443',
            'https://*.example.org',
            'https://*.feuerwehr.musterstadt.de',
        ])
    })

    it.each([
        'http://example.org',
        'https://example.org/path',
        'https://example.org; script-src *',
        "https://example.org 'unsafe-inline'",
        '*',
        "'self'",
        'https://',
        'https://exa*mple.org',
        'https://*.com',
        'https://*.de:443',
        'https://*.',
        'javascript:alert(1)',
    ])('drops %s, which could widen the policy beyond one site', (origin) => {
        expect(acceptedFrameOrigins([origin])).toEqual([])
    })

    it.each([null, undefined, 'https://example.org', {origins: ['https://example.org']}, [42, null]])(
        'reads %j as no origins at all',
        (answer) => {
            expect(acceptedFrameOrigins(answer)).toEqual([])
        },
    )
})

describe('frameAncestorsDirective', () => {
    it('allows this site alone when the list is empty', () => {
        expect(frameAncestorsDirective([])).toBe("frame-ancestors 'self'")
    })

    it('puts the allowed origins after this site', () => {
        expect(frameAncestorsDirective(['https://a.example', 'https://b.example']))
            .toBe("frame-ancestors 'self' https://a.example https://b.example")
    })
})
