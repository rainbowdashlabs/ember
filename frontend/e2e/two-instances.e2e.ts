/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    expect,
    homeBaseUrl,
    homeInternalUrl,
    homePublishedUrl,
    instanceRequest,
    instanceRequestAs,
    peerBaseUrl,
    peerInternalUrl,
    stationManagerOf,
    test,
} from './fixtures/peer'
import {apiHeaders, pageAsThrowaway, proveFreshly} from './fixtures/auth'
import {unique} from './fixtures/unique'
import {stationDay} from './fixtures/stationDay'
import {request, type APIRequestContext, type Page} from '@playwright/test'
import {must} from './fixtures/must'
import {ONE_PIXEL_PNG} from './fixtures/pictures'

/** What a station reports about a partner. Only the parts a story here reads. */
interface Partner {
    id: number
    status: string
    remoteHost: string | null
    partnerStationId: string
}

/** Every partner of the station this context acts for. */
async function partnersOf(api: APIRequestContext): Promise<Partner[]> {
    const response = await api.get('/api/v1/federation/partners')
    if (!response.ok()) throw new Error(`The partner list answered ${response.status()}`)
    return (await response.json()).map((entry: {partner: Partner}) => entry.partner)
}

/**
 * The one partner naming the given station, of all this station has.
 *
 * Asked for by identity rather than by name: both instances are seeded from the same list, so a
 * station of the second is called exactly what a station of the first is called, and only the
 * identity distinguishes the two.
 */
async function partnerWith(api: APIRequestContext, stationUid: string): Promise<Partner> {
    const matching = (await partnersOf(api)).filter(partner => partner.partnerStationId === stationUid)
    if (matching.length !== 1) throw new Error(`${matching.length} partners name station ${stationUid}, expected one`)
    return must(matching[0], `the partner naming station ${stationUid}`)
}

/**
 * Two installations of the application, not two stations of one.
 *
 * Everything federation does happens between instances, so a suite with one instance can only ever
 * cover the case of a station talking to a station beside it in the same database. These stories are
 * the ground the federation stories stand on: that the second instance is genuinely a second one,
 * that each of them can call the other over the network, and that two of their stations pair up
 * over it.
 */
