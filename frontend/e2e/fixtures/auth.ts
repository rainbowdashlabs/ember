/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {createHmac} from 'node:crypto'
import {cast, type CastMember} from './cast'
import {MADE_BY_A_STORY} from './cluster'
import {removeMade} from './createdMembers'
import {expect, test as base, type APIRequestContext, type Browser, type Page} from '@playwright/test'
import {listenForCspViolations, watchNewContexts} from './csp'
import {browserContextWith, csrfOf, demoSignIn, sessionHeaders} from './session'

/**
 * A logged-in page per role, each in its own browser context.
 *
 * Separate contexts rather than separate tests: the permission stories need a manager and a member
 * live at the same time - grant on one, observe on the other - and a shared context would share the
 * session token, which is exactly what those stories must not do.
 *
 * The session is obtained through the demo login endpoint rather than by clicking through the
 * picker. One story walks that UI on purpose (ACC-1); every other story only needs to *be* someone,
 * and paying for the picker in each of them would buy a slower suite and a hundred ways to break on
 * a login page change.
 */
export interface DemoAccount {
    email: string
    firstName: string
    lastName: string
    userType: string
    permissions: string[]
    /** Whether the account administers the instance. Station permissions show nothing about that. */
    instanceAdministrator?: boolean
    /** The station the account belongs to, carried over from the group it was listed under. */
    stationId?: string
    /** Everything the account may do for any cluster, expanded. Empty for somebody in no cluster. */
    clusterPermissions?: string[]
}

/**
 * The demo accounts the instance offers, flattened out of whichever shape the endpoint answers
 * with. Discovered rather than hardcoded so the fixtures follow the seeder instead of duplicating
 * its choice of names.
 */
export async function demoAccounts(request: APIRequestContext): Promise<DemoAccount[]> {
    const response = await request.get('/api/v1/demo/accounts')
    if (!response.ok()) {
        throw new Error(
            `The demo accounts endpoint answered ${response.status()}. The backend has to run with `
            + 'demo.dev or demo.enabled for the end-to-end suite.',
        )
    }
    const payload = await response.json()
    const groups: {stationId?: string; accounts?: DemoAccount[]}[] = Array.isArray(payload)
        ? payload.map(entry => ('accounts' in entry ? entry : {accounts: [entry as DemoAccount]}))
        : [{accounts: payload.noStationAccounts ?? []}, ...(payload.stationGroups ?? [])]

    return groups.flatMap(group =>
        (group.accounts ?? []).map(account => ({...account, stationId: group.stationId})))
}

/**
 * The first demo account holding any of the given permissions, so a story asks for the rights it
 * needs rather than for a name it hopes still exists.
 *
 * Any rather than all, because the endpoint reports what was granted directly and not what those
 * grants imply: the station administrator right carries every management right with it and appears
 * on its own.
 */
export async function accountWith(request: APIRequestContext, ...permissions: string[]): Promise<DemoAccount> {
    const accounts = await demoAccounts(request)
    const match = accounts.find(account => permissions.some(permission => account.permissions.includes(permission)))
    if (!match) throw new Error(`No demo account holds any of ${permissions.join(', ')}`)
    return match
}

/** The first demo account of the given user type that holds none of the given permissions. */
export async function accountWithout(
    request: APIRequestContext,
    userType: string,
    ...permissions: string[]
): Promise<DemoAccount> {
    const accounts = await demoAccounts(request)
    const match = accounts.find(account =>
        account.userType === userType && permissions.every(permission => !account.permissions.includes(permission)))
    if (!match) throw new Error(`No ${userType} demo account is free of ${permissions.join(', ')}`)
    return match
}

/**
 * A station that has both someone who runs it and an ordinary member, with both accounts.
 *
 * The two-actor stories are only meaningful inside one station: a manager granting a permission in
 * one station and a member watching from another proves nothing, and picking each role
 * independently is exactly how that happens - the seeder has several stations and not all of them
 * have members.
 *
 * Both must carry an address to log in with: a station holds members who never sign in themselves,
 * and one of those cannot be a role the suite acts as.
 */
