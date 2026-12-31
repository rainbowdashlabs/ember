/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, beforeEach, vi} from 'vitest'
import {mockNuxtImport} from '@nuxt/test-utils/runtime'
import type {RouteLocationNormalized} from 'vue-router'
import middleware from './auth.global'

/**
 * What the route guard does with an idle session, and in which order.
 *
 * The order is the whole point: the active station is resolved before anything else may redirect,
 * because a redirect that fires first drops the {@code ?org=} parameter it was carrying and
 * sends the visitor to the station picker instead of where they were going.
 */
const state = vi.hoisted(() => ({
    store: new Map<string, string>(),
    carriesSession: true,
    activeStation: null as string | null,
    navigations: [] as unknown[],
    admin: false,
    closedPages: [] as string[],
    sessionFails: false,
    sessionLoaded: false,
    sessionStation: null as string | null,
    memberOf: [] as string[],
    sessionCluster: null as string | null,
    sessionLoads: 0,
    clusters: [] as {uid: string}[],
    clustersLoaded: false,
    activeCluster: null as string | null,
    needsReconsent: false,
    demo: {demo: false, dev: false},
    demoLogins: [] as string[],
    demoLoginFails: false,
    sessionCleared: 0,
    remembered: [] as string[],
    forgotten: 0,
    firstStationNeeded: false,
    soleStation: null as string | null,
    opened: [] as number[],
    markingFails: false,
}))

mockNuxtImport('navigateTo', () => (target: unknown, options?: object) => {
    state.navigations.push(options ? {to: target, ...options} : target)
    return target
})

vi.mock('~/util/tabPlace', () => ({
    tabStationId: () => state.store.get('station_id') ?? null,
    tabClusterId: () => state.store.get('cluster_id') ?? null,
    forgetTabPlaces: () => {
        state.store.delete('station_id')
        state.store.delete('cluster_id')
    },
}))

vi.mock('~/api/sessionCookie', () => ({
    hasSessionCookie: () => state.carriesSession,
    forgetLegacySession: () => {},
}))

vi.mock('~/api/demo', () => ({
    getDemoStatus: async () => state.demo,
}))

vi.mock('~/api/auth', () => ({
    demoLogin: async (email: string) => {
        if (state.demoLoginFails) throw new Error('no such account')
        state.demoLogins.push(email)
    },
}))

vi.mock('~/composables/useConsentGuard', () => ({
    useConsentGuard: () => ({needsReconsent: {value: state.needsReconsent}}),
}))

vi.mock('~/composables/useSession', () => ({
    useSession: () => ({
        loaded: {value: state.sessionLoaded},
        load: async () => {
            state.sessionLoads++
            state.sessionLoaded = true
        },
        isAdmin: () => state.admin,
        loadFailed: {value: state.sessionFails},
        sessionStationId: {value: state.sessionStation},
        sessionClusterId: {value: state.sessionCluster},
        clear: () => {
            state.sessionCleared++
        },
    }),
}))

vi.mock('~/data/sidebar/stationAccess', () => ({
    mayOpenStationPage: (page: {path: string}) => !state.closedPages.includes(page.path),
}))

vi.mock('~/composables/useCluster', () => ({
    useCluster: () => ({
        loaded: {value: state.clustersLoaded},
        load: async () => {
            state.clustersLoaded = true
        },
        hasClusters: {value: state.clusters.length > 0},
        clusterList: {value: state.clusters},
        setActiveCluster: (uid: string) => {
            state.activeCluster = uid
            state.store.set('cluster_id', uid)
        },
    }),
}))

vi.mock('~/util/landingMemoryState', () => ({
    rememberVisitedArea: (path: string) => {
        state.remembered.push(path)
    },
    forgetLandingMemory: () => {
        state.forgotten++
    },
}))

vi.mock('~/api/stations', () => ({
    isFirstStationNeeded: async () => state.firstStationNeeded,
}))

vi.mock('~/api/notifications', () => ({
    markOpened: async (id: number) => {
        if (state.markingFails) throw new Error('server away')
        state.opened.push(id)
    },
}))