test.describe('Two instances', () => {
    /**
     * The second instance keeps its own stations.
     *
     * Made rather than merely counted: both instances run the same seeder, so a story comparing
     * what they were born with would compare two lists of the same names and prove nothing about
     * where the rows live. A station that exists on one and not on the other does prove it.
     *
     * The first instance's own stations are counted as well, so that the missing one means what it
     * appears to: an instance answering with nothing at all would pass the same assertion for the wrong
     * reason.
     */
    test('a station made on the second instance is unknown to the first', async ({
        peerAdminApi,
        homeAdminApi,
    }) => {
        const name = unique('E2E-Zweite-Instanz')

        const created = await peerAdminApi.post('/api/v1/stations', {data: {name}})
        expect(created.status()).toBe(201)
        const {id: uid} = await created.json()
        expect(uid).toBeTruthy()

        const onPeer = await peerAdminApi.get('/api/v1/stations')
        expect(onPeer.ok()).toBe(true)
        expect((await onPeer.json()).map((station: {id: string}) => station.id)).toContain(uid)

        const onHome = await homeAdminApi.get('/api/v1/stations')
        expect(onHome.ok()).toBe(true)
        const homeStations: {id: string}[] = await onHome.json()
        expect(homeStations.map(station => station.id)).not.toContain(uid)
        expect(homeStations.length).toBeGreaterThan(0)
    })

    /**
     * Each instance calls the other and gets the other one back.
     *
     * The probe is the cheapest call one instance makes to another: an administrator names an
     * address, the server fetches that address itself and reports what answered. That the answer
     * carries the far instance's identity and not the near one's is what shows a real network hop
     * happened, and the address it goes to is the one a container can resolve - the port on the
     * host, which is how the stories reach both, is the caller itself as far as a container is
     * concerned.
     *
     * The address each one publishes is checked against the one its caller used, because that is
     * what an invitation or a peer entry carries: a base address that only the instance itself can
     * resolve is the usual reason such a setup works on the second attempt rather than the first.
     */
    test('each instance reaches the other over HTTP', async ({peerAdminApi, homeAdminApi}) => {
        const homeIdentity = await homeAdminApi.get('/api/v1/admin/discovery/identity')
        expect(homeIdentity.ok()).toBe(true)
        const home = await homeIdentity.json()

        const peerIdentity = await peerAdminApi.get('/api/v1/admin/discovery/identity')
        expect(peerIdentity.ok()).toBe(true)
        const peer = await peerIdentity.json()

        expect(peer.instanceId).toBeTruthy()
        expect(peer.instanceId).not.toBe(home.instanceId)

        const fromPeer = await peerAdminApi.post('/api/v1/admin/discovery/peers/probe', {
            data: {baseUrl: homeInternalUrl()},
        })
        expect(fromPeer.ok()).toBe(true)
        expect((await fromPeer.json()).instanceId).toBe(home.instanceId)

        const fromHome = await homeAdminApi.post('/api/v1/admin/discovery/peers/probe', {
            data: {baseUrl: peerInternalUrl()},
        })
        expect(fromHome.ok()).toBe(true)
        const answered = await fromHome.json()
        expect(answered.instanceId).toBe(peer.instanceId)
        expect(answered.baseUrl).toBe(peerInternalUrl())
    })

    /**
     * Two stations on two instances become partners from an invite code, and both sides show that.
     *
     * This is the whole point of a second instance. A code names the station and the address it
     * lives at; the station entering it calls that address, the issuing side redeems the token and
     * answers with its own half, and each writes a partner row naming the other. Nothing of that
     * happens between two stations of one instance, where the same exchange is a method call.
     *
     * The code travels from the second instance to the first and not the other way, because the
     * first instance publishes the address its browser needs and a container cannot reach that one.
     *
     * The inviting station is made for the story rather than taken from the seed. Both instances are
     * seeded from the same list and derive a station's identity from its name, so the seeded
     * stations of one are the seeded stations of the other by identity, and a station handed such a
     * code sees that it is being invited to federate with itself. Its manager is a seeded account
     * handed the fresh station, because the federation routes ask for a fresh proof and a manager
     * made mid-story holds nothing to prove itself with: no password until its setup mail, no
     * second factor ever.
     */
    test('a station takes up an invite code from the other instance', async ({peerAdminApi, homeManagerApi}) => {
        const name = unique('E2E-Gegenstelle')
        const manager = await stationManagerOf(peerBaseUrl())
        const created = await peerAdminApi.post('/api/v1/stations', {data: {name, managerEmail: manager.email}})
        expect(created.status()).toBe(201)
        const {id: invitingStation} = await created.json()

        const inviting = await instanceRequestAs(peerBaseUrl(), {email: manager.email, stationId: invitingStation})
        try {
            await proveFreshly(inviting)
            const invited = await inviting.post('/api/v1/federation/invite')
            expect(invited.ok()).toBe(true)
            const {inviteCode} = await invited.json()
            expect(inviteCode).toContain('ember-')

            await proveFreshly(homeManagerApi)
            const accepted = await homeManagerApi.post('/api/v1/federation/accept', {data: {inviteCode}})
            expect(accepted.status(), await accepted.text()).toBe(201)

            const here = await partnerWith(homeManagerApi, invitingStation)
            expect(here.remoteHost).toBe(peerInternalUrl())
            expect(here.status).not.toBe('PENDING')

            const there = await partnersOf(inviting)
            expect(there).toHaveLength(1)
            const theirs = must(there[0], 'the partner the other instance now holds')
            expect(theirs.remoteHost).toBe(homePublishedUrl())
            expect(theirs.status).not.toBe('PENDING')
            expect(theirs.partnerStationId).not.toBe(invitingStation)
        } finally {
            await inviting.dispose()
        }
    })

    /**
     * A station the second instance publishes shows on the first instance's discovery page.
     *
     * <p>The first instance learns of the second as a peer, fetches its published stations into its
     * own cache and lists them from there, marked with the instance they belong to. A new station
     * shows nothing public yet, so its tile offers no link to a page that would lead nowhere.
     * A station made on the second instance is listed publicly from the start,
     * which is what puts it on the card the second instance publishes. It is made for the story
     * because the seeded stations of the two share their identities, and a card naming a station of
     * the first instance is one the first instance already lists as its own.
     */
    test('a station of the other instance is listed on the discovery page', async ({
        peerAdminApi,
        homeAdminApi,
        page,
    }) => {
        const name = unique('E2E-Fernwache')
        const created = await peerAdminApi.post('/api/v1/stations', {data: {name}})
        expect(created.status()).toBe(201)
        const {id: uid} = await created.json()

        await proveFreshly(homeAdminApi)
        const added = await homeAdminApi.post('/api/v1/admin/discovery/peers', {data: {baseUrl: peerInternalUrl()}})
        expect(added.ok(), await added.text()).toBe(true)
        const fetched = await homeAdminApi.post('/api/v1/admin/discovery/discover-now')
        expect(fetched.ok(), await fetched.text()).toBe(true)

        const visitor = await instanceRequest(homeBaseUrl())
        try {
            const listed = await visitor.get('/api/v1/public/discovery')
            expect(listed.ok()).toBe(true)
            const entries: {
                stationUid: string
                instanceHost: string | null
                instanceUrl: string | null
                publicPageUrl: string | null
            }[] =
                await listed.json()
            const entry = must(entries.find(e => e.stationUid === uid), 'the station of the other instance')
            const host = new URL(peerInternalUrl()).hostname
            expect(entry.instanceHost).toBe(host)
            expect(entry.instanceUrl).toBe(peerInternalUrl())
            expect(entry.publicPageUrl).toBeNull()

            await page.goto(`/discovery?q=${encodeURIComponent(name)}`)
            await expect(page.getByText(name, {exact: true})).toBeVisible()
            await expect(page.getByText(`Instanz: ${host}`)).toBeVisible()
            await expect(page.getByRole('link', {name: `Zur Wache ${name} auf ${host}`})).toHaveCount(0)
        } finally {
            await visitor.dispose()
        }
    })

    /**
     * A file of an event travels from the instance that owns it to the instance that reads it.
     *
     * <p>This is the story a single instance cannot cover. Between two stations of one database the
     * owning station's answer is a method call; here it crosses the wire, where the channel carries
     * text and the bytes have to survive being written as text and read back. The reading side is
     * handed exactly what the owning side decided: the open file with its bytes intact, and a
     * refusal for the one kept back, asked for by the id it never saw.
     */
    test('a partner instance is handed the open file of a shared event', async ({
        peerAdminApi,
        homeManagerApi,
    }) => {
        const manager = await stationManagerOf(peerBaseUrl())
        const created = await peerAdminApi.post('/api/v1/stations', {
            data: {name: unique('E2E-Dateiwache'), managerEmail: manager.email},
        })
        expect(created.status()).toBe(201)
        const {id: owningStation} = await created.json()

        const owner = await instanceRequestAs(peerBaseUrl(), {email: manager.email, stationId: owningStation})
        try {
            await proveFreshly(owner)
            const invited = await owner.post('/api/v1/federation/invite')
            expect(invited.ok()).toBe(true)
            const {inviteCode} = await invited.json()

            await proveFreshly(homeManagerApi)
            const accepted = await homeManagerApi.post('/api/v1/federation/accept', {data: {inviteCode}})
            expect(accepted.status(), await accepted.text()).toBe(201)

            const eventId = await eventSharedWithEveryPartner(owner)
            const fileId = await uploadedFile(owner)
            const openLabel = unique('Laufzettel')
            const internalLabel = unique('Einsatzplan')
            const open = await attachedFile(owner, eventId, fileId, openLabel, false)
            const internal = await attachedFile(owner, eventId, fileId, internalLabel, true)

            const listed = await homeManagerApi.get(
                `/api/v1/federated/${owningStation}/events/${eventId}/attachments`)
            expect(listed.ok(), await listed.text()).toBe(true)
            const names = ((await listed.json()) as {name: string}[]).map(file => file.name)
            expect(names).toEqual([openLabel])

            const handed = await homeManagerApi.get(
                `/api/v1/federated/${owningStation}/events/${eventId}/attachments/${open}/file`)
            expect(handed.ok(), await handed.text()).toBe(true)
            expect((await handed.body()).length, 'the bytes survived the crossing').toBe(PIXEL.length)

            const refused = await homeManagerApi.get(
                `/api/v1/federated/${owningStation}/events/${eventId}/attachments/${internal}/file`)
            expect(refused.ok(), 'the owning instance refuses what its event keeps back').toBe(false)
        } finally {
            await owner.dispose()
        }
    })

    /**
     * A visitor from another instance meets the same door a member does.
     *
     * <p>The station holding the appointment used to ask one question of them, whether the event was
     * shared, and then write the registration down whatever else was true. So somebody from a partner
     * could take a place at an appointment whose list had closed, which the station's own members
     * could not, and the list filled up with people its own door would have turned away.
     *
     * <p>It also proves the other half: a place given up is recorded rather than deleted, and can be
     * taken back for a few minutes by the clock of the station that holds it.
     */
    test('a partner station\'s member meets the deadline and the way back', async ({
        peerAdminApi,
        homeManagerApi,
    }) => {
        const manager = await stationManagerOf(peerBaseUrl())
        const created = await peerAdminApi.post('/api/v1/stations', {
            data: {name: unique('E2E-Fristwache'), managerEmail: manager.email},
        })
        expect(created.status()).toBe(201)
        const {id: owningStation} = await created.json()

        const owner = await instanceRequestAs(peerBaseUrl(), {email: manager.email, stationId: owningStation})
        try {
            await proveFreshly(owner)
            const invited = await owner.post('/api/v1/federation/invite')
            expect(invited.ok()).toBe(true)
            const {inviteCode} = await invited.json()

            await proveFreshly(homeManagerApi)
            const accepted = await homeManagerApi.post('/api/v1/federation/accept', {data: {inviteCode}})
            expect(accepted.status(), await accepted.text()).toBe(201)

            const eventId = await sharedEventTakingRegistrations(owner, null)
            const eventDate = stationDay(new Date(Date.now() + 86_400_000))
            const register = `/api/v1/federated/${owningStation}/events/${eventId}/register`

            const signedUp = await homeManagerApi.post(register, {data: {eventDate, memberId: null}})
            expect(signedUp.status(), await signedUp.text()).toBe(201)

            const withdrawn = await homeManagerApi.delete(register, {data: {eventDate, memberId: null}})
            expect(withdrawn.ok(), await withdrawn.text()).toBe(true)

            const back = await homeManagerApi.post(`${register}/undo`, {data: {eventDate, memberId: null}})
            expect(back.ok(), 'the other instance puts the place back while its own clock allows')
                .toBe(true)

            const closedId = await sharedEventTakingRegistrations(owner, new Date(Date.now() - 3_600_000))
            const closedRegister = `/api/v1/federated/${owningStation}/events/${closedId}/register`
            const tooLate = await homeManagerApi.post(closedRegister, {data: {eventDate, memberId: null}})
            expect(tooLate.ok(), 'a closed list is closed to a visitor too').toBe(false)
        } finally {
            await owner.dispose()
        }
    })

    /**
     * A station hands a partner a number of places and lets them fill it.
     *
     * <p>Who decides is the thing this proves. The holder keeps the places and the counting, so the
     * partner asks and is answered yes until the number runs out. Nobody at the holder is asked about each
     * person: that was the point of handing it over.
     */
    test('a station hands a partner places and the partner fills them', async ({
        peerAdminApi,
        homeManagerApi,
    }) => {
        const manager = await stationManagerOf(peerBaseUrl())
        const created = await peerAdminApi.post('/api/v1/stations', {
            data: {name: unique('E2E-Platzwache'), managerEmail: manager.email},
        })
        expect(created.status()).toBe(201)
        const {id: owningStation} = await created.json()

        const owner = await instanceRequestAs(peerBaseUrl(), {email: manager.email, stationId: owningStation})
        try {
            await proveFreshly(owner)
            const invited = await owner.post('/api/v1/federation/invite')
            expect(invited.ok()).toBe(true)
            const {inviteCode} = await invited.json()

            await proveFreshly(homeManagerApi)
            const accepted = await homeManagerApi.post('/api/v1/federation/accept', {data: {inviteCode}})
            expect(accepted.status(), await accepted.text()).toBe(201)

            const eventId = await sharedEventTakingRegistrations(owner, null)
            const eventDate = stationDay(new Date(Date.now() + 86_400_000))

            const partners = await partnersOf(owner)
            const guest = must(partners[0], 'the holder sees the station it just invited')

            const handed = await owner.put(`/api/v1/events/${eventId}/partner-places/${guest.id}`, {
                data: {slotBudget: 1, partnerConfirms: true},
            })
            expect(handed.ok(), await handed.text()).toBe(true)

            const register = `/api/v1/federated/${owningStation}/events/${eventId}/register`
            const signedUp = await homeManagerApi.post(register, {data: {eventDate, memberId: null}})
            expect(signedUp.status(), await signedUp.text()).toBe(201)
            expect((await signedUp.json()).status, 'a place that has to be chosen is not given at once')
                .toBe('PENDING')

            const chosen = await homeManagerApi.post(`${register}/confirm`, {data: {eventDate, memberId: null}})
            expect(chosen.ok(), 'the partner spends one of the places it was given').toBe(true)

            const again = await homeManagerApi.post(`${register}/confirm`, {data: {eventDate, memberId: null}})
            expect(again.ok(), 'and the one place it was given is spent exactly once').toBe(false)
        } finally {
            await owner.dispose()
        }
    })
})