export async function stationPeers(request: APIRequestContext): Promise<{manager: DemoAccount; member: DemoAccount}> {
    const accounts = await demoAccounts(request)
    const managers = accounts.filter(account => !!account.email
        && (account.permissions.includes('STATION_ADMINISTRATOR') || account.permissions.includes('STATION_MANAGER')))
    for (const manager of managers) {
        const member = accounts.find(account =>
            account.stationId === manager.stationId
            && account.userType === 'MEMBER'
            && !!account.email
            && !account.permissions.includes('STATION_MANAGER'))
        if (member && manager.stationId) return {manager, member}
    }
    throw new Error('No seeded station has both a manager and an ordinary member')
}

/**
 * The account that administers the instance.
 *
 * Asked for by what it may do rather than by name: the admin area is gated on the instance user
 * type, which no station permission implies, and the seeder is free to rename the account.
 */
export async function instanceAdmin(request: APIRequestContext): Promise<DemoAccount> {
    const accounts = await demoAccounts(request)
    const match = accounts.find(account => account.instanceAdministrator)
    if (!match) throw new Error('No demo account administers the instance')
    return match
}

/** Where the global setup leaves the session it logged in for a role. */
export function storageStatePath(role: string): string {
    return `e2e/.auth/${role}.json`
}

/**
 * The identity a role was cast as at global setup.
 *
 * <p>Asked of the cast rather than recomputed, because the discovery that picked it is not stable
 * across a run: stories create stations, and one made by importing a transfer holds the very same
 * accounts as the seeded one. A story that recomputed would drift to whichever station the response
 * lists first at that moment.
 *
 * <p>Read from the cast and not from the stored session, which used to carry the address because a
 * dev instance answered with it as the token. An instance that mints a token per login, which is
 * what anything driving several browsers as one person needs, carries no identity in its token at
 * all.
 */
export async function pinnedRole(role: 'manager' | 'member' | 'admin'): Promise<CastMember> {
    return (await cast())[role]
}

/**
 * Re-exported so a spec can name a page without reaching past the fixtures for the type.
 *
 * <p>Ten of them already imported it from here, which type-checked as nothing until the suite was
 * type-checked at all.
 */
export type {Page} from '@playwright/test'

/** The one password every seeded account shares. */
export const DEMO_PASSWORD = 'demo'

/** The knowable TOTP secret the demo seeder enrols, for the accounts whose proof is a code. */
export const DEMO_TOTP_SECRET = 'JBSWY3DPEHPK3PXP'

function base32Decode(encoded: string): Buffer {
    const alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567'
    let bits = 0
    let value = 0
    const bytes: number[] = []
    for (const char of encoded.replace(/=+$/, '')) {
        value = (value << 5) | alphabet.indexOf(char)
        bits += 5
        if (bits >= 8) {
            bytes.push((value >>> (bits - 8)) & 0xff)
            bits -= 8
        }
    }
    return Buffer.from(bytes)
}

/** How long one code of an authenticator holds, in milliseconds. */
const TOTP_PERIOD = 30_000

/** The six digits an authenticator holding the seeded secret would show right now. */
export function demoTotpCode(now = Date.now()): string {
    const counter = Buffer.alloc(8)
    counter.writeBigUInt64BE(BigInt(Math.floor(now / TOTP_PERIOD)))
    const digest = createHmac('sha1', base32Decode(DEMO_TOTP_SECRET)).update(counter).digest()
    const offset = digest[digest.length - 1]! & 0xf
    const code = (((digest[offset]! & 0x7f) << 24)
        | (digest[offset + 1]! << 16)
        | (digest[offset + 2]! << 8)
        | digest[offset + 3]!) % 1_000_000
    return code.toString().padStart(6, '0')
}

/**
 * Answers the step-up prompt with whatever proof it asks for, wherever it appears: the seeded
 * password where the account has no second factor, the code from the seeded knowable TOTP secret
 * where it has one.
 *
 * Step-up asks every account for a fresh proof on the sensitive routes, and the stories meet it
 * like a member would: the dialog opens, the proof goes in, the request is retried. Answered
 * here rather than per story, because a dev session is one row per account replaced on every
 * sign-in - a second worker signing in as the same person wipes the first one's freshness, and
 * the five-minute window expires mid-run anyway, so the prompt can arrive in any story at any
 * moment. Only the dev suite runs this rule at all; the public demo instance is exempt.
 *
 * A dialog still open after an answer is answered again, alternating with the next period's code: a
 * code given at a period boundary arrives stale, and one another story spent counts as used.
 */