vi.mock('~/composables/useStations', () => ({
    useStations: () => ({
        setActiveStation: (stationId: string) => {
            state.activeStation = stationId
            state.store.set('station_id', stationId)
        },
        soleStationId: async () => state.soleStation,
        loaded: {value: true},
        load: async () => {},
        stationList: {value: state.memberOf.map(stationId => ({stationId}))},
    }),
}))

const HOUR = 3600000
const STATION = '11111111-1111-4111-a111-111111111111'

function route(path: string, query: Record<string, string> = {}): RouteLocationNormalized {
    const search = new URLSearchParams(query).toString()
    return {
        path,
        fullPath: search ? `${path}?${search}` : path,
        query,
        meta: {},
        matched: [{}],
    } as unknown as RouteLocationNormalized
}

/** An address no page answers to, which is what the router hands the error page. */
function unmatched(path: string): RouteLocationNormalized {
    return {...route(path), matched: []} as unknown as RouteLocationNormalized
}

function run(to: RouteLocationNormalized) {
    return (middleware as unknown as (to: RouteLocationNormalized) => Promise<unknown>)(to)
}

/**
 * Puts the session past the idle limit without touching the clock: the stamp is simply old.
 */
function idleForAnHour() {
    localStorage.setItem('ember_last_activity', String(Date.now() - HOUR - 1000))
}