/** A station the second instance made for a story, with its manager signed in there. */
interface PeerStation {
    uid: string
    name: string
    api: APIRequestContext
}

/**
 * A fresh station of the second instance, run by a seeded manager of that instance.
 *
 * Fresh because the seeded stations of the two instances share their identities, and a station
 * asked to federate with one of those would be asked to federate with itself.
 */
async function stationOnPeer(peerAdminApi: APIRequestContext, prefix: string): Promise<PeerStation> {
    const name = unique(prefix)
    const manager = await stationManagerOf(peerBaseUrl())
    const created = await peerAdminApi.post('/api/v1/stations', {data: {name, managerEmail: manager.email}})
    expect(created.status()).toBe(201)
    const {id: uid} = await created.json()
    const api = await instanceRequestAs(peerBaseUrl(), {email: manager.email, stationId: uid})
    return {uid, name, api}
}

/**
 * The first instance takes the second as a discovery peer and fetches what it publishes.
 *
 * Adding the peer pings it, and the ping is what introduces the first instance to the second: a
 * request to federate is only taken from an instance the receiver knows from discovery.
 */
async function knowEachOther(homeAdminApi: APIRequestContext): Promise<void> {
    await proveFreshly(homeAdminApi)
    const added = await homeAdminApi.post('/api/v1/admin/discovery/peers', {data: {baseUrl: peerInternalUrl()}})
    expect(added.ok(), await added.text()).toBe(true)
    const fetched = await homeAdminApi.post('/api/v1/admin/discovery/discover-now')
    expect(fetched.ok(), await fetched.text()).toBe(true)
}

