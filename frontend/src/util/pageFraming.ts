/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** The referrer policies a rendered page is sent with. */
export type PageReferrerPolicy = 'no-referrer' | 'strict-origin-when-cross-origin'

/**
 * Who may show a rendered page in a frame, and what it leaves in the `Referer` of the next request.
 */
export interface PageFraming {
    /**
     * Whether `X-Frame-Options: SAMEORIGIN` is sent. An embedded page leaves it out, since that header
     * knows no list of sites and would refuse every one of them; `frame-ancestors` holds the line there.
     */
    sendsFrameOptions: boolean
    /** The station whose embed allowlist may frame the page, or null where only this site may. */
    embedStationUid: string | null
    referrerPolicy: PageReferrerPolicy
}

/** A station named in an embed address: its identifier or its readable name, nothing else. */
const EMBED_STATION = /^\/embed\/station\/([A-Za-z0-9_-]+)(?:\/|$)/

/**
 * One origin a station may allow to frame its pages: `https`, a host (optionally a wildcard for the
 * subdomains of a domain with at least two labels, so never of a whole top-level domain) and an
 * optional port, with no path. Anything else could carry a further directive into
 * the policy, so it is dropped rather than repaired.
 */
const FRAME_ORIGIN = /^https:\/\/(\*\.[a-z0-9-]+(\.[a-z0-9-]+)+|[a-z0-9-]+(\.[a-z0-9-]+)*)(:\d{1,5})?$/

/**
 * Whether a path lies in the area or is the area itself, by whole segments.
 *
 * @param path the path without query or hash
 * @param area the area, without a trailing slash
 */
function within(path: string, area: string): boolean {
    return path === area || path.startsWith(`${area}/`)
}

/**
 * The framing and referrer rules for the page at a path.
 *
 * <p>Embedded pages (`/embed/**`) may be framed by the sites their station allows and send no
 * `X-Frame-Options`. A guest's manage page carries its token in the address and leaves no referrer:
 * the full page at `/public/rental/<token>`, framed by this site only, and the one inside the frame
 * at `/embed/station/<uid>/rental/manage/<token>`, framed like every embedded page. Every embedded
 * page leaves no referrer, every other page may be framed by this site only and keeps the usual
 * referrer policy.
 *
 * @param path the request path, a query or hash included or not
 */
export function pageFraming(path: string): PageFraming {
    const bare = path.replace(/[?#].*$/s, '')
    if (within(bare, '/embed')) {
        return {
            sendsFrameOptions: false,
            embedStationUid: EMBED_STATION.exec(bare)?.[1] ?? null,
            referrerPolicy: 'no-referrer',
        }
    }
    return {
        sendsFrameOptions: true,
        embedStationUid: null,
        referrerPolicy: within(bare, '/public/rental') ? 'no-referrer' : 'strict-origin-when-cross-origin',
    }
}

/**
 * The origins from a station's allowlist that may go into a policy: well formed, lower case, each once.
 *
 * @param origins whatever the lookup returned
 */
export function acceptedFrameOrigins(origins: unknown): string[] {
    if (!Array.isArray(origins)) return []
    const accepted = origins
        .filter((origin): origin is string => typeof origin === 'string')
        .map(origin => origin.trim().toLowerCase())
        .filter(origin => FRAME_ORIGIN.test(origin))
    return [...new Set(accepted)]
}

/**
 * The `frame-ancestors` directive: this site, and the allowed origins after it.
 *
 * @param allowedOrigins origins already passed through {@link acceptedFrameOrigins}
 */
export function frameAncestorsDirective(allowedOrigins: readonly string[]): string {
    return ["frame-ancestors 'self'", ...allowedOrigins].join(' ')
}