export async function answerStepUpPrompts(page: Page): Promise<void> {
    const dialog = page.getByRole('dialog').filter({hasText: 'Sicherheitsbestätigung erforderlich'})
    await page.addLocatorHandler(dialog, async () => {
        for (let attempt = 0; attempt < 3; attempt++) {
            const passwordField = dialog.getByPlaceholder('Dein Passwort')
            if (await passwordField.count() > 0) {
                await passwordField.fill(DEMO_PASSWORD)
            } else {
                await dialog.getByPlaceholder('000000').fill(demoTotpCode(Date.now() + (attempt % 2) * 30_000))
            }
            await dialog.getByRole('button', {name: 'Bestätigen', exact: true}).click()
            const closed = await dialog.waitFor({state: 'hidden', timeout: 5_000}).then(() => true, () => false)
            if (closed) return
        }
    }, {times: 20})
}

/**
 * Stamps the page's session as freshly proved, for a story that asks a guarded endpoint straight
 * over the API rather than through a screen: no dialog appears there, so the proof is given
 * up front. Good for the freshness window, which outlives any single story.
 *
 * An account with a second factor is refused the password on purpose and proves itself with the code
 * from the seeded knowable secret. A code counts once per period and several stories may prove the
 * same account inside one, so the next period's code is tried too, and where both are spent already the
 * story waits for the period after. A throttled answer stops early, since a second code would be refused
 * the same way; the caller waits and asks again.
 */
export async function freshStepUpProof(page: Page): Promise<void> {
    const headers = await apiHeaders(page)
    const response = await page.request.post('/api/v1/auth/stepup/password', {
        headers,
        data: {password: DEMO_PASSWORD},
    })
    if (response.ok()) return
    if (response.status() === 403) {
        for (let round = 0; round < 2; round++) {
            if (round > 0) await page.waitForTimeout(TOTP_PERIOD - Date.now() % TOTP_PERIOD + 250)
            for (const ahead of [0, TOTP_PERIOD]) {
                const totp = await page.request.post('/api/v1/auth/2fa/stepup', {
                    headers,
                    data: {factor: 'TOTP', proof: demoTotpCode(Date.now() + ahead)},
                })
                if (totp.ok()) return
                if (totp.status() === 429) throw new Error('The TOTP step-up was throttled')
            }
        }
        throw new Error('The TOTP step-up refused the codes of three periods')
    }
    throw new Error(`The password step-up answered ${response.status()}`)
}

/**
 * Takes the automatic answering off the page again, for the one story that is about the prompt
 * itself: proving where it opens and that its field takes a click. With the handler on, the
 * dialog is answered and gone before the story reaches it.
 */
export async function stopAnsweringStepUpPrompts(page: Page): Promise<void> {
    await page.removeLocatorHandler(
        page.getByRole('dialog').filter({hasText: 'Sicherheitsbestätigung erforderlich'}))
}

/**
 * Stamps a bare API context's session as freshly proved, the way {@link freshStepUpProof} does
 * for a page. Call it right before the guarded request rather than once at the start: a dev
 * session is one row per account replaced on every sign-in, so any story signing in as the same
 * person in the meantime takes the freshness with it. A refused password is answered with codes the
 * same way.
 */
export async function proveFreshly(api: APIRequestContext): Promise<void> {
    const password = await api.post('/api/v1/auth/stepup/password', {data: {password: DEMO_PASSWORD}})
    if (password.ok()) return
    if (password.status() === 403) {
        for (const ahead of [0, 30_000]) {
            const totp = await api.post('/api/v1/auth/2fa/stepup', {
                data: {factor: 'TOTP', proof: demoTotpCode(Date.now() + ahead)},
            })
            if (totp.ok()) return
            if (totp.status() === 429) break
        }
        throw new Error('The TOTP step-up refused both the current and the next code')
    }
    throw new Error(`The password step-up answered ${password.status()}`)
}