/** The first instance's backend, asked as whoever the page is signed in as and for the station it chose. */
async function asThePage(page: Page): Promise<APIRequestContext> {
    return request.newContext({
        baseURL: homeBaseUrl(),
        storageState: await page.context().storageState(),
        extraHTTPHeaders: await apiHeaders(page),
    })
}

/** Whether the signed-in member of this context was notified of something of the given kind. */
async function wasTold(api: APIRequestContext, type: string): Promise<boolean> {
    const response = await api.get('/api/v1/notifications')
    expect(response.ok(), await response.text()).toBe(true)
    return ((await response.json()) as {type: string}[]).some(entry => entry.type === type)
}

/**
 * Asking a station of another instance to federate, the way a station of the same instance is asked.
 *
 * <p>The request goes from the first instance to the second, where the asked station's managers are
 * notified and answer. The answer cannot be pushed back here: the second instance knows the first only
 * by the address the browser uses, which no container can reach. The first instance asks for it
 * instead when its federation page lists what it sent, which is the same way a real instance learns
 * an answer whose push did not arrive.
 */
test.describe('Federation requests between instances', () => {
    test('a station asks a station of the other instance from its tile and both become partners', async ({
        peerAdminApi,
        homeAdminApi,
        managerPage: page,
    }) => {
        const asked = await stationOnPeer(peerAdminApi, 'E2E-Anfragewache')
        try {
            await knowEachOther(homeAdminApi)

            await page.goto(`/discovery?q=${encodeURIComponent(asked.name)}`)
            await expect(page.getByText(asked.name, {exact: true}).first()).toBeVisible()
            await page.getByRole('button', {name: 'Verbinden', exact: true}).click()
            await expect(page.getByText('Föderationsanfrage gesendet!')).toBeVisible()
            const homeManagerApi = await asThePage(page)

            expect(await wasTold(asked.api, 'FEDERATION_REQUEST_RECEIVED'), 'the asked station is told').toBe(true)
            const waiting = await asked.api.get('/api/v1/federation/remote-requests')
            expect(waiting.ok(), await waiting.text()).toBe(true)
            const requests: {id: number; instanceHost: string}[] = await waiting.json()
            expect(requests).toHaveLength(1)
            const request = must(requests[0], 'the request waiting at the asked station')
            expect(request.instanceHost).toBe(new URL(homePublishedUrl()).host)

            await proveFreshly(asked.api)
            const accepted = await asked.api.post(`/api/v1/federation/remote-requests/${request.id}/accept`)
            expect(accepted.ok(), await accepted.text()).toBe(true)

            await expect.poll(async () => {
                const outgoing = await homeManagerApi.get('/api/v1/federation/outgoing-requests')
                expect(outgoing.ok(), await outgoing.text()).toBe(true)
                const stillSent: {stationName: string}[] = await outgoing.json()
                return stillSent.map(entry => entry.stationName)
            }, {message: 'the answer is fetched in the background once the list is read'}).not.toContain(asked.name)

            const here = await partnerWith(homeManagerApi, asked.uid)
            expect(here.status).toBe('ACTIVE')
            expect(here.remoteHost).toBe(peerInternalUrl())
            const there = await partnersOf(asked.api)
            expect(there).toHaveLength(1)
            const theirs = must(there[0], 'the partner the asked station now holds')
            expect(theirs.status).toBe('ACTIVE')
            expect(theirs.remoteHost).toBe(homePublishedUrl())

            expect(await wasTold(homeManagerApi, 'FEDERATION_REQUEST_ACCEPTED'), 'the asking station is told')
                .toBe(true)
            await homeManagerApi.dispose()
        } finally {
            await asked.api.dispose()
        }
    })

    test('a pairing code from the public page asks a station of the other instance', async ({
        peerAdminApi,
        homeAdminApi,
        managerPage: page,
    }) => {
        const asked = await stationOnPeer(peerAdminApi, 'E2E-Codewache')
        try {
            await knowEachOther(homeAdminApi)
            await page.goto(`/discovery?q=${encodeURIComponent(asked.name)}`)
            await expect(page.getByText(asked.name, {exact: true}).first()).toBeVisible()
            await page.getByRole('button', {name: 'Code anfordern'}).click()
            const shownCode = page.locator('code').filter({hasText: 'ember-'})
            await expect(shownCode).toBeVisible()
            const inviteCode = must(await shownCode.textContent(), 'the pairing code the page shows').trim()

            await page.goto('/station/federate')
            await page.getByRole('button', {name: 'Partner hinzufügen'}).click()
            await page.getByPlaceholder('Einladungscode einfügen...').fill(inviteCode)
            await page.getByRole('button', {name: 'Verbinden', exact: true}).click()

            await expect(page.getByText('Föderationsanfrage gesendet!')).toBeVisible()
            const sentRow = page.locator('main').getByText(asked.name, {exact: true})
            await expect(sentRow).toBeVisible()
            await expect(page.locator('main').getByText('Wartet auf Antwort').first()).toBeVisible()

            const waiting = await asked.api.get('/api/v1/federation/remote-requests')
            expect(waiting.ok(), await waiting.text()).toBe(true)
            expect(await waiting.json()).toHaveLength(1)
        } finally {
            await asked.api.dispose()
        }
    })
})

