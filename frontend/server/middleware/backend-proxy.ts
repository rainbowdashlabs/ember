/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {defineEventHandler, getRequestHeader, proxyRequest} from 'h3'
import {useRuntimeConfig} from '#imports'

/** Whether a path is one the backend owns: the API and the sitemaps. */
function belongsToBackend(path: string): boolean {
    return path.startsWith('/api/')
        || path === '/sitemap.xml'
        || path.startsWith('/sitemap-station-')
}

/**
 * Hands the paths the backend owns straight to it, at the address this server holds while it runs.
 *
 * The route rules this replaces resolved their target while the application was being built, so an
 * image built without the backend address set proxied to the build machine's default for the rest
 * of its life, whatever its runtime environment held. Reading the address per request is what makes
 * one image usable in more than one place.
 *
 * Everything else falls through untouched: returning nothing from a middleware lets the request
 * carry on to the pages.
 *
 * The `Accept` header is handed on by name, because h3 leaves it out of what it forwards, and a
 * stream of server-sent events opens only for a request that asks for `text/event-stream`. Without
 * it the live quiz and the message signals stayed silent behind this server and fell back to asking.
 */
export default defineEventHandler(event => {
    if (!belongsToBackend(event.path)) return

    const {backendUrl} = useRuntimeConfig(event)
    const accept = getRequestHeader(event, 'accept')
    return proxyRequest(event, `${backendUrl}${event.path}`, accept ? {headers: {accept}} : undefined)
})