/**
 * The headers a story needs to ask the backend something as the person whose page it holds.
 *
 * The session cookie goes along with every `page.request` on its own, since the page's context holds
 * it. What the application adds by hand does not: the token a change has to carry, and the station
 * it keeps in the browser. A story that reads an endpoint rather than a screen - because what it is
 * about is the endpoint refusing - asks for these first.
 *
 * A page that has not been anywhere yet has no storage to read, so it is sent to the dashboard first.
 */
export async function apiHeaders(page: Page): Promise<Record<string, string>> {
    if (page.url() === 'about:blank') await page.goto('/org/dashboard/overview')

    const csrf = await csrfOf(page.context())
    if (!csrf) throw new Error('The page holds no session to ask the backend with')
    const station = await stationOf(page)
    return sessionHeaders({csrf}, station ?? undefined)
}

/**
 * The station the page's tab works in. A tab keeps its own once it has used one, and the shared value
 * only says where a new tab starts.
 */
export async function stationOf(page: Page): Promise<string | null> {
    return page.evaluate(() =>
        window.sessionStorage.getItem('tab_station_id') ?? window.localStorage.getItem('station_id'))
}

/**
 * Moves the page's tab to a cluster the way the switcher does: the tab's own value and the one a new
 * tab starts with. Takes effect with the next page load.
 */
export async function actForCluster(page: Page, clusterUid: string): Promise<void> {
    await page.evaluate(uid => {
        window.sessionStorage.setItem('tab_cluster_id', uid)
        window.localStorage.setItem('cluster_id', uid)
    }, clusterUid)
}

/**
 * Opens a page already carrying the role's session.
 *
 * The state holds both the session cookies and the chosen station, which is what a browser holds
 * after a login: a session alone leaves the station area redirecting to the station picker, so a
 * fixture that plants only the session lands every story on the wrong page.
 */
export async function pageAs(browser: Browser, role: 'manager' | 'member' | 'admin'): Promise<Page> {
    const context = await browser.newContext({storageState: storageStatePath(role)})
    const page = await context.newPage()
    await answerStepUpPrompts(page)
    return page
}

/**
 * A page logged in as an account nobody else is using.
 *
 * The stored sessions are shared by every story that asks for a role, so a story that ends a
 * session - logging out is the obvious one - would pull the ground from under every other story
 * running at that moment. Such a story takes an account of its own instead, and logs it in itself.
 * Only an account with an address will do, since that is what the login goes by.
 */
export async function pageAsThrowaway(
    browser: Browser,
    request: APIRequestContext,
    taken: string[],
    /** Whoever the story was cast as. Only the way in is needed, so a cast member will do. */
    named?: {email: string; stationId?: string},
): Promise<Page> {
    const accounts = await demoAccounts(request)
    const account = named ?? accounts.find(candidate =>
        candidate.userType === 'MEMBER'
        && !!candidate.email
        && candidate.stationId
        && !taken.includes(candidate.email))
    if (!account) throw new Error('No spare member account to log out with')

    const context = await browserContextWith(browser, await demoSignIn(request, account.email), account.stationId)
    const page = await context.newPage()
    await answerStepUpPrompts(page)
    return page
}

/**
 * A manager of some other station, for the stories about two stations meeting. Federation is only
 * itself when both sides are real: one station offering something and another seeing it. A different
 * station is not enough, since one person can run two; it has to be a different person as well.
 */
export async function otherStationManager(
    request: APIRequestContext,
    notStationId?: string,
    notEmail?: string,
): Promise<DemoAccount> {
    const accounts = await demoAccounts(request)
    const match = accounts.find(account => !!account.email
        && !!account.stationId
        && account.stationId !== notStationId
        && account.email !== notEmail
        && (account.permissions.includes('STATION_ADMINISTRATOR') || account.permissions.includes('STATION_MANAGER')))
    if (!match) throw new Error('No second station has a manager of its own to act as')
    return match
}

/**
 * The clusters an account may act for, asked as that account.
 *
 * A story that walks into the cluster area has to name which cluster it means, because the identity
 * travels on the header and nothing guesses it. Read rather than hardcoded, for the same reason the
 * demo accounts are: the seeder is free to rename what it builds.
 */