/**
 * Lending between two installations works the way it works between two stations of one.
 *
 * <p>The borrowing station finds what the lending one offers, asks for it, and the request is
 * written down at both ends under one identity. The lending station agrees and hands the gear over
 * on its own instance, the borrowing station reads that in the thread it shares with it, and the
 * lending station checks the gear back piece by piece.
 *
 * <p>Every call here goes from the first instance to the second. The second one knows the first
 * only by the address the browser uses, which no container can reach, so what the lending station
 * pushes back is checked where it can be read: in the thread the borrowing station fetches.
 */
test.describe('Lending between instances', () => {
    test('a station borrows gear from a partner on the other instance', async ({
        peerAdminApi,
        homeManagerApi,
    }) => {
        const {lender, lendingStation} = await pairedLender(peerAdminApi, homeManagerApi)
        try {
            const shelf = unique('Leihregal')
            const inventoryId = await offeredShelf(lender, shelf)

            const browsed = await homeManagerApi.get('/api/v1/federated/lending/kinds')
            expect(browsed.ok(), await browsed.text()).toBe(true)
            const offers = (await browsed.json()).offers as {inventoryName: string; stationId: string}[]
            const offer = offers.find(entry => entry.inventoryName === shelf)
            expect(offer?.stationId, 'the other instance offers its shelf').toBe(lendingStation)

            const day = stationDay(new Date(Date.now() + 86_400_000))
            const asked = await homeManagerApi.post('/api/v1/lending/requests', {
                data: {owningStationId: lendingStation, dateFrom: day, dateTo: day, items: [{inventoryId, quantity: 1}]},
            })
            expect(asked.status(), await asked.text()).toBe(201)
            const borrowing = (await asked.json()).request.id

            const listed = await lender.get('/api/v1/lending/requests')
            expect(listed.ok(), await listed.text()).toBe(true)
            const copies = (await listed.json()) as {request: {id: number; status: string}; itemSummary: string}[]
            const copy = must(copies[0], 'the lending station holds its copy of the request')
            expect(copy.request.status).toBe('REQUESTED')
            expect(copy.itemSummary).toContain(shelf)

            const approved = await lender.post(`/api/v1/lending/requests/${copy.request.id}/approve`)
            expect(approved.ok(), await approved.text()).toBe(true)
            const lent = await lender.post(`/api/v1/lending/requests/${copy.request.id}/lent`)
            expect(lent.ok(), await lent.text()).toBe(true)

            const thread = await homeManagerApi.get(`/api/v1/lending/requests/${borrowing}/messages`)
            expect(thread.ok(), await thread.text()).toBe(true)
            const said = ((await thread.json()) as {message: {message: string}}[]).map(entry => entry.message.message)
            expect(said).toContain('Anfrage genehmigt')
            expect(said).toContain('Ausrüstung ausgeliehen')

            const pieces = await lender.get(`/api/v1/lending/requests/${copy.request.id}/return-check`)
            expect(pieces.ok(), await pieces.text()).toBe(true)
            const held = (await pieces.json()) as {itemId: number}[]
            const checked = await lender.post(`/api/v1/lending/requests/${copy.request.id}/return-check`, {
                data: {pieces: held.map(piece => ({itemId: piece.itemId, state: 'OK', comment: null}))},
            })
            expect(checked.ok(), await checked.text()).toBe(true)
            const detail = await lender.get(`/api/v1/lending/requests/${copy.request.id}`)
            expect((await detail.json()).request.request.status, 'the checked gear is back with the lending station').toBe('RETURNED')
        } finally {
            await lender.dispose()
        }
    })

    /**
     * A set of the lending station is borrowed whole. The catalog of the borrowing station shows it as a
     * tile of its own, the tile opens the product page with the set marked, and the set goes into the
     * request list as one line. Sending turns it into the lines of its parts, the kind counted once per
     * piece the set holds, and the set's name is the first message of the thread the two share. The
     * thread is read where the borrowing station fetches it, since the lending station cannot call back.
     */
    test('a station borrows a set of a partner on the other instance as its parts', async ({
        peerAdminApi,
        homeManagerApi,
        browser,
        request,
    }) => {
        const {lender} = await pairedLender(peerAdminApi, homeManagerApi)
        const page = await pageAsThrowaway(browser, request, [], await stationManagerOf(homeBaseUrl()))
        try {
            const shelf = unique('Setregal')
            const {setId, setName, kind, piece} = await offeredSet(lender, shelf)

            await page.goto(`/station/inventory/lending/catalog?q=${encodeURIComponent(shelf)}`)
            const tile = page.getByTestId('lending-product-tile').filter({hasText: setName})
            await expect(tile).toContainText(`Set aus ${shelf}`)
            await expect(tile).toContainText('1 Set frei')
            await tile.click()
            await page.waitForURL(new RegExp(`[?&]set=${setId}`))

            const row = page.getByTestId('lending-product-sets').getByTestId(`lending-set-${setId}`)
            await expect(row, 'the set the tile stands for is marked').toHaveAttribute('aria-current', 'true')
            await row.getByTestId('lending-cart-add').click()
            await expect(row.getByTestId('lending-row-in-cart')).toBeVisible()

            await page.goto('/station/inventory/lending/cart')
            const line = page.getByTestId('lending-cart-line').filter({hasText: setName})
            await expect(line.getByTestId('lending-cart-set-line')).toBeVisible()
            await page.getByTestId('lending-cart-from').fill(stationDay(new Date(Date.now() + 70 * 86_400_000)))
            await page.getByTestId('lending-cart-from').blur()
            const send = page.getByTestId('lending-cart-send')
            await expect(send).toBeEnabled()
            await send.click()
            await expect(page.getByTestId('lending-cart-outcome')
                .getByText(/Anfrage wurde gesendet|Anfragen wurden gesendet/)).toBeVisible()

            const listed = await lender.get('/api/v1/lending/requests')
            expect(listed.ok(), await listed.text()).toBe(true)
            const copies = (await listed.json()) as {request: {id: number}}[]
            const copy = must(copies[0], 'the lending station holds its copy of the request')

            const detail = await lender.get(`/api/v1/lending/requests/${copy.request.id}`)
            expect(detail.ok(), await detail.text()).toBe(true)
            const lines = ((await detail.json()).items as {item: {artId: number | null; itemId: number | null; quantity: number}}[])
                .map(entry => entry.item)
            expect(lines).toHaveLength(2)
            expect(lines.find(entry => entry.artId === kind)?.quantity, 'two benches for the one set').toBe(2)
            expect(lines.find(entry => entry.itemId === piece)?.quantity).toBe(1)

            const own = await homeManagerApi.get('/api/v1/lending/requests')
            expect(own.ok(), await own.text()).toBe(true)
            const borrowing = must(((await own.json()) as {request: {id: number}; itemSummary: string}[])
                .find(entry => entry.itemSummary.includes(shelf)), 'the borrowing station holds the request it sent')
            const thread = await homeManagerApi.get(`/api/v1/lending/requests/${borrowing.request.id}/messages`)
            expect(thread.ok(), await thread.text()).toBe(true)
            const said = ((await thread.json()) as {message: {message: string; isSystem: boolean}}[])
                .filter(entry => !entry.message.isSystem)
                .map(entry => entry.message.message)
            expect(said[0], 'the first message names the set').toMatch(new RegExp(`^1x ${setName}`))
        } finally {
            await page.context().close()
            await lender.dispose()
        }
    })

    /**
     * A partner on the other instance that refuses a request is shown with its reason, as one on this
     * instance would be, rather than as a partner that did not answer: here a line names a shelf with a
     * piece on it that is not shared, while another shelf is, so the partner lends at all. The refused
     * request leaves nothing behind at the asking station.
     */
    test('a partner on the other instance refuses a request with its reason', async ({
        peerAdminApi,
        homeManagerApi,
    }) => {
        const {lender, lendingStation} = await pairedLender(peerAdminApi, homeManagerApi)
        try {
            await offeredShelf(lender, unique('Leihregal'))
            const kept = await lender.post('/api/v1/inventories', {
                data: {name: unique('Eigenes Regal'), inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
            })
            expect(kept.ok(), await kept.text()).toBe(true)
            const keptId = (await kept.json()).id
            const piece = await lender.post(`/api/v1/inventories/${keptId}/items`, {
                data: {internalId: unique('ER'), name: 'Eigenes Stück'},
            })
            expect(piece.ok(), await piece.text()).toBe(true)

            const day = stationDay(new Date(Date.now() + 86_400_000))
            const asked = await homeManagerApi.post('/api/v1/lending/requests', {
                data: {owningStationId: lendingStation, dateFrom: day, dateTo: day, items: [{inventoryId: keptId, quantity: 1}]},
            })
            expect(asked.status(), await asked.text()).toBe(400)
            expect((await asked.json()).code, 'the lending station\'s own reason, not that it did not answer').toBe('X-036')
            const after = await homeManagerApi.get('/api/v1/lending/requests')
            expect(after.ok(), await after.text()).toBe(true)
            const toLender = ((await after.json()) as {request: {owningStationUid: string}}[])
                .filter(entry => entry.request.owningStationUid === lendingStation)
            expect(toLender, 'no copy of the refused request stays').toHaveLength(0)
        } finally {
            await lender.dispose()
        }
    })

    /**
     * The photo the lending station gives its shelf travels with the offer: the borrowing station
     * finds its key among what is offered and fetches it through its own instance, which keeps a copy.
     */
    test('the photo of a partner\'s gear reaches the lending list through this instance', async ({
        peerAdminApi,
        homeManagerApi,
    }) => {
        const {lender, lendingStation} = await pairedLender(peerAdminApi, homeManagerApi)
        try {
            const shelf = unique('Fotoregal')
            const inventoryId = await offeredShelf(lender, shelf)
            const photographed = await lender.put(`/api/v1/inventories/${inventoryId}/picture`, {
                multipart: {image: {name: 'regal.png', mimeType: 'image/png', buffer: ONE_PIXEL_PNG}},
            })
            expect(photographed.ok(), await photographed.text()).toBe(true)
            const {pictureKey} = await photographed.json()

            const browsed = await homeManagerApi.get('/api/v1/federated/lending/kinds')
            expect(browsed.ok(), await browsed.text()).toBe(true)
            const offers = (await browsed.json()).offers as {inventoryName: string; pictureKey: string | null}[]
            const offer = must(offers.find(entry => entry.inventoryName === shelf), 'the shelf is offered')
            expect(offer.pictureKey, 'the offer carries the photo of its shelf').toBe(pictureKey)

            for (let fetch = 0; fetch < 2; fetch++) {
                const photo = await homeManagerApi.get(
                    `/api/v1/federated/lending/pictures/${lendingStation}/${pictureKey}?size=64`)
                expect(photo.ok(), await photo.text()).toBe(true)
                expect(photo.headers()['content-type']).toMatch(/^image\//)
            }

            const hidden = await homeManagerApi.get(
                `/api/v1/federated/lending/pictures/${lendingStation}/${crypto.randomUUID()}`)
            expect(hidden.status(), 'a photo of gear not on offer is not served').toBe(404)
        } finally {
            await lender.dispose()
        }
    })
})

/**
 * A new station on the second instance that lends to the first instance's manager station, with the
 * request context of its manager. The caller disposes of the context.
 */
async function pairedLender(
    peerAdminApi: APIRequestContext,
    homeManagerApi: APIRequestContext,
): Promise<{lender: APIRequestContext; lendingStation: string}> {
    const manager = await stationManagerOf(peerBaseUrl())
    const created = await peerAdminApi.post('/api/v1/stations', {
        data: {name: unique('E2E-Leihwache'), managerEmail: manager.email},
    })
    expect(created.status()).toBe(201)
    const {id: lendingStation} = await created.json()

    const lender = await instanceRequestAs(peerBaseUrl(), {email: manager.email, stationId: lendingStation})
    await proveFreshly(lender)
    const invited = await lender.post('/api/v1/federation/invite')
    expect(invited.ok()).toBe(true)
    const {inviteCode} = await invited.json()

    await proveFreshly(homeManagerApi)
    const accepted = await homeManagerApi.post('/api/v1/federation/accept', {data: {inviteCode}})
    expect(accepted.status(), await accepted.text()).toBe(201)
    return {lender, lendingStation}
}

/** A shelf of the station with one piece on it, offered to every partner. */
async function offeredShelf(api: APIRequestContext, name: string): Promise<number> {
    const created = await api.post('/api/v1/inventories', {
        data: {name, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
    })
    expect(created.ok(), await created.text()).toBe(true)
    const inventoryId = (await created.json()).id

    const item = await api.post(`/api/v1/inventories/${inventoryId}/items`, {
        data: {internalId: `${name}-1`, name: `${name} Stück`},
    })
    expect(item.ok(), await item.text()).toBe(true)

    const offered = await api.put(`/api/v1/lending/shares/inventory/${inventoryId}`, {
        data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
    })
    expect(offered.ok(), await offered.text()).toBe(true)
    return inventoryId
}

/**
 * A drawer of different things of the station, offered to every partner, with three benches of one kind,
 * a lamp of none, and a set of two benches and the lamp.
 */
async function offeredSet(
    api: APIRequestContext,
    name: string,
): Promise<{setId: number; setName: string; kind: number; piece: number}> {
    const created = await api.post('/api/v1/inventories', {
        data: {name, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
    })
    expect(created.ok(), await created.text()).toBe(true)
    const inventoryId: number = (await created.json()).id

    const art = await api.post(`/api/v1/inventories/${inventoryId}/arts`, {data: {name: `${name} Bierbank`, note: ''}})
    expect(art.ok(), await art.text()).toBe(true)
    const kind: number = (await art.json()).id

    const benches: number[] = []
    for (const label of ['1', '2', '3']) {
        const bench = await api.post(`/api/v1/inventories/${inventoryId}/items`, {
            data: {internalId: `${name}-B${label}`, name: `${name} Bierbank ${label}`},
        })
        expect(bench.ok(), await bench.text()).toBe(true)
        benches.push((await bench.json()).id)
    }
    const kinded = await api.put(`/api/v1/inventories/${inventoryId}/item-arts`, {data: {artId: kind, itemIds: benches}})
    expect(kinded.ok(), await kinded.text()).toBe(true)

    const lamp = await api.post(`/api/v1/inventories/${inventoryId}/items`, {
        data: {internalId: `${name}-L`, name: `${name} Lampe`},
    })
    expect(lamp.ok(), await lamp.text()).toBe(true)
    const piece: number = (await lamp.json()).id

    const offered = await api.put(`/api/v1/lending/shares/inventory/${inventoryId}`, {
        data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
    })
    expect(offered.ok(), await offered.text()).toBe(true)

    const setName = `${name} Zeltpaket`
    const made = await api.post(`/api/v1/inventories/${inventoryId}/sets`, {
        data: {
            name: setName,
            description: '',
            position: 0,
            parts: [{artId: kind, itemId: null, quantity: 2}, {artId: null, itemId: piece, quantity: 1}],
        },
    })
    expect(made.status(), await made.text()).toBeLessThan(300)
    return {setId: (await made.json()).id, setName, kind, piece}
}

/** The smallest thing the media library accepts: one transparent pixel. */
const PIXEL = Buffer.from(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
    'base64',
)

/** A file in the station's own library, since a station made mid-story starts with none. */
async function uploadedFile(api: APIRequestContext): Promise<number> {
    const uploaded = await api.post('/api/v1/media/files', {
        multipart: {file: {name: 'laufzettel.png', mimeType: 'image/png', buffer: PIXEL}},
    })
    expect(uploaded.status(), await uploaded.text()).toBe(201)
    return (await uploaded.json()).id
}

/**
 * An event of the station that actually takes sign-ups, shared with every partner it has.
 *
 * <p>Separate from the helper below because that one makes an appointment nobody signs up for, which
 * is all an attachment needs. A visitor asking to come is refused by such an event exactly as a member
 * would be, so a story about registering has to make one that takes registrations.
 *
 * @param deadline when the list closes, or null for one that is still open
 */
async function sharedEventTakingRegistrations(api: APIRequestContext, deadline: Date | null): Promise<number> {
    const start = new Date(Date.now() + 86_400_000).toISOString()
    const created = await api.post('/api/v1/events', {
        data: {
            name: unique('Abend mit Anmeldung'),
            description: '',
            eventType: 'ONE_TIME',
            startTime: start,
            endTime: start,
            requiresRegistration: true,
            registrationDeadline: deadline
                ? {kind: 'FIXED', at: deadline.toISOString(), offsetMinutes: null, anchor: null}
                : {kind: 'NONE', at: null, offsetMinutes: null, anchor: null},
        },
    })
    expect(created.status(), await created.text()).toBe(201)
    const eventId = (await created.json()).id

    const shared = await api.put(`/api/v1/events/${eventId}/federation`, {
        data: {scope: 'ALL_PARTNERS', partnerIds: []},
    })
    expect(shared.ok(), await shared.text()).toBe(true)
    return eventId
}

/** An event of the station, shared with every partner it has. */
async function eventSharedWithEveryPartner(api: APIRequestContext): Promise<number> {
    const start = new Date(Date.now() + 86_400_000).toISOString()
    const created = await api.post('/api/v1/events', {
        data: {
            name: unique('Geteilter Abend'),
            description: '',
            eventType: 'ONE_TIME',
            startTime: start,
            endTime: start,
        },
    })
    expect(created.status(), await created.text()).toBe(201)
    const eventId = (await created.json()).id

    const shared = await api.put(`/api/v1/events/${eventId}/federation`, {
        data: {scope: 'ALL_PARTNERS', partnerIds: []},
    })
    expect(shared.ok(), await shared.text()).toBe(true)
    return eventId
}

async function attachedFile(
    api: APIRequestContext,
    eventId: number,
    fileId: number,
    label: string,
    internal: boolean,
): Promise<number> {
    const attached = await api.post(`/api/v1/events/${eventId}/attachments`, {data: {fileId, label, internal}})
    expect(attached.status(), await attached.text()).toBe(201)
    return (await attached.json()).id
}
