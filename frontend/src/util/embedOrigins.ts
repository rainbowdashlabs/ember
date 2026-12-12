/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {EmbedOrigins} from '../api/generated/schema'
import {acceptedFrameOrigins, frameAncestorsDirective, pageFraming} from './pageFraming'

/** Asks the backend for a station's embed allowlist; null when it has no answer. */
export type EmbedOriginFetcher = (stationUid: string) => Promise<unknown>

/** Where the sites a station allows to embed its pages come from. */
export interface EmbedOriginLookup {
    /**
     * The origins allowed to frame the station's embedded pages, empty when it allows none, when the
     * station is unknown or when the backend cannot be reached.
     */
    originsFor(stationUid: string): Promise<readonly string[]>
}

export interface EmbedOriginLookupOptions {
    /** How long one answer is kept, in milliseconds. */
    ttlMs?: number
    /** How many stations are kept at most; the oldest answer makes room for a new one. */
    maxEntries?: number
    /** The clock, for tests. */
    now?: () => number
}

interface CachedOrigins {
    origins: Promise<readonly string[]>
    expires: number
}

/**
 * A lookup that asks for each station's allowlist at most once a minute.
 *
 * <p>Every embedded page render needs the list, and a page that is framed somewhere is rendered as
 * often as the site around it is visited. One pending answer is shared by every render that asks
 * while it is on its way. The number of stations kept is bounded, because the station part of an
 * embed address is whatever the caller typed.
 *
 * <p>Anything the fetcher returns is filtered through {@link acceptedFrameOrigins}, and a failed
 * fetch counts as an empty list: a page that cannot learn who may frame it is framed by this site
 * only.
 *
 * @param fetchOrigins how the allowlist is asked for
 * @param options      cache lifetime, size and clock
 */
export function createEmbedOriginLookup(
    fetchOrigins: EmbedOriginFetcher,
    options: EmbedOriginLookupOptions = {},
): EmbedOriginLookup {
    const ttlMs = options.ttlMs ?? 60_000
    const maxEntries = options.maxEntries ?? 500
    const now = options.now ?? Date.now
    const cache = new Map<string, CachedOrigins>()

    function makeRoom(at: number): void {
        for (const [uid, entry] of cache) {
            if (entry.expires <= at) cache.delete(uid)
        }
        while (cache.size >= maxEntries) {
            const oldest = cache.keys().next().value
            if (oldest === undefined) return
            cache.delete(oldest)
        }
    }

    async function load(stationUid: string): Promise<readonly string[]> {
        try {
            return acceptedFrameOrigins(await fetchOrigins(stationUid))
        } catch {
            return []
        }
    }

    return {
        originsFor(stationUid: string): Promise<readonly string[]> {
            const at = now()
            const cached = cache.get(stationUid)
            if (cached && cached.expires > at) return cached.origins
            if (cached) cache.delete(stationUid)
            makeRoom(at)
            const origins = load(stationUid)
            cache.set(stationUid, {origins, expires: at + ttlMs})
            return origins
        },
    }
}

/**
 * Reads the allowlist from the backend's public rental routes.
 *
 * <p>A station whose rental is not open answers `404`, which reads as an empty list.
 *
 * @param backendUrl where this server reaches the backend
 */
export function backendEmbedOriginFetcher(backendUrl: string): EmbedOriginFetcher {
    return async (stationUid) => {
        const url = `${backendUrl}/api/v1/public/station/${encodeURIComponent(stationUid)}/rental/embed-origins`
        const response = await fetch(url, {signal: AbortSignal.timeout(2000)})
        if (!response.ok) return null
        const body = (await response.json()) as Partial<EmbedOrigins> | null
        return body?.origins ?? null
    }
}

/**
 * The `frame-ancestors` directive of the page at a path: this site alone, and on an embed address also the sites its
 * station allows.
 *
 * @param path   the page's path, with or without its query
 * @param lookup where the station's allowlist comes from
 */
export async function frameAncestorsFor(path: string, lookup: EmbedOriginLookup): Promise<string> {
    const stationUid = pageFraming(path).embedStationUid
    return frameAncestorsDirective(stationUid === null ? [] : await lookup.originsFor(stationUid))
}