export async function clustersOf(page: Page): Promise<Cluster[]> {
    const headers = await apiHeaders(page)
    const response = await page.request.get('/api/v1/clusters', {headers})
    if (!response.ok()) throw new Error(`The cluster list answered ${response.status()}`)
    return response.json()
}

/**
 * A cluster as a story needs to know it: what to name, and the station it keeps its own things on.
 *
 * A cluster writes its knowledge base, its news and its calendar with the ordinary station screens, over
 * the station it owns. Writing them in a story therefore means naming that station the same way the
 * application does, which is why the id is part of what a story is handed.
 */
export interface Cluster {
    uid: string
    name: string
    homeStationId: string
}

/**
 * The headers that write for a cluster: its identity, and the station its own things live on.
 *
 * @param page    a signed-in page
 * @param cluster the cluster being written for
 */
export async function clusterHeaders(page: Page, cluster: Cluster): Promise<Record<string, string>> {
    return {
        ...await apiHeaders(page),
        'X-Cluster-Id': cluster.uid,
        'X-Station-Id': cluster.homeStationId,
    }
}

/**
 * A page already inside the cluster area, acting for the first cluster its account may act for.
 *
 * The application plants the same key when somebody uses the switcher; a story that is not about
 * the switcher plants it directly rather than clicking through it every time.
 */
export async function enterCluster(page: Page): Promise<Cluster> {
    const cluster = await theSeededCluster(page)
    await actForCluster(page, cluster.uid)
    return cluster
}

/**
 * The cluster the demo is about, distinguished from the ones the stories make.
 *
 * Several stories create a cluster of their own to govern, and the administrator is appointed to every one
 * of them, so "the first cluster this account may act for" stops meaning anything the moment two stories
 * run at once. The seeded one is the only one with stations under it, which is also what makes it the one
 * worth writing a story about. It is distinguished by name, because asking a cluster for its stations
 * needs a right the narrower cluster roles do not hold.
 */
export async function theSeededCluster(page: Page): Promise<Cluster> {
    const clusters = await clustersOf(page)
    if (!clusters.length) throw new Error('This account may act for no cluster')

    const seeded = clusters.find(cluster => !cluster.name.startsWith(MADE_BY_A_STORY))
    if (!seeded) throw new Error('Every cluster this account may act for was made by a story')
    return seeded
}

/**
 * A demo account holding a cluster right, so a story names the rights it needs rather than a person.
 *
 * The seeder gives the cluster an administrator, somebody who only looks after members and somebody who
 * only looks after gear. A story asking for the narrowest of the three is what makes the permission part
 * of the test instead of an accident.
 */
export async function clusterAccountWith(request: APIRequestContext, permission: string): Promise<DemoAccount> {
    const accounts = await demoAccounts(request)
    const match = accounts.find(account =>
        !!account.email && (account.clusterPermissions ?? []).includes(permission))
    if (!match) throw new Error(`No demo account may ${permission} for a cluster`)
    return match
}

/**
 * The narrowest cluster account that can do the thing, preferring one that is not the administrator.
 *
 * An administrator holds every right, so asking only for the right would keep finding them and the story
 * would never prove the right does anything on its own.
 */
export async function clusterAccountOnlyWith(request: APIRequestContext, permission: string): Promise<DemoAccount> {
    const accounts = await demoAccounts(request)
    const holders = accounts.filter(account =>
        !!account.email && (account.clusterPermissions ?? []).includes(permission))
    if (!holders.length) throw new Error(`No demo account may ${permission} for a cluster`)
    return holders.reduce((narrowest, account) =>
        (account.clusterPermissions ?? []).length < (narrowest.clusterPermissions ?? []).length ? account : narrowest)
}

/**
 * A page signed in as the given account, with the cluster area already entered.
 *
 * Its own context rather than one of the three shared ones, because the cluster roles are held by demo
 * members the station stories are also acting as, and planting a cluster into a shared session would
 * follow those stories around.
 */
