/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {randomBytes} from 'node:crypto'
import {defineNitroPlugin, useRuntimeConfig} from '#imports'
import {backendEmbedOriginFetcher, createEmbedOriginLookup, type EmbedOriginLookup} from '../../src/util/embedOrigins'
import {frameAncestorsDirective, pageFraming} from '../../src/util/pageFraming'

/**
 * The content security policy for the pages this server renders.
 *
 * <p>Scripts are the point of it. A page carries three inline scripts of its own (the theme
 * switch, the configuration Nuxt hands to the browser, and the import map that names the entry
 * chunk), so the policy cannot simply refuse inline script: instead every one of them is stamped
 * with a nonce minted for that response, and an injected script, which has no way to know the
 * nonce, is refused.
 *
 * Styles cannot work that way. A rendered page carries over a hundred inline `style` attributes
 * from ordinary Vue bindings, and a style attribute has nowhere to put a nonce, so `unsafe-inline`
 * stays for styles until the bindings themselves are rewritten. That is a real limit and worth
 * knowing: the policy defends against injected script, not against injected style.
 *
 * Images, frames and media accept any HTTPS source, because an operator points the map at their own
 * tile server and an author embeds a video from wherever their group hosts it. Requests a script
 * makes go only to this site and the few services named in `connect-src`, among them the school
 * holiday service the calendar imports from; everything else, the AI providers included, goes
 * through the backend.
 *
 * Framing follows the address (`pageFraming`): a page may be framed by this site only, except the
 * embedded pages under `/embed/`, which the sites on their station's allowlist may frame as well and
 * which therefore send no `X-Frame-Options`. The guest's manage page and the embedded pages leave no
 * referrer, because the manage page carries its token in the address. A manage page opened inside
 * the frame lives under the embed address as well.
 *
 * In report mode the embedded pages have no enforced framing protection at all: they send no
 * `X-Frame-Options`, and their `frame-ancestors` only reports. That is accepted as part of the
 * operator's way back; every other page keeps `X-Frame-Options` in report mode.
 *
 * The policy is enforced unless the operator sets `NUXT_CSP_MODE=report`, which is the way back for
 * an installation whose embedded content it turns out to refuse.
 */

/** How the policy is sent. Enforce refuses; report-only only observes. */
const MODES = ['enforce', 'report', 'off'] as const
type CspMode = (typeof MODES)[number]

const DIRECTIVES = (nonce: string, frameAncestors: string): string[] => [
    "default-src 'self'",
    `script-src 'self' 'nonce-${nonce}'`,
    "style-src 'self' 'unsafe-inline'",
    "img-src 'self' data: blob: https:",
    "font-src 'self' data:",
    "connect-src 'self' https://api.github.com https://deutsche-schulferien-api.vercel.app",
    "frame-src 'self' blob: https:",
    "media-src 'self' blob: https:",
    "worker-src 'self' blob:",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'",
    frameAncestors,
]

function resolveMode(configured: unknown): CspMode {
    return MODES.includes(configured as CspMode) ? (configured as CspMode) : 'enforce'
}

/**
 * Stamps the nonce on every inline script of a rendered fragment. Tags that already carry one are
 * left alone, and a tag that only loads a file needs none, but stamping it costs nothing and keeps
 * the rule to one expression.
 */
function withNonce(fragment: string, nonce: string): string {
    return fragment.replace(/<script(?![^>]*\bnonce=)/g, `<script nonce="${nonce}"`)
}

/**
 * The origins allowed to frame the page at a path: none outside an embed address.
 */
async function allowedFramers(stationUid: string | null, lookup: EmbedOriginLookup): Promise<readonly string[]> {
    return stationUid === null ? [] : lookup.originsFor(stationUid)
}

export default defineNitroPlugin((nitroApp) => {
    let lookup: EmbedOriginLookup | null = null

    nitroApp.hooks.hook('render:html', async (html, {event}) => {
        const config = useRuntimeConfig(event)
        const mode = resolveMode(config.cspMode)
        if (mode === 'off') return

        lookup ??= createEmbedOriginLookup(backendEmbedOriginFetcher(String(config.backendUrl)))
        const framing = pageFraming(event.path ?? '')

        const nonce = randomBytes(16).toString('base64')
        for (const part of [html.head, html.bodyPrepend, html.bodyAppend] as string[][]) {
            for (let i = 0; i < part.length; i++) part[i] = withNonce(part[i], nonce)
        }

        const header = mode === 'enforce' ? 'Content-Security-Policy' : 'Content-Security-Policy-Report-Only'
        const framers = await allowedFramers(framing.embedStationUid, lookup)
        event.node.res.setHeader(header, DIRECTIVES(nonce, frameAncestorsDirective(framers)).join('; '))
        if (framing.sendsFrameOptions) event.node.res.setHeader('X-Frame-Options', 'SAMEORIGIN')
        event.node.res.setHeader('X-Content-Type-Options', 'nosniff')
        event.node.res.setHeader('Referrer-Policy', framing.referrerPolicy)
    })
})
