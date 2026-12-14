/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** Old address roots and the roots that replaced them, longest first so a nested root wins. */
const RENAMED_ROOTS: ReadonlyArray<readonly [string, string]> = [
    ['/helpcenter/station/federate/settings', '/helpcenter/org/pages/settings'],
    ['/helpcenter/org/federate/settings', '/helpcenter/org/pages/settings'],
    ['/station/federate/settings', '/org/pages/settings'],
    ['/org/federate/settings', '/org/pages/settings'],
    ['/helpcenter/station', '/helpcenter/org'],
    ['/public/station', '/public/org'],
    ['/station-select', '/org-select'],
    ['/cross-station', '/cross-org'],
    ['/station', '/org'],
]

/** Whether `path` is `root` itself or one of the addresses below it. */
function startsWithRoot(path: string, root: string): boolean {
    return path === root || path.startsWith(`${root}/`)
}

/**
 * The address that replaced an address of the organisation area from before its rename, or `null`
 * where `address` is current already.
 *
 * <p>Links written before the rename live on in calendars, mails, printed sheets and bookmarks, so
 * every old root keeps leading to its new one with the rest of the path, the query and the fragment
 * kept. An address of the organisation area that names its organisation as `?station=` names it as
 * `?org=` instead; the same parameter elsewhere, as on the discovery map, means something else and
 * is left alone.
 *
 * @param address a path with its query and fragment, as the router or the server sees it
 */
export function renamedAddress(address: string): string | null {
    const url = new URL(address, 'http://ember.invalid')
    let path = url.pathname
    const renamed = RENAMED_ROOTS.find(([old]) => startsWithRoot(path, old))
    if (renamed) path = renamed[1] + path.slice(renamed[0].length)
    let movedQuery = false
    if (startsWithRoot(path, '/org') && url.searchParams.has('station')) {
        const station = url.searchParams.get('station') ?? ''
        url.searchParams.delete('station')
        if (!url.searchParams.has('org')) url.searchParams.set('org', station)
        movedQuery = true
    }
    if (!renamed && !movedQuery) return null
    return path + url.search + url.hash
}