export async function clusterPage(
    browser: Browser,
    request: APIRequestContext,
    account: DemoAccount,
): Promise<Page> {
    const context = await browserContextWith(browser, await demoSignIn(request, account.email), account.stationId)
    const page = await context.newPage()
    await answerStepUpPrompts(page)
    await enterCluster(page)
    return page
}

/**
 * The stations a cluster has, asked as somebody who may act for it.
 *
 * A story about what the cluster reaches needs to know which stations those are, and the names are the
 * seeder's to change.
 */
export async function clusterStations(page: Page): Promise<{uid: string; name: string}[]> {
    const headers = await apiHeaders(page)
    const cluster = await enterCluster(page)
    const response = await page.request.get('/api/v1/cluster/stations', {
        headers: {...headers, 'X-Cluster-Id': cluster.uid},
    })
    if (!response.ok()) throw new Error(`The cluster station list answered ${response.status()}`)
    return response.json()
}

/** A station the instance offers demo logins for, with everybody at it. */
export interface DemoStationGroup {
    stationId?: string
    stationName?: string
    accounts?: DemoAccount[]
}

/**
 * The demo's stations, each with the accounts at it, in the order the instance lists them.
 *
 * Grouped rather than flattened, because a story looking for a station of a certain kind needs the
 * station and not just the people: which station is which is the seeder's business, and every fixture
 * below finds one by asking rather than by name.
 */
export async function demoStationGroups(request: APIRequestContext): Promise<DemoStationGroup[]> {
    const response = await request.get('/api/v1/demo/accounts')
    if (!response.ok()) throw new Error(`The demo accounts endpoint answered ${response.status()}`)
    return (await response.json()).stationGroups ?? []
}

/** Whoever at this station may act for it. */
function managersOf(group: DemoStationGroup): DemoAccount[] {
    return (group.accounts ?? []).filter(account => !!account.email
        && (account.permissions.includes('STATION_ADMINISTRATOR')
            || account.permissions.includes('STATION_MANAGER')))
}

/**
 * The cluster a station answers to, asked as one of its managers.
 *
 * @returns what the station reports about its cluster, or null when this manager cannot ask
 */
async function clusterOf(
    request: APIRequestContext,
    group: DemoStationGroup,
    account: DemoAccount,
): Promise<{clusterUid?: string; clusterName?: string} | null> {
    const login = await request.post('/api/v1/demo/login', {data: {email: account.email}})
    if (!login.ok()) return null
    const cluster = await request.get('/api/v1/station/cluster', {
        headers: {'X-Station-Id': group.stationId ?? ''},
    })
    return cluster.ok() ? cluster.json() : null
}

/**
 * A manager of a station that answers to a cluster.
 *
 * The station stories pick whichever station has both a manager and a member, and that is not
 * necessarily one inside a cluster: the demo deliberately leaves two outside. A story about what a
 * cluster does to a station has to be at one of the stations it actually governs, and never one a
 * story built for itself, since those come and go.
 */
export async function clusterStationManager(request: APIRequestContext): Promise<DemoAccount> {
    for (const group of await demoStationGroups(request)) {
        for (const account of managersOf(group)) {
            const cluster = await clusterOf(request, group, account)
            if (cluster?.clusterUid && !String(cluster.clusterName ?? '').startsWith(MADE_BY_A_STORY)) {
                return {...account, stationId: group.stationId}
            }
        }
    }
    throw new Error('No station inside a cluster has a manager of its own to act as')
}

/**
 * An ordinary member of the station that answers to a cluster.
 *
 * The counterpart of {@link clusterStationManager}: a story where somebody has a piece of the cluster's
 * gear in their hands needs the two of them at the same station, and the shared member fixture is at the
 * station standing outside every cluster.
 */
export async function clusterStationMember(request: APIRequestContext): Promise<DemoAccount> {
    const manager = await clusterStationManager(request)
    const accounts = await demoAccounts(request)
    const member = accounts.find(account => !!account.email
        && account.stationId === manager.stationId
        && account.userType === 'MEMBER')
    if (!member) throw new Error('The station inside a cluster has no ordinary member to act as')
    return member
}

