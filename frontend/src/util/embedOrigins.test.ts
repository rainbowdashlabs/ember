/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {afterEach, describe, expect, it, vi} from 'vitest'
import {backendEmbedOriginFetcher, createEmbedOriginLookup, frameAncestorsFor} from './embedOrigins'

/**
 * The cached lookup of the sites a station allows to frame its embedded pages.
 *
 * @vitest-environment happy-dom
 */
describe('createEmbedOriginLookup', () => {
    function clock(start = 1_000) {
        const time = {now: start}
        return {time, now: () => time.now}
    }

    it('asks once per station while the answer is fresh', async () => {
        const fetcher = vi.fn().mockResolvedValue(['https://example.org'])
        const {time, now} = clock()
        const lookup = createEmbedOriginLookup(fetcher, {ttlMs: 60_000, now})

        expect(await lookup.originsFor('a')).toEqual(['https://example.org'])
        time.now += 59_999
        expect(await lookup.originsFor('a')).toEqual(['https://example.org'])

        expect(fetcher).toHaveBeenCalledTimes(1)
    })

    it('asks again once the answer has expired', async () => {
        const fetcher = vi.fn()
            .mockResolvedValueOnce(['https://old.example'])
            .mockResolvedValueOnce(['https://new.example'])
        const {time, now} = clock()
        const lookup = createEmbedOriginLookup(fetcher, {ttlMs: 60_000, now})

        await lookup.originsFor('a')
        time.now += 60_000

        expect(await lookup.originsFor('a')).toEqual(['https://new.example'])
        expect(fetcher).toHaveBeenCalledTimes(2)
    })

    it('shares one pending answer between renders that ask at the same time', async () => {
        let resolve: (value: unknown) => void = () => undefined
        const fetcher = vi.fn().mockReturnValue(new Promise(done => {
            resolve = done
        }))
        const lookup = createEmbedOriginLookup(fetcher)

        const first = lookup.originsFor('a')
        const second = lookup.originsFor('a')
        resolve(['https://example.org'])

        expect(await first).toEqual(['https://example.org'])
        expect(await second).toEqual(['https://example.org'])
        expect(fetcher).toHaveBeenCalledTimes(1)
    })

    it('keeps each station apart', async () => {
        const fetcher = vi.fn(async (uid: string) => [`https://${uid}.example`])
        const lookup = createEmbedOriginLookup(fetcher)

        expect(await lookup.originsFor('a')).toEqual(['https://a.example'])
        expect(await lookup.originsFor('b')).toEqual(['https://b.example'])
    })

    it('reads a failed or empty answer as no origins', async () => {
        const lookup = createEmbedOriginLookup(async (uid) => {
            if (uid === 'broken') throw new Error('unreachable')
            return null
        })

        expect(await lookup.originsFor('broken')).toEqual([])
        expect(await lookup.originsFor('unknown')).toEqual([])
    })

    it('drops what could widen the policy beyond the listed sites', async () => {
        const lookup = createEmbedOriginLookup(async () => ['https://example.org', "https://x.org; script-src 'unsafe-inline'"])

        expect(await lookup.originsFor('a')).toEqual(['https://example.org'])
    })

    it('keeps no more stations than it may, letting the oldest go first', async () => {
        const fetcher = vi.fn(async (uid: string) => [`https://${uid}.example`])
        const lookup = createEmbedOriginLookup(fetcher, {maxEntries: 2})

        await lookup.originsFor('a')
        await lookup.originsFor('b')
        await lookup.originsFor('c')
        await lookup.originsFor('b')
        await lookup.originsFor('a')

        expect(fetcher.mock.calls.map(([uid]) => uid)).toEqual(['a', 'b', 'c', 'a'])
    })
})

describe('backendEmbedOriginFetcher', () => {
    afterEach(() => {
        vi.unstubAllGlobals()
    })

    it('asks the station’s public rental for its origins', async () => {
        const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({origins: ['https://example.org']})))
        vi.stubGlobal('fetch', fetchMock)

        const origins = await backendEmbedOriginFetcher('http://backend:8080')('a b')

        expect(origins).toEqual(['https://example.org'])
        expect(fetchMock.mock.calls[0]?.[0]).toBe('http://backend:8080/api/v1/public/station/a%20b/rental/embed-origins')
    })

    it('reads a refusal as no answer', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response('', {status: 404})))

        expect(await backendEmbedOriginFetcher('http://backend:8080')('a')).toBeNull()
    })

    it('reads an answer without a list as no answer', async () => {
        vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({}))))

        expect(await backendEmbedOriginFetcher('http://backend:8080')('a')).toBeNull()
    })
})

/** The framing of a rendered page by its path, with a station that allows two sites. */
describe('frameAncestorsFor', () => {
    const allowlist = {'00000000-0000-4000-a000-000000000001': ['https://verein.example', 'https://www.verein.example']}
    const lookup = createEmbedOriginLookup(async uid => allowlist[uid as keyof typeof allowlist] ?? null)

    it('lets the sites a station allows frame its embedded rental, the manage page inside the frame included', async () => {
        for (const path of [
            '/embed/station/00000000-0000-4000-a000-000000000001/rental',
            '/embed/station/00000000-0000-4000-a000-000000000001/rental/12?from=2030-06-01',
            '/embed/station/00000000-0000-4000-a000-000000000001/rental/manage/abc',
        ]) {
            expect(await frameAncestorsFor(path, lookup), path)
                .toBe("frame-ancestors 'self' https://verein.example https://www.verein.example")
        }
    })

    it('keeps every other page, and a station that allows nobody, to this site alone', async () => {
        for (const path of [
            '/public/station/00000000-0000-4000-a000-000000000001/rental',
            '/public/rental/abc',
            '/station/dashboard/overview',
            '/embed/station/00000000-0000-4000-a000-000000000002/rental',
        ]) {
            expect(await frameAncestorsFor(path, lookup), path).toBe("frame-ancestors 'self'")
        }
    })
})
