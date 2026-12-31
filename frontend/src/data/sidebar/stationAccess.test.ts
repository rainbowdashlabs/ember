/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment node */
import {readdirSync, readFileSync, statSync} from 'node:fs'
import {join, relative} from 'node:path'
import {describe, expect, it} from 'vitest'
import {StationPermission} from '@/api/generated/schema'
import type {useSession} from '@/composables/useSession'
import {STATION_NAV, type StationNavContext} from '@/data/sidebar/stationNav'
import {pageAccess} from '@/util/navTree'
import {mayOpenStationPage, PAGE_RULES} from './stationAccess'

const PAGES_DIR = join(import.meta.dirname, '..', '..', 'pages')

/**
 * The pages every member may open. What stands on them is their own, or the server decides per entry what it
 * hands out, which no permission of the reader answers.
 */
const OPEN_TO_EVERYBODY: ReadonlySet<string> = new Set([
    'event-detail', 'event-detail-date', 'event-group', 'federated-board-view', 'federated-event-detail',
    'federated-event-group', 'federated-kb-file', 'federated-news-detail', 'federated-ticket-detail',
    'finance-account', 'finance-counterparty', 'finance-dues-fee', 'finance-dues-plan', 'finance-invoice',
    'finance-member', 'finance-partner-account', 'finance-partner-invoice', 'finance-partner-statement',
    'finance-statement', 'forms-fill', 'inventory-movement-detail', 'inventory-self-check', 'kb-file',
    'kb-versions', 'news-detail', 'procedure-detail', 'profile-inventory', 'quiz-result', 'quiz-test-detail',
    'quiz-test-take', 'station-discovery-network', 'station-moved', 'station-signing', 'station-signing-all',
])

interface StationPage {
    name: string | undefined
    path: string
    redirects: boolean
}

function filesUnder(dir: string): string[] {
    return readdirSync(dir).flatMap(entry => {
        const path = join(dir, entry)
        return statSync(path).isDirectory() ? filesUnder(path) : [path]
    })
}

function stationPages(): StationPage[] {
    return filesUnder(join(PAGES_DIR, 'org')).filter(file => file.endsWith('.vue')).map(file => {
        const source = readFileSync(file, 'utf8')
        return {
            name: /\bname: '([^']+)'/.exec(source)?.[1],
            path: `/${relative(PAGES_DIR, file).replace(/\\/g, '/').replace(/\.vue$/, '').replace(/\/?index$/, '')}`,
            redirects: !source.includes('/views/'),
        }
    })
}

function sessionWith(...permissions: string[]): ReturnType<typeof useSession> {
    const answers: Record<string, unknown> = {
        hasPermission: (permission: string) => permissions.includes(permission),
        isModuleEnabled: () => true,
        sessionInfo: {value: {messagesEnabled: true, finance: {}}},
        managedEventCategoryIds: () => [],
    }
    return new Proxy({}, {get: (_, key) => answers[String(key)] ?? (() => false)}) as ReturnType<typeof useSession>
}

describe('mayOpenStationPage', () => {
    it('knows for every page of the organisation who opens it', () => {
        const context = {session: sessionWith(), counts: {}, boards: [], boardBookmarks: [], setupSteps: []}
        const listed = pageAccess(STATION_NAV, context as unknown as StationNavContext)

        const undecided = stationPages()
            .filter(page => !page.redirects && !listed.has(page.path))
            .filter(page => !page.name || !(page.name in PAGE_RULES || OPEN_TO_EVERYBODY.has(page.name)))
            .map(page => `${page.name} (${page.path})`)

        expect(undecided).toEqual([])
    })

    it('names no page that is gone', () => {
        const names = new Set(stationPages().map(page => page.name))

        expect([...Object.keys(PAGE_RULES), ...OPEN_TO_EVERYBODY].filter(name => !names.has(name))).toEqual([])
    })

    it('opens a page of the menu to whoever sees its entry', () => {
        const config = {name: 'station-members-config', path: '/org/members/config'}

        expect(mayOpenStationPage(config, sessionWith(StationPermission.MEMBER_LIST))).toBe(false)
        expect(mayOpenStationPage({...config, path: '/org/members/config/'}, sessionWith())).toBe(false)
        expect(mayOpenStationPage({name: 'documents-fonts', path: '/org/documents/fonts'}, sessionWith())).toBe(false)
        expect(mayOpenStationPage({name: 'finance-overview', path: '/org/finance'}, sessionWith())).toBe(true)
    })

    it('opens any other page to whoever holds one of its permissions', () => {
        const edit = {name: 'news-edit', path: '/org/news/4/edit'}

        expect(mayOpenStationPage(edit, sessionWith())).toBe(false)
        expect(mayOpenStationPage(edit, sessionWith(StationPermission.NEWS_EDIT))).toBe(true)
        expect(mayOpenStationPage({name: 'news-detail', path: '/org/news/4'}, sessionWith())).toBe(true)
    })

    it('opens a page notices and other pages lead to beyond those its entry is listed for', () => {
        const storage = {name: 'station-storage', path: '/org/monitoring/storage'}
        const procurement = {name: 'inventory-procurement', path: '/org/inventory/procurement'}

        expect(mayOpenStationPage(storage, sessionWith(StationPermission.STATION_MANAGER))).toBe(true)
        expect(mayOpenStationPage(procurement, sessionWith(StationPermission.INVENTORY_READ))).toBe(true)
        expect(mayOpenStationPage(storage, sessionWith())).toBe(false)
    })

    it('never closes a page over how much waits on it', () => {
        expect(mayOpenStationPage({name: 'inventory-my', path: '/org/inventory/my'}, sessionWith())).toBe(true)
    })
})