/**
 * A manager of the full demo station that answers to nobody.
 *
 * The demo builds the same station twice, one inside an association and one outside it, so that every
 * feature can be looked at both ways. This is the outside half, and it is the one the stories about
 * standing alone act on. Of the stations in no cluster it is the one carrying the demo's whole cast,
 * which the spare stations beside it come nowhere near.
 */
export async function standaloneStationManager(request: APIRequestContext): Promise<DemoAccount> {
    const groups = [...await demoStationGroups(request)]
        .sort((first, second) => (second.accounts?.length ?? 0) - (first.accounts?.length ?? 0))
    for (const group of groups) {
        for (const account of managersOf(group)) {
            const cluster = await clusterOf(request, group, account)
            if (cluster && !cluster.clusterUid) return {...account, stationId: group.stationId}
        }
    }
    throw new Error('No full station stands outside every cluster')
}

/**
 * A page signed in as the person who looks after the cluster's gear, acting for the cluster.
 *
 * Its own context because the account is also somebody at a station, and planting a cluster into the
 * shared session would follow the station stories around. The station header travels too: the same person
 * works a station queue and the cluster's, and which one they mean is the header's job to indicate.
 */
export async function clusterGearManagerPage(browser: Browser, request: APIRequestContext): Promise<Page> {
    const account = await clusterAccountOnlyWith(request, 'CLUSTER_INVENTORY_MOVEMENTS')
    return clusterPage(browser, request, account)
}

interface Fixtures {
    /**
     * Takes away the people a story made, once it has finished with them.
     *
     * <p>Nothing asks for this one: it runs for every story, because the stories that make somebody
     * are exactly the ones that would not think to clear them away. See {@code createdMembers}.
     */
    tidyUp: undefined
    /**
     * What the content security policy refused while the story ran. Runs for every story and fails
     * it when anything was refused, see {@code csp}.
     */
    cspViolations: string[]
    managerPage: Page
    memberPage: Page
    adminPage: Page
    partnerManagerPage: Page
    /** A manager of a station that answers to a cluster, which the shared manager is not. */
    clusterStationManagerPage: Page
    /** An ordinary member of that same station, for the stories that need both. */
    clusterStationMemberPage: Page
    /** A manager of the full station that answers to nobody, which is the other half of the demo. */
    standaloneStationManagerPage: Page
}

export const test = base.extend<Fixtures>({
    tidyUp: [async ({}, use) => {
        await use(undefined)
        await removeMade()
    }, {auto: true}],

    cspViolations: [async ({browser}, use) => {
        const violations: string[] = []
        const restore = watchNewContexts(browser, violations)
        try {
            await use(violations)
        } finally {
            restore()
        }
        expect(violations, 'the content security policy refused nothing').toEqual([])
    }, {auto: true}],

    context: async ({context, cspViolations}, use) => {
        listenForCspViolations(context, cspViolations)
        await use(context)
    },

    managerPage: async ({browser}, use) => {
        const page = await pageAs(browser, 'manager')
        await use(page)
        await page.context().close()
    },

    memberPage: async ({browser}, use) => {
        const page = await pageAs(browser, 'member')
        await use(page)
        await page.context().close()
    },

    adminPage: async ({browser}, use) => {
        const page = await pageAs(browser, 'admin')
        await use(page)
        await page.context().close()
    },

    partnerManagerPage: async ({browser, request}, use) => {
        const {manager} = await stationPeers(request)
        const other = await otherStationManager(request, manager.stationId, manager.email)
        const page = await pageAsThrowaway(browser, request, [], other)
        await use(page)
        await page.context().close()
    },

    clusterStationManagerPage: async ({browser, request}, use) => {
        const page = await pageAsThrowaway(browser, request, [], await clusterStationManager(request))
        await use(page)
        await page.context().close()
    },

    clusterStationMemberPage: async ({browser, request}, use) => {
        const page = await pageAsThrowaway(browser, request, [], await clusterStationMember(request))
        await use(page)
        await page.context().close()
    },

    standaloneStationManagerPage: async ({browser, request}, use) => {
        const page = await pageAsThrowaway(browser, request, [], await standaloneStationManager(request))
        await use(page)
        await page.context().close()
    },
})

export {expect} from '@playwright/test'