describe('auth route guard', () => {
    /**
     * An address that matches no page is nobody's to protect.
     *
     * <p>Every gate below reads an unknown address as a page somebody may not see, so an anonymous
     * visitor mistyping one was sent to the login screen carrying the bad address as their redirect.
     * The page that exists to explain a wrong address never got to show anything.
     */
    it('sends a browser without a session cookie to the login, with the way back', async () => {
        state.carriesSession = false

        await run(route('/org/events/upcoming', {tab: 'list'}))

        expect(state.navigations).toEqual([
            {path: '/login', query: {redirect: '/org/events/upcoming?tab=list'}},
        ])
    })

    it('lets an address that matches no page reach the page that explains it', async () => {
        state.carriesSession = false
        expect(await run(unmatched('/there-is-no-page-here'))).toBeUndefined()
    })

    beforeEach(() => {
        state.store.clear()
        state.carriesSession = true
        state.activeStation = null
        state.navigations = []
        state.admin = false
        state.closedPages = []
        state.sessionFails = false
        state.firstStationNeeded = false
        state.soleStation = null
        state.sessionLoaded = false
        state.sessionStation = null
        state.memberOf = [STATION, '22222222-2222-4222-a222-222222222222']
        state.sessionCluster = null
        state.sessionLoads = 0
        state.clusters = []
        state.clustersLoaded = false
        state.activeCluster = null
        state.needsReconsent = false
        state.demo = {demo: false, dev: false}
        state.demoLogins = []
        state.demoLoginFails = false
        state.sessionCleared = 0
        state.remembered = []
        state.forgotten = 0
        state.opened = []
        state.markingFails = false
        localStorage.clear()
    })

    describe('opening a notification through its link', () => {
        it('marks it read and follows the link without the marker', async () => {
            await run(route('/org/news/view', {org: STATION, read: '42'}))

            expect(state.opened).toEqual([42])
            expect(state.navigations).toEqual([
                {path: '/org/news/view', query: {org: STATION}, hash: undefined, replace: true},
            ])
        })

        it('still follows the link when the notification cannot be marked', async () => {
            state.markingFails = true

            await run(route('/org/news/view', {read: '42'}))

            expect(state.navigations).toEqual([
                {path: '/org/news/view', query: {}, hash: undefined, replace: true},
            ])
        })

        it('drops a marker that names no notification without asking the server', async () => {
            await run(route('/org/news/view', {read: 'nonsense'}))

            expect(state.opened).toEqual([])
            expect(state.navigations).toEqual([
                {path: '/org/news/view', query: {}, hash: undefined, replace: true},
            ])
        })

        it('waits for the login before marking anything', async () => {
            state.carriesSession = false

            await run(route('/org/news/view', {read: '42'}))

            expect(state.opened).toEqual([])
            expect(state.navigations).toEqual([
                {path: '/login', query: {redirect: '/org/news/view?read=42'}},
            ])
        })
    })

    describe('signing in through a link', () => {
        it('becomes the named account on a development instance and drops the parameter', async () => {
            state.demo = {demo: false, dev: true}
            state.store.set('station_id', 'somebody-elses-station')

            await run(route('/org/events/upcoming', {as: 'tim@berger.local', org: STATION}))

            expect(state.demoLogins).toEqual(['tim@berger.local'])
            expect(state.sessionCleared).toBe(1)
            expect(state.store.has('station_id')).toBe(false)
            expect(state.navigations).toEqual([
                {path: '/org/events/upcoming', query: {org: STATION}, hash: undefined, replace: true},
            ])
        })

        it('leaves a production instance alone and still drops the parameter', async () => {
            state.demo = {demo: false, dev: false}

            await run(route('/org/dashboard/overview', {as: 'tim@berger.local', org: STATION}))

            expect(state.demoLogins).toEqual([])
            expect(state.navigations).toEqual([
                {path: '/org/dashboard/overview', query: {org: STATION}, hash: undefined, replace: true},
            ])
        })

        it('sends somebody to the login page when the account is not there', async () => {
            state.demo = {demo: true, dev: false}
            state.demoLoginFails = true

            await run(route('/org/dashboard/overview', {as: 'niemand@nirgends.local'}))

            expect(state.navigations).toEqual([
                {path: '/login', query: {redirect: '/org/dashboard/overview'}},
            ])
        })

        it('does nothing at all without the parameter', async () => {
            state.demo = {demo: false, dev: true}

            await run(route('/org/dashboard/overview', {org: STATION}))

            expect(state.demoLogins).toEqual([])
        })
    })

    /**
     * The reported bug: an hour of idleness plus a link carrying its own station used to end at the
     * station picker, because the idle redirect ran first and left the parameter behind.
     */
    it('takes the station from the link before sending an idle session to the requirements', async () => {
        idleForAnHour()

        await run(route('/org/dashboard/overview', {org: STATION}))

        expect(state.activeStation, 'the link handed its station over').toBe(STATION)
        expect(state.navigations).toEqual([
            {path: '/org/requirements', query: {redirect: `/org/dashboard/overview?org=${STATION}`}},
        ])
    })

    /**
     * Without a station there is nothing to hold requirements, so the picker comes first - and the
     * idle window must survive it, or the requirements are silently skipped for the session.
     */
    it('sends a session without a station to the picker and keeps the idle window armed', async () => {
        idleForAnHour()
        const stamp = localStorage.getItem('ember_last_activity')

        await run(route('/org/dashboard/overview'))

        expect(state.navigations).toEqual([
            {path: '/cross-org', query: {redirect: '/org/dashboard/overview'}},
        ])
        expect(localStorage.getItem('ember_last_activity'), 'the stamp was not refreshed').toBe(stamp)
    })

    /** Somebody with a single station has nothing to pick, so they go on into it. */
    it('takes an account with one station into it instead of the picker', async () => {
        state.soleStation = STATION

        await run(route('/org/dashboard/overview'))

        expect(state.navigations).toEqual([
            {to: {path: '/org/dashboard/overview', query: {org: STATION}, hash: undefined}, replace: true},
        ])
        expect(state.activeStation).toBe(STATION)
    })

    /**
     * A fresh instance has no station to pick, so its administrator is led to found the first one
     * instead of meeting an empty picker.
     */
    it('sends the administrator of an instance without stations to found the first one', async () => {
        state.admin = true
        state.firstStationNeeded = true

        await run(route('/org/dashboard/overview'))
        await run(route('/cross-org'))

        expect(state.navigations).toEqual(['/admin/first-station', '/admin/first-station'])
    })

    it('keeps the picker for everybody else', async () => {
        state.firstStationNeeded = true

        await run(route('/cross-org'))

        expect(state.navigations).toEqual([])
    })

    /**
     * The requirements page is itself under {@code /org/}, so it has to be reachable rather
     * than bounced onwards once a station is known.
     */
    it('lets the requirements page through', async () => {
        state.store.set('station_id', STATION)
        idleForAnHour()

        await run(route('/org/requirements', {org: STATION}))

        expect(state.navigations).toEqual([])
    })

    /**
     * The reported hang: consent out of date and an idle session set the two gates on each other.
     * Consent sent every page to {@code /reconsent}, the idle check sent that to the requirements,
     * consent sent it back, and neither writes the activity stamp, so nothing ever closed the idle
     * window. The tab spun until the browser called the page unresponsive, and only a reload broke
     * it, because the consent flag lives no longer than the page does.
     */
    it('lets an idle session reach the consent page instead of bouncing it away', async () => {
        state.store.set('station_id', STATION)
        state.needsReconsent = true
        idleForAnHour()

        await run(route('/reconsent'))

        expect(state.navigations, 'the consent page is where it was sent, so it is left alone').toEqual([])
    })

    it('still sends an idle session with stale consent to the consent page', async () => {
        state.store.set('station_id', STATION)
        state.needsReconsent = true
        idleForAnHour()

        await run(route('/org/dashboard/overview'))

        expect(state.navigations).toEqual(['/reconsent'])
    })

    /**
     * A session that is not idle is stamped and left alone.
     */
    it('stamps a live session and redirects nothing', async () => {
        state.store.set('station_id', STATION)
        localStorage.setItem('ember_last_activity', String(Date.now() - 1000))

        await run(route('/org/dashboard/overview', {org: STATION}))

        expect(state.navigations).toEqual([])
        expect(Number(localStorage.getItem('ember_last_activity'))).toBeGreaterThan(Date.now() - 1000)
    })

    /**
     * The administration area opens for an administrator and for nobody else. The server refuses
     * every call underneath it anyway; what this prevents is a panel that opens and then fails on
     * each of them.
     */
    it('turns a member away from the administration area', async () => {
        state.store.set('station_id', STATION)
        state.admin = false

        await run(route('/admin/settings/legal'))

        expect(state.navigations).toEqual(['/org/dashboard/overview'])
    })

    it('lets an administrator in', async () => {
        state.store.set('station_id', STATION)
        state.admin = true

        await run(route('/admin/settings/legal'))

        expect(state.navigations).toEqual([])
    })

    /**
     * The decision needs the session, so it is fetched once when the guard runs before anything
     * else has loaded it.
     */
    it('loads the session before deciding, and only when it has to', async () => {
        state.store.set('station_id', STATION)
        state.admin = true

        await run(route('/admin/dashboard/overview'))
        await run(route('/admin/monitoring/traffic'))

        expect(state.sessionLoads, 'loaded once, then reused').toBe(1)
    })

    /** The menu leaves such a page out, and its address is closed the same way. */
    it('sends a reader away from a page of the organisation that is not theirs to open', async () => {
        state.store.set('station_id', STATION)
        state.closedPages = ['/org/members/config']

        await run(route('/org/members/config', {org: STATION}))
        expect(state.navigations).toEqual(['/org/dashboard/overview'])

        state.navigations = []
        await run(route('/org/members/list', {org: STATION}))
        expect(state.navigations).toEqual([])
    })

    /** Founding the first station and picking the sole one ask for the session before any station is settled. */
    it('loads a session answered for no station again before judging a page by it', async () => {
        state.store.set('station_id', STATION)
        state.sessionLoaded = true

        await run(route('/org/members/list', {org: STATION}))
        expect(state.sessionLoads).toBe(1)

        state.sessionStation = STATION
        await run(route('/org/members/list', {org: STATION}))
        expect(state.sessionLoads, 'answered for this station, so it stands').toBe(1)
    })

    it('keeps the address while the session cannot be loaded', async () => {
        state.store.set('station_id', STATION)
        state.closedPages = ['/org/members/config']
        state.sessionFails = true

        await run(route('/org/members/config', {org: STATION}))

        expect(state.navigations).toEqual([])
    })

    /**
     * The cluster area is for people who have one. Somebody who does not is sent back rather than
     * shown a shell explaining that they are working for nobody, which reads as a page they belong on.
     */
    it('turns an account with no cluster away from the cluster area', async () => {
        state.store.set('station_id', STATION)

        await run(route('/cluster/stations'))

        expect(state.navigations).toEqual(['/org/dashboard/overview'])
    })

    it('lets somebody who may act for a cluster in', async () => {
        state.store.set('station_id', STATION)
        state.clusters = [{uid: 'c1'}]

        await run(route('/cluster'))

        expect(state.navigations).toEqual([])
    })

    /** A link from an association's mail opens in that association, for a reader of several. */
    it('takes the association from the link where the reader may act for it', async () => {
        state.store.set('station_id', STATION)
        state.clusters = [{uid: 'c1'}, {uid: 'c2'}]

        await run(route('/cluster/applications', {cluster: 'c2'}))

        expect(state.activeCluster).toBe('c2')
        expect(state.navigations).toEqual([])
    })

    describe('naming the place in the address', () => {
        const OTHER = '22222222-2222-4222-a222-222222222222'

        it('adds the station of the tab to an address that names none', async () => {
            state.store.set('station_id', STATION)

            await run(route('/org/events/upcoming', {view: 'list'}))

            expect(state.navigations).toEqual([
                {to: {path: '/org/events/upcoming', query: {view: 'list', org: STATION}, hash: undefined}, replace: true},
            ])
        })

        it('leaves an address that names the station of the tab alone', async () => {
            state.store.set('station_id', STATION)

            await run(route('/org/events/upcoming', {org: STATION}))

            expect(state.navigations).toEqual([])
            expect(state.activeStation).toBeNull()
        })

        /** The menus, the permissions and what the screens hold were answered for the other station. */
        it('loads the page anew when a link leads to another station than the session was answered for', async () => {
            state.store.set('station_id', STATION)
            state.sessionStation = STATION

            await run(route('/org/events/upcoming', {org: OTHER}))

            expect(state.activeStation).toBe(OTHER)
            expect(state.navigations).toEqual([{to: `/org/events/upcoming?org=${OTHER}`, external: true}])
        })

        it('moves a tab whose session is not loaded yet without loading the page again', async () => {
            state.store.set('station_id', STATION)

            await run(route('/org/events/upcoming', {org: OTHER}))

            expect(state.activeStation).toBe(OTHER)
            expect(state.navigations).toEqual([])
        })

        /** A copied address can name a station the reader does not belong to, or no longer does. */
        it('drops a station the account does not belong to and keeps the tab where it is', async () => {
            state.store.set('station_id', STATION)

            await run(route('/org/events/upcoming', {org: 'somebody-elses', view: 'list'}))

            expect(state.activeStation).toBeNull()
            expect(state.navigations).toEqual([
                {to: {path: '/org/events/upcoming', query: {view: 'list'}, hash: undefined}, replace: true},
            ])
        })

        it('adds the cluster of the tab to a cluster address that names none', async () => {
            state.clusters = [{uid: 'c1'}]
            state.store.set('cluster_id', 'c1')

            await run(route('/cluster/stations'))

            expect(state.navigations).toEqual([
                {to: {path: '/cluster/stations', query: {cluster: 'c1'}, hash: undefined}, replace: true},
            ])
        })

        it('loads the page anew when a link leads to another cluster than the session was answered for', async () => {
            state.clusters = [{uid: 'c1'}, {uid: 'c2'}]
            state.store.set('cluster_id', 'c1')
            state.sessionCluster = 'c1'

            await run(route('/cluster/stations', {cluster: 'c2'}))

            expect(state.activeCluster).toBe('c2')
            expect(state.navigations).toEqual([{to: '/cluster/stations?cluster=c2', external: true}])
        })
    })

    it('ignores an association in the link the reader may not act for', async () => {
        state.store.set('station_id', STATION)
        state.clusters = [{uid: 'c1'}]

        await run(route('/cluster/applications', {cluster: 'c9'}))

        expect(state.activeCluster).toBeNull()
    })

    describe('noting the area somebody is in', () => {
        it('notes a navigation that is let through', async () => {
            state.store.set('station_id', STATION)

            await run(route('/org/events/upcoming', {org: STATION}))

            expect(state.remembered).toEqual(['/org/events/upcoming'])
        })

        it('notes nothing about a navigation that is turned away', async () => {
            state.store.set('station_id', STATION)
            state.admin = false

            await run(route('/admin/settings/legal'))

            expect(state.remembered).toEqual([])
        })

        it('forgets the area when a link makes this browser somebody else', async () => {
            state.demo = {demo: false, dev: true}

            await run(route('/org/dashboard/overview', {as: 'tim@berger.local'}))

            expect(state.forgotten).toBe(1)
        })
    })
})
