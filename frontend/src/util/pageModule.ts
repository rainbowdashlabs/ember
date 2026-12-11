/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/**
 * Which part of the product a page belongs to, read off its address.
 *
 * <p>A browser tab shows the first few words of a title and nothing else, and a title that is only
 * the thing it shows leaves a reader with a row of names and no way to tell which of them is a
 * ticket, a file or a member. Naming the part it came from is what separates a dozen open tabs, and
 * it is what a bookmark and a history entry carry too.
 *
 * <p>Every address that matches is named, closest first, so a section inside an area shows both: an
 * association's appointment reads "Termine" and then "Verband", which is what distinguishes it from
 * the station's own appointment page drawn by the very same view. An address not listed here has no
 * part to name and is left with its own title alone, which is right for the pages that stand
 * outside the product's sections.
 */
const MODULES: ReadonlyArray<readonly [string, string]> = [
    ['/org/attendance', 'pageModule.attendance'],
    ['/org/boards', 'pageModule.boards'],
    ['/org/checklist', 'pageModule.checklists'],
    ['/org/dashboard', 'pageModule.dashboard'],
    ['/org/discovery', 'pageModule.discovery'],
    ['/org/documents', 'pageModule.documents'],
    ['/org/events', 'pageModule.events'],
    ['/org/federate', 'pageModule.federation'],
    ['/org/federation', 'pageModule.federation'],
    ['/org/federation/boards', 'pageModule.boards'],
    ['/org/federation/events', 'pageModule.events'],
    ['/org/federation/knowledge', 'pageModule.knowledge'],
    ['/org/federation/news', 'pageModule.news'],
    ['/org/federation/protocols', 'pageModule.protocols'],
    ['/org/federation/quiz', 'pageModule.quiz'],
    ['/org/forms', 'pageModule.forms'],
    ['/org/inventory', 'pageModule.inventory'],
    ['/org/knowledge', 'pageModule.knowledge'],
    ['/org/lost-and-found', 'pageModule.lostAndFound'],
    ['/org/manage', 'pageModule.manage'],
    ['/org/media', 'pageModule.media'],
    ['/org/members', 'pageModule.members'],
    ['/org/monitoring', 'pageModule.monitoring'],
    ['/org/news', 'pageModule.news'],
    ['/org/pages', 'pageModule.pages'],
    ['/org/procedures', 'pageModule.procedures'],
    ['/org/profile', 'pageModule.profile'],
    ['/org/protocols', 'pageModule.protocols'],
    ['/org/quiz', 'pageModule.quiz'],
    ['/org/requirements', 'pageModule.requirements'],
    ['/org/setup', 'pageModule.setup'],
    ['/cluster/applications', 'pageModule.applications'],
    ['/cluster/events', 'pageModule.events'],
    ['/cluster/inventory', 'pageModule.inventory'],
    ['/cluster/knowledge', 'pageModule.knowledge'],
    ['/cluster/members', 'pageModule.members'],
    ['/cluster/news', 'pageModule.news'],
    ['/cluster/stations', 'pageModule.stations'],
    ['/cluster/storage', 'pageModule.storage'],
    ['/cluster/team', 'pageModule.team'],
    ['/account', 'pageModule.account'],
    ['/admin', 'pageModule.admin'],
    ['/cluster', 'pageModule.cluster'],
    ['/helpcenter', 'pageModule.helpCenter'],
]

/**
 * The translation keys naming the parts a page belongs to, closest first, empty where it has none.
 *
 * <p>Matching is on whole segments, so `/org/newsletter` is not taken for `/org/news`.
 */
export function pageModuleKeys(path: string): string[] {
    return MODULES
        .filter(([prefix]) => path === prefix || path.startsWith(`${prefix}/`))
        .sort(([left], [right]) => right.length - left.length)
        .map(([, key]) => key)
}

/**
 * A page's title with the parts it belongs to after it, which is what the browser tab reads.
 *
 * <p>A part is left off where the page's own title already shows it, because "Boards - Boards" shows
 * nothing twice, and the whole thing is left off where there is no title yet, because a tab reading
 * only the section name during a load is worse than one that waits.
 */
export function titleWithModule(title: string, moduleNames: string[]): string {
    if (!title) return ''
    return [title, ...moduleNames.filter(name => name !== title)].join(' - ')
}
