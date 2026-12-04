/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'
import {MovementFilterColumn, setMovementFilter} from './fixtures/movementFilter'
import {movementRow} from './fixtures/movementRow'
import {pickMemberByName} from './fixtures/memberMenu'
import {unique} from './fixtures/unique'
import type {Locator, Page} from '@playwright/test'
import {must} from './fixtures/must'
import {cast} from './fixtures/cast'
import {ownMember} from './fixtures/ownMember'
import {stationDay} from './fixtures/stationDay'

/**
 * A piece of the station's own gear that belongs to this story alone, and answers with its id and code.
 *
 * <p>It gets an inventory of its own as well, so nothing that reads a whole inventory, counts it or
 * walks its chains meets a piece another story is in the middle of moving.
 */
async function pieceOfItsOwn(
    page: Page,
    headers: Record<string, string>,
): Promise<{id: number, code: string, inventoryId: number}> {
    const code = unique('ZU')
    const inventory = await page.request.post('/api/v1/inventories', {
        headers,
        data: {name: `Zuweisung ${code}`, inventoryType: 'INTERNAL', hasSizes: false},
    })
    expect(inventory.ok(), `the station keeps an inventory for this story (${inventory.status()})`).toBeTruthy()
    const inventoryId: number = (await inventory.json()).id

    const piece = await page.request.post(`/api/v1/inventories/${inventoryId}/items`, {
        headers,
        data: {
            internalId: code,
            name: `Helm ${code}`,
            sizeId: null,
            metadata: null,
            ownerKind: 'STATION',
            ownerClusterId: null,
        },
    })
    expect(piece.ok(), `a piece of its own is recorded (${await piece.text()})`).toBeTruthy()
    return {id: (await piece.json()).id, code, inventoryId}
}

/**
 * A member of the story's own who holds the one piece the check asks of them, answering the member's id.
 *
 * <p>A quick check walks only what is required of a member, and a fresh installation requires nothing of
 * anybody. So the member is put in a group of the story's own that requires one piece of the story's own
 * inventory, and is handed that piece. Nothing the stories beside it read changes, and the quick check
 * opens on that piece whatever they have done to the seeded members.
 *
 * @param page  a page signed in as somebody who may enter members, manage groups and hand out equipment
 * @param label what the person is for, which goes into their name
 */
async function memberHoldingAPiece(page: Page, label: string): Promise<number> {
    const headers = await apiHeaders(page)
    const {memberId} = await ownMember(page, label)
    const piece = await pieceOfItsOwn(page, headers)

    const group = await page.request.post('/api/v1/groups', {headers, data: {name: unique(`Ausrüstung ${label}`)}})
    expect(group.ok(), `the story keeps a group of its own (${await group.text()})`).toBeTruthy()
    const groupId: number = (await group.json()).id

    const joined = await page.request.put(`/api/v1/groups/${groupId}/members`, {
        headers,
        data: {memberIds: [memberId], move: false},
    })
    expect(joined.ok(), `the story's member joins its group (${await joined.text()})`).toBeTruthy()

    const required = await page.request.post('/api/v1/inventory-requirements', {
        headers,
        data: {inventoryId: piece.inventoryId, userType: null, groupId, stationGroupId: null, quantity: 1},
    })
    expect(required.ok(), `the group requires one piece of the story's inventory (${await required.text()})`)
        .toBeTruthy()

    const handed = await page.request.put(`/api/v1/inventory-items/${piece.id}/assign`, {
        headers,
        data: {memberId, memberName: ''},
    })
    expect(handed.ok(), `the piece is handed to the story's member (${await handed.text()})`).toBeTruthy()
    return memberId
}

/** Which of the two modes the page is painted in right now. */
async function darkModeClass(page: Page): Promise<'dark' | 'light'> {
    const dark = await page.locator('html').evaluate(html => html.classList.contains('dark'))
    return dark ? 'dark' : 'light'
}

/**
 * Presses the theme toggle until the page is painted the way the story needs it.
 *
 * <p>The toggle walks the three settings in a circle and one of them follows the system, so which
 * press lands where depends on what the account was left on. Reading the result back is the only
 * way to know where the circle stands.
 */
async function switchThemeTo(page: Page, mode: 'dark' | 'light'): Promise<void> {
    const toggle = page.getByRole('button', {name: 'Farbmodus wechseln'})
    for (let press = 0; press < 4; press++) {
        if (await darkModeClass(page) === mode) return
        await toggle.click()
    }
    throw new Error(`The theme toggle never reached the ${mode} mode`)
}

/** The colour the browser paints an element's letters in. */
function lettersOf(element: Locator): Promise<string> {
    return element.evaluate(node => getComputedStyle(node).color)
}

/**
 * Every distinct colour the member names carrying no colour of their own are painted in, with the
 * two colours a page has for them named rather than spelled out, so a failure reads as the colour
 * that is wrong.
 *
 * <p>A name leads to what that person is holding, so an unpainted one is painted the way this theme
 * paints anything that leads somewhere. Names that are only text read in the page's own colour.
 *
 * <p>All of it is read in one go: the theme can be repainted between two separate readings, and a
 * name compared against the colour of the theme before shows nothing.
 */
function namesAgainstThePage(page: Page): Promise<string[]> {
    return page.evaluate(() => {
        const pageColour = getComputedStyle(document.body).color
        const probe = document.createElement('a')
        probe.href = '#'
        document.body.append(probe)
        const linkColour = getComputedStyle(probe).color
        probe.remove()

        const names = [...document.querySelectorAll<HTMLElement>('[data-testid="member-name"]')]
        const painted = names.filter(name => !name.style.color)
            .map(name => getComputedStyle(name).color)
        return [...new Set(painted)].map(colour => {
            if (colour === pageColour) return 'the page colour'
            return colour === linkColour ? 'the link colour' : colour
        })
    })
}

/** What each kind of movement is called on screen, which is what a tick is pressed by. */
const MOVEMENT_PURPOSE_LABELS: Record<string, string> = {
    ISSUE: 'Ausgabe',
    RETURN: 'Rückgabe',
    EXCHANGE: 'Tausch',
    REQUEST: 'Anfrage',
}

test.describe('Inventory', () => {
    test('the inventory list shows the inventories of the station', async ({managerPage: page}) => {
        await page.goto('/station/inventory')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByText('Inventar').first()).toBeVisible()
    })

    /** A member sees what they hold, and nothing about anyone else's equipment. */
    test('a member sees the equipment they hold', async ({memberPage: page}) => {
        await page.goto('/station/inventory/my')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /**
     * An inventory is a table of items, and finding one in it is what the table is for. The story
     * narrows the table by typing and expects fewer rows than it started with.
     */
    test('the items of an inventory can be narrowed down', async ({managerPage: page}) => {
        await page.goto('/station/inventory/manage')
        await page.getByTestId('inventory-card').first().click()
        await page.waitForURL(/\/station\/inventory\/detail\/\d+/)

        const rows = page.getByRole('row')
        await expect(rows.first()).toBeVisible()
        const before = await rows.count()

        await page.getByPlaceholder('Gegenstände durchsuchen...').fill('zzz-kein-treffer')

        await expect(async () => {
            expect(await rows.count()).toBeLessThan(before)
        }).toPass()
    })

    test('the storage containers are reachable', async ({managerPage: page}) => {
        await page.goto('/station/inventory/storage')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByRole('button', {name: 'Neuer Behälter'})).toBeVisible()
    })

    /**
     * Equipment meeting a person is the point of the whole feature. Both halves are searchable
     * pickers rather than raw scanners, so the story types what a scanner would send: the member's
     * name and the item's code.
     *
     * <p>The piece is the story's own. Taking a seeded one by the prefix of its code meant two
     * stories could pick the same piece, and the one that lost found it free again when it came
     * back to hand it in: the same button then reads as assigning rather than taking back, so the
     * story pressed it and waited for a word that was never going to appear.
     *
     * <p>The picker's options are buttons, which distinguishes them from the text the search leaves in
     * the field. The counter is reopened before handing back, since the picker believes the piece is
     * free until the page asks again.
     */
    test('an item is assigned to a member and handed back', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const {code} = await pieceOfItsOwn(page, headers)
        const member = (await cast()).member
        const name = `${member.firstName} ${member.lastName}`

        await page.goto('/station/inventory/assign')

        await pickMemberByName(page, name)

        const picker = page.getByPlaceholder('Item suchen oder Code scannen…')
        await picker.fill(code)

        const option = page.getByRole('button').filter({hasText: code}).first()
        await expect(option).toBeVisible()
        await option.click()

        await expect(page.getByText(/zugewiesen/).first()).toBeVisible()

        await page.reload()
        await pickMemberByName(page, name)

        await page.getByPlaceholder('Item suchen oder Code scannen…').fill(code)
        const handBack = page.getByRole('button').filter({hasText: code}).first()
        await expect(handBack).toBeVisible()
        await handBack.click()

        await expect(page.getByText(/zurückgenommen/).first()).toBeVisible()
    })

    /**
     * Somebody written down while the counter stands open is handed their gear at the same counter,
     * without the page being reloaded first.
     *
     * <p>The menu asks the server as it is typed in, so it offers people the page's own list, loaded
     * when it opened, does not hold. The screen asks about that one person rather than loading every
     * member again, which is what the story presses on: the piece is scanned straight away.
     */
    test('a member entered while the counter is open can be given gear at once', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const {code} = await pieceOfItsOwn(page, headers)
        const surname = unique('Spaet')

        await page.goto('/station/inventory/assign')
        await expect(page.getByRole('heading', {name: 'Mitglied'})).toBeVisible()

        const invited = await page.request.post('/api/v1/members/invite', {
            headers,
            data: {
                firstName: 'Nachzuegler',
                lastName: surname,
                email: `${surname.toLowerCase()}@example.test`,
                sendSetupMail: false,
            },
        })
        expect(invited.ok(), `the station writes somebody down (${invited.status()})`).toBeTruthy()

        await pickMemberByName(page, `Nachzuegler ${surname}`)

        const picker = page.getByPlaceholder('Item suchen oder Code scannen…')
        await expect(picker, 'the gear can be scanned for somebody entered a moment ago').toBeEnabled()
        await picker.fill(code)
        await page.getByRole('button').filter({hasText: code}).first().click()

        await expect(page.getByText(/zugewiesen/).first()).toBeVisible()
    })

    /**
     * A member's gear is opened by its address and handed out on the spot.
     *
     * <p>The address names the inventory tab, so the page opens there rather than on the profile, and
     * the scanner on that tab hands the piece over without a modal in between: typed and confirmed
     * with Enter, the way a hand scanner sends it. The tab plans a hand-out by default, so the story
     * chooses handing it over now.
     */
    test('a member page opened at its inventory hands out a scanned piece', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const {code} = await pieceOfItsOwn(page, headers)
        const {memberId} = await ownMember(page, 'Scan')

        await page.goto(`/station/members/detail/${memberId}#Inventory`)

        await expect(page.getByRole('tab', {name: 'Inventar'})).toHaveAttribute('aria-selected', 'true')
        await page.getByTestId('hand-out-now').check()
        const scanner = page.getByPlaceholder('Code eingeben oder scannen…')
        await scanner.fill(code)
        await scanner.press('Enter')

        await expect(page.getByTestId('inventory-item-card').filter({hasText: code})).toBeVisible()
    })

    /** The one member a screen asks about by their UUID, and the answer for anybody else. */
    test('a member is answered for by their own identifier, and a stranger is not', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)

        const listed = await page.request.get('/api/v1/station-members', {headers})
        expect(listed.ok(), `the members were readable (${listed.status()})`).toBeTruthy()
        const anybody = (await listed.json())[0]
        const uid = anybody.identity.memberUid

        const found = await page.request.get(`/api/v1/station-members/by-uid/${uid}`, {headers})
        expect(found.ok(), `a member of this station is answered for (${found.status()})`).toBeTruthy()
        expect((await found.json()).id, 'and it is the one that was asked about').toBe(anybody.id)

        const stranger = await page.request.get(
            '/api/v1/station-members/by-uid/00000000-0000-4000-8000-000000000000', {headers})
        expect(stranger.status(), 'nobody of that name is at this station').toBe(404)
    })

    /** Assigning starts by naming a person or scanning a code, and offers both. */
    test('the assignment page asks who is receiving something', async ({managerPage: page}) => {
        await page.goto('/station/inventory/assign')

        await expect(page.getByRole('heading', {name: 'Mitglied'})).toBeVisible()
        await expect(page.getByRole('heading', {name: 'Scannen'})).toBeVisible()
    })

    test('the equipment checks are reachable', async ({managerPage: page}) => {
        await page.goto('/station/inventory/checks')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /** Borrowing is open to members; approving it is not. */
    test('a member reaches the equipment they may borrow', async ({memberPage: page}) => {
        await page.goto('/station/inventory/lending/catalog')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })

    /**
     * An inventory is worth nothing empty, so adding to it is the first thing anybody does. The
     * story gives the item a readable identifier of its own and looks for it in the table after a
     * reload, since a row that vanishes on one was never stored.
     *
     * <p>The inventory is the story's own and internal, since one of borrowed things offers no way to
     * add. The button is matched as a whole word, because adding a size carries the same verb.
     */
    test('an item is added to an inventory', async ({managerPage: page}) => {
        const identifier = `E2E-${Date.now()}`
        const inventory = `Inventar-${Date.now()}`

        await page.goto('/station/inventory/manage')
        await page.getByRole('button', {name: 'Inventar erstellen'}).click()
        await page.getByPlaceholder('z.B. Schutzkleidung').fill(inventory)
        await page.getByRole('button', {name: 'Speichern'}).click()

        await expect(page.getByText(inventory).first()).toBeVisible()
        await page.getByText(inventory).first().click()
        await page.waitForURL(/\/station\/inventory\/(detail|edit)\/(\d+)/)

        await page.getByRole('button', {name: /^(Gegenstand hinzufügen|Hinzufügen)$/}).first().click()

        await page.getByPlaceholder('z.B. HLM-001').fill(identifier)
        await page.getByPlaceholder('z.B. Helm').fill('Storygegenstand')
        await page.getByRole('button', {name: 'Speichern'}).click()

        await expect(page.getByText(identifier).first()).toBeVisible()

        await page.reload()
        await expect(page.getByText(identifier).first()).toBeVisible()
    })

    /**
     * What a member type is expected to hold is configured once and then read by everyone of that
     * type. The story adds a requirement and finds it again after a reload.
     */
    test('a requirement is configured for a member type', async ({managerPage: page}) => {
        await page.goto('/station/inventory/requirements')

        await page.getByRole('button', {name: 'Anforderung hinzufügen'}).click()

        await page.locator('select:has(option:text-is("Benutzertyp auswählen"))').selectOption({index: 1})

        const inventory = page.getByTestId('requirement-inventory')
        await inventory.getByRole('searchbox').click()
        await inventory.getByRole('option').first().click()

        await page.getByRole('button', {name: 'Speichern'}).click()

        const cards = page.locator('main').getByRole('button', {name: 'Hinzufügen'})
        await expect(cards.first()).toBeVisible()

        await page.reload()
        await expect(cards.first()).toBeVisible()
    })

    /**
     * Borrowing runs between two stations: one offers what it can spare and the other asks for it.
     * The story asks as one station and approves as the other, which is the only way to see that a
     * request reaches anybody - a request nobody can act on is a request that failed quietly.
     *
     * <p>The gear goes through the catalog: a product's page puts it in the request list, and the list sends it
     * once it has a first day and the partner has found every line free. The created request is
     * reached through the link the cart shows. The day lies past every request and block the demo
     * seeds, since the cart sends only what is free on it.
     */
    test('equipment is asked for from a partner station', async ({managerPage: page}) => {
        await page.goto('/station/inventory/lending/catalog')

        const tile = page.getByTestId('lending-product-tile').first()
        await expect(tile, 'a partner station offers something to ask for').toBeVisible()
        await tile.click()
        await page.waitForURL(/\/station\/inventory\/lending\/product\//)

        const add = page.getByRole('button', {name: /in die Anfrageliste/i}).and(page.locator(':enabled')).first()
        await add.click()
        await expect(page.getByText(/in der Anfrageliste/i).first()).toBeVisible()

        await page.goto('/station/inventory/lending/cart')
        await expect(page.getByTestId('lending-cart-line').first()).toBeVisible()
        const free = stationDay(new Date(Date.now() + 60 * 86_400_000))
        await page.getByTestId('lending-cart-from').fill(free)
        await page.getByTestId('lending-cart-from').blur()

        const send = page.getByTestId('lending-cart-send')
        await expect(send).toBeEnabled()
        await send.click()

        const outcome = page.getByTestId('lending-cart-outcome')
        await expect(outcome.getByText(/Anfrage wurde gesendet|Anfragen wurden gesendet/)).toBeVisible()
        await outcome.getByRole('link').first().click()
        await page.waitForURL(/\/station\/inventory\/lending\/request\/\d+/)
        await expect(page.getByText('Angefragt').first()).toBeVisible()
    })

    /**
     * The other end of a borrowing: somebody has to say yes. The story takes a request waiting on the
     * overview and approves it right there, then opens it and finds it approved.
     */
    test('an incoming request for equipment is approved', async ({managerPage: page}) => {
        await page.goto('/station/inventory/lending')

        const waiting = page.getByTestId('lending-overview-lend').getByTestId('lending-overview-row').first()
        await expect(waiting).toBeVisible()
        const address = must(await waiting.getByRole('link').getAttribute('href'), 'the waiting request links to itself')
        await waiting.getByRole('button', {name: 'Genehmigen'}).click()
        await expect(page.getByTestId('lending-overview-lend').locator(`a[href="${address}"]`)
            .locator('xpath=ancestor::li').getByRole('button', {name: 'Genehmigen'})).toHaveCount(0)

        await page.goto(address)
        await expect(page.getByText('Genehmigt').first()).toBeVisible()
    })

    /**
     * A check goes through what somebody is supposed to hold and records what was there. The story
     * runs one to its end: confirming everything and closing it, which is the point at which the
     * result is written down rather than merely looked at.
     *
     * <p>Confirming all covers what the member holds; each slot they should hold and do not is its own
     * toggle, answered once by index since its wording never changes. Closing moves on to the next
     * person, so the result is read where it is kept.
     */
    test('the equipment of a member is checked and the result recorded', async ({managerPage: page}) => {
        await page.goto('/station/inventory/checks/member')

        await page.getByRole('button', {name: 'Prüfung starten'}).first().click()
        await page.waitForURL(/\/station\/inventory\/checks\/(\d+)/)
        const member = page.url().match(/checks\/(\d+)/)?.[1]

        await page.getByRole('button', {name: 'Alle bestätigen'}).click()

        const missing = page.getByRole('button', {name: 'Nicht im Besitz'})
        const slots = await missing.count()
        for (let index = 0; index < slots; index += 1) {
            await missing.nth(index).click()
        }

        const finish = page.getByRole('button', {name: 'Prüfung abschließen'})
        await expect(finish).toBeEnabled()
        await finish.click()

        await page.goto(`/station/inventory/checks/${member}/result`)
        await expect(page.getByText('Vorhanden').first()).toBeVisible()
    })

    /**
     * A note written while walking a check is kept with the piece it is about.
     *
     * <p>The walk shows one piece at a time and used to take a decision and nothing else, so whoever
     * had something to say about a piece had to remember it until the long list. The story writes the
     * note where it is now asked for and reads it back off the finished check, because a note that is
     * typed and not kept is worse than no field at all.
     *
     * <p>It checks a member of its own who holds a piece of their own ({@link memberHoldingAPiece}): the
     * note field stands beside a piece in hand, and a seeded member holds whatever the stories beside
     * it left them. It walks to the end, because only a closed check writes anything down.
     */
    test('a note written during the quick check is kept', async ({managerPage: page}) => {
        const note = `Saum offen ${test.info().workerIndex}-${Date.now()}`
        const member = await memberHoldingAPiece(page, 'Notiz')

        await page.goto(`/station/inventory/checks/${member}`)

        await page.getByRole('button', {name: 'Schnellprüfung'}).click()

        const noteField = page.getByTestId('rapid-note')
        await expect(noteField).toBeVisible({timeout: 15000})
        await noteField.fill(note)

        const present = page.getByRole('button', {name: 'Vorhanden'})
        const neverHeld = page.getByRole('button', {name: 'Nicht im Besitz'})
        const done = page.getByRole('button', {name: 'Zurück zur Übersicht'})
        for (let step = 0; step < 50; step += 1) {
            await expect(present.or(neverHeld).or(done).first()).toBeVisible({timeout: 15000})
            if (await done.isVisible()) break
            if (await present.isVisible()) await present.click()
            else await neverHeld.click()
        }
        await expect(done, 'the walk reaches its end').toBeVisible({timeout: 15000})

        const finish = page.getByRole('button', {name: 'Prüfung abschließen'})
        await expect(finish).toBeEnabled()
        await finish.click()

        await page.goto(`/station/inventory/checks/${member}/result`)
        await expect(page.getByText(note)).toBeVisible({timeout: 15000})
    })

    /**
     * A walk goes forwards one piece at a time, and a wrong tap used to stand until the whole check
     * was closed and reopened from the list behind it. The step back is proved by the count of what
     * is left: deciding takes one off it, and going back puts it on again, which can only happen if
     * the decision was taken off the piece as well.
     */
    test('a decision made during the quick check is taken back', async ({managerPage: page}) => {
        await page.goto('/station/inventory/checks/member')

        const starts = page.getByRole('button', {name: 'Prüfung starten'})
        await expect(starts.first()).toBeVisible({timeout: 15000})
        await starts.first().click()
        await page.waitForURL(/\/station\/inventory\/checks\/(\d+)/)

        await page.getByRole('button', {name: 'Schnellprüfung'}).click()

        const remaining = async () => {
            const text = await page.getByText(/Gegenstände verbleibend/).first().textContent()
            return Number(text?.match(/(\d+)/)?.[1] ?? 0)
        }
        const present = page.getByRole('button', {name: 'Vorhanden'})
        const neverHeld = page.getByRole('button', {name: 'Nicht im Besitz'})
        await expect(present.or(neverHeld).first()).toBeVisible({timeout: 15000})

        const before = await remaining()
        if (await present.isVisible()) await present.click()
        else await neverHeld.click()
        await expect.poll(remaining, {timeout: 15000}).toBe(before - 1)

        await page.getByTestId('rapid-back').click()
        await expect.poll(remaining, {timeout: 15000}).toBe(before)
    })

    /**
     * A swap whose replacement is not on the shelf waits for an order. The station orders it from the
     * step that would otherwise pick a piece, the swap then waits and offers no piece to pick, and once
     * the order is marked delivered the new piece is the swap's replacement and the swap walks on.
     *
     * <p>The swap runs on an inventory of the story's own whose one piece is the member's, so nothing
     * on the shelf fits and the step offers the order.
     */
    test('a swap with nothing fitting on the shelf waits for an order and walks on once it arrives',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const piece = await pieceOfItsOwn(page, headers)
            const {memberId} = await ownMember(page, 'Bestellung')
            const handed = await page.request.put(`/api/v1/inventory-items/${piece.id}/assign`, {
                headers,
                data: {memberId, memberName: ''},
            })
            expect(handed.ok(), `the piece is the member's (${await handed.text()})`).toBeTruthy()

            const raised = await page.request.post('/api/v1/movements', {
                headers,
                data: {
                    purpose: 'EXCHANGE',
                    memberId,
                    outgoingItemId: piece.id,
                    inventoryId: piece.inventoryId,
                    reason: 'Zu klein',
                },
            })
            expect(raised.ok(), `the swap is raised (${await raised.text()})`).toBeTruthy()
            const swapId: number = (await raised.json()).movement.id

            const standing = async () => {
                const detail = await page.request.get(`/api/v1/movements/${swapId}`, {headers}).then(r => r.json())
                return {
                    movement: detail.movement as {incomingItemId: number | null, orderId: number | null, state: string},
                    step: detail.steps.find((step: {current: boolean}) => step.current) as
                        {id: number, picksItem: boolean, subject: string} | undefined,
                }
            }
            for (let walked = 0; walked < 6; walked++) {
                const {step} = await standing()
                if (!step || (step.picksItem && step.subject === 'INCOMING')) break
                const answered = await page.request.post(`/api/v1/movements/${swapId}/acknowledge`, {
                    headers,
                    data: {stepId: step.id, note: '', pickedItemId: null},
                })
                expect(answered.ok(), `the swap walks to its replacement (${await answered.text()})`).toBeTruthy()
            }
            const reached = (await standing()).step
            expect(reached?.picksItem && reached.subject === 'INCOMING',
                'the swap stands on the step that names its replacement').toBeTruthy()

            await page.goto(`/station/inventory/movement/${swapId}`)
            await expect(page.getByTestId('app-shell')).toBeVisible()
            await page.getByTestId('swap-order-place').click()

            await expect(page.getByTestId('swap-order-waiting'), 'the swap waits for its order').toBeVisible()
            await expect(page.getByPlaceholder('Teil auswählen'), 'and offers no piece to pick meanwhile').toHaveCount(0)
            const orderId = must((await standing()).movement.orderId, 'the order the swap waits for')

            await page.goto('/station/inventory/procurement')
            const entry = page.getByTestId('procurement-entry').filter({has: page.getByTestId('procurement-for-swap')})
                .filter({hasText: `Zuweisung ${piece.code}`})
            await expect(entry, 'the order leads to the swap').toBeVisible()
            await entry.getByTestId('procurement-fulfill').click()

            await expect.poll(async () => (await standing()).movement.incomingItemId, {timeout: 15000})
                .not.toBeNull()
            const after = await standing()
            expect(after.movement.orderId, `order ${orderId} no longer holds the swap`).toBeNull()
            expect(after.movement.incomingItemId, 'the replacement is the delivered piece').not.toBe(piece.id)
            expect(after.movement.state, 'the swap goes on').toBe('OPEN')
            expect(after.step?.picksItem && after.step.subject === 'INCOMING', 'the swap walked on').toBeFalsy()
            const orders = await page.request.get('/api/v1/procurement', {headers}).then(r => r.json())
            expect(orders.find((entry: {id: number}) => entry.id === orderId)?.fulfilledAt, 'the order is delivered')
                .toBeTruthy()

            await page.reload()
            const fulfilled = page.getByTestId('procurement-done').getByTestId('procurement-entry')
                .filter({hasText: `Zuweisung ${piece.code}`})
            await expect(page.getByTestId('procurement-done'), 'fulfilled orders start folded')
                .not.toHaveAttribute('open')
            await expect(fulfilled, 'the delivered order is among them').toHaveCount(1)
            await expect(fulfilled, 'and folded away below the open ones').toBeHidden()
            await page.getByTestId('procurement-done').locator('summary').click()
            await expect(fulfilled).toBeVisible()
            await expect(page.getByTestId('procurement-open').getByText(`Zuweisung ${piece.code}`)).toHaveCount(0)
        })

    /**
     * Procurement is the list of what the station is short of. It is read rather than filled in:
     * what stands in it follows from the requirements and the stock.
     */
    test('procurement lists what the station is short of', async ({managerPage: page}) => {
        await page.goto('/station/inventory/procurement')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        expect(page.url()).toContain('/station/inventory/procurement')
    })

    /**
     * A request to an association that does not answer in Ember is noted down as an order of its piece.
     * Whose piece it is follows the inventory: an external one holds only the association's, so the order
     * needs no owner and still reads as asked of the association.
     */
    test('an order of the association\'s piece reads as asked of the association', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const name = unique('Vom Träger')
        const created = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name, inventoryType: 'EXTERNAL', homogeneous: true, hasSizes: false},
        })
        expect(created.ok(), await created.text()).toBeTruthy()
        const inventoryId = (await created.json()).id as number
        try {
            const note = unique('Beim Träger angefragt')
            const ordered = await page.request.post('/api/v1/procurement', {
                headers,
                data: {inventoryId, notes: note},
            })
            expect(ordered.ok(), await ordered.text()).toBeTruthy()
            expect((await ordered.json()).owner, 'an external inventory holds the association\'s piece').toBe('CLUSTER')

            await page.goto('/station/inventory/procurement')
            const entry = page.getByTestId('procurement-entry').filter({hasText: note})
            await expect(entry.getByTestId('procurement-from-association')).toBeVisible()
        } finally {
            await page.request.delete(`/api/v1/inventories/${inventoryId}`, {headers})
        }
    })

    /**
     * A container is where an item lives when nobody is carrying it. The story creates one and
     * finds it in the tree afterwards, which is where anybody looking for it would look.
     */
    test('a storage container is created and listed', async ({managerPage: page}) => {
        const container = `Behälter-${Date.now()}`

        await page.goto('/station/inventory/storage')
        await page.getByRole('button', {name: 'Neuer Behälter'}).click()

        await page.getByLabel('Name').fill(container)
        await page.getByRole('button', {name: 'Erstellen'}).click()

        await expect(page.getByText(container).first()).toBeVisible()

        await page.reload()
        await expect(page.getByText(container).first()).toBeVisible()
    })

    /**
     * A check that finds something raises the exchange there and then.
     *
     * Whoever walks a check has the member in front of them and the piece in their hands. Sending them
     * to another screen to type in what they are looking at is how a finding ends up recorded nowhere.
     *
     * One button opens it and the window asks why, so the reason a station gives is not limited to the
     * ones somebody thought of: the two common ones are offered, and anything else is written out. The
     * window opens on a reason already chosen, because a check that has to be filled in before it can
     * be saved is a check nobody raises.
     *
     * The walk steps past whatever already has something running on it. A piece can only be on one
     * movement at a time, so those pieces are offered no swap at all, and the story goes on until it
     * reaches one that can have one.
     */
    test('a check raises an exchange for a piece that does not fit', async ({managerPage: page}) => {
        await page.goto('/station/inventory/checks/member')
        await page.getByRole('button', {name: 'Prüfung starten'}).first().click()
        await page.waitForURL(/\/station\/inventory\/checks\/(\d+)/)

        await page.getByRole('button', {name: 'Schnellprüfung'}).click()

        const exchange = page.getByTestId('rapid-exchange')
        const skip = page.getByTestId('rapid-skip')
        await expect(skip).toBeVisible({timeout: 15000})
        for (let walked = 0; walked < 12 && !(await exchange.isVisible()); walked++) await skip.click()
        await expect(exchange, 'the walk reaches a piece nothing is running on').toBeVisible({timeout: 15000})
        await exchange.click()

        const confirm = page.getByTestId('rapid-exchange-confirm')
        await expect(confirm, 'whether the piece was handed over is still unanswered').toBeDisabled()

        await page.getByTestId('rapid-exchange-reason-other').click()
        await page.getByTestId('rapid-exchange-note').fill('Reißverschluss fehlt')
        await expect(confirm, 'a reason alone does not answer the question').toBeDisabled()

        await page.getByTestId('rapid-exchange-kept').click()
        await expect(confirm, 'reason and answer together stand').toBeEnabled()

        await page.getByTestId('rapid-exchange-reason-broken').click()
        await confirm.click()

        await expect(confirm).toBeHidden({timeout: 15000})

        const raised = await page.request.get('/api/v1/movements', {headers: await apiHeaders(page)})
            .then(r => r.json())
        expect(raised.some((row: {purpose: string}) => row.purpose === 'EXCHANGE'),
            'the swap is in the station\'s queue').toBeTruthy()
    })

    /**
     * A correction is not a movement. The member is already holding the piece named in the window,
     * and pressing save only makes the record show that.
     */
    test('a check corrects which piece a member is holding', async ({managerPage: page}) => {
        await page.goto('/station/inventory/checks/member')
        await page.getByRole('button', {name: 'Prüfung starten'}).first().click()
        await page.waitForURL(/\/station\/inventory\/checks\/(\d+)/)

        const correct = page.locator('[data-testid^="correct-item-"]').first()
        await expect(correct).toBeVisible({timeout: 15000})
        const replaced = (await correct.getAttribute('data-testid')) ?? ''
        await correct.click()

        await expect(page.getByTestId('correct-old-piece'), 'the window says where the old piece goes')
            .not.toBeEmpty()

        const source = page.getByTestId('correct-source')
        if (await source.count() > 0) await source.selectOption('NEW')
        const size = page.getByTestId('correct-size')
        if (await size.count() > 0) await size.selectOption({index: 1})

        const stamp = Date.now()
        await page.getByTestId('correct-number').fill(`K-${stamp}`)
        await page.getByTestId('correct-confirm').click()

        await expect(page.getByTestId('correct-confirm')).toBeHidden({timeout: 15000})
        await expect(page.getByText(`K-${stamp}`), 'the member now holds what they really have').toBeVisible()
        await expect(page.getByTestId(replaced), 'and no longer what they never had').toBeHidden()
    })

    /**
     * An inventory the station already owns is written down from the member list rather than one
     * window at a time: a row per member, a size for all of them, one save.
     */
    test('a whole inventory is written down and handed out in one pass', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const stamp = Date.now()
        const made = await page.request.post('/api/v1/inventories',
            {headers, data: {name: `Aufnahme ${stamp}`, inventoryType: 'INTERNAL', hasSizes: true}})
        const inventoryId = (await made.json()).id
        await page.request.post(`/api/v1/inventories/${inventoryId}/sizes`, {headers, data: {label: 'M', position: 0}})

        await page.goto(`/station/inventory/intake/${inventoryId}`)
        await page.getByTestId('intake-load').click()

        const rows = page.getByTestId('intake-row')
        await expect(rows.first()).toBeVisible()

        await page.getByTestId('intake-bulk-size').selectOption({index: 1})
        await page.getByTestId('intake-apply-size').click()
        await page.getByTestId('intake-number-0').fill(`A-${stamp}`)
        await page.getByTestId('intake-save').click()

        await page.waitForURL(new RegExp(`/station/inventory/detail/${inventoryId}(\\?[^#]*)?$`))

        const written = await page.request.get(`/api/v1/inventories/${inventoryId}/items`, {headers})
            .then(r => r.json())
        expect(written.length, 'every line of the table became a piece').toBeGreaterThan(1)
        expect(written.filter((item: {assignedTo?: number}) => item.assignedTo).length,
            'and each piece is in the hands of the member on its line').toBe(written.length)
        expect(written.some((item: {internalId?: string}) => item.internalId === `A-${stamp}`)).toBeTruthy()
    })

    /**
     * An inventory that keeps no sizes and no fields of its own, holding gear nobody ever wrote a
     * number on. There is nothing to fill in, so the line has to be asked for outright.
     */
    test('a piece with nothing to write down is taken into stock all the same', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const stamp = Date.now()
        const made = await page.request.post('/api/v1/inventories',
            {headers, data: {name: `Ohne Angaben ${stamp}`, inventoryType: 'INTERNAL', hasSizes: false}})
        const inventoryId = (await made.json()).id

        await page.goto(`/station/inventory/intake/${inventoryId}`)
        await page.getByTestId('intake-load').click()
        await expect(page.getByTestId('intake-row').first()).toBeVisible()

        await expect(page.getByTestId('intake-save'), 'an untouched table writes nothing').toBeDisabled()
        await page.getByTestId('intake-asked-0').check()
        await page.getByTestId('intake-save').click()

        await page.waitForURL(new RegExp(`/station/inventory/detail/${inventoryId}(\\?[^#]*)?$`))

        const written = await page.request.get(`/api/v1/inventories/${inventoryId}/items`, {headers})
            .then(r => r.json())
        expect(written.length, 'the ticked line became a piece').toBe(1)
        expect(written[0].internalId ?? null, 'with no number on it').toBeNull()
        expect(written[0].assignedTo, 'in the hands of the member on its line').toBeTruthy()
    })

    /**
     * An inventory defines whether it holds one thing in many copies or a drawer of different things,
     * and the three features that only mean something for the first stop offering themselves for
     * the second. The story marks a drawer, then goes to the screen that writes requirements and
     * expects it not to be on offer there.
     */
    test('a drawer of different things is not offered where one thing is meant', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const stamp = Date.now()
        const drawer = `Gemeindekiste ${stamp}`
        await page.request.post('/api/v1/inventories', {
            headers,
            data: {name: drawer, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
        })

        await page.goto('/station/inventory/requirements')
        await page.getByTestId('requirement-add').click()

        const picker = page.getByTestId('requirement-inventory')
        await expect(picker).toBeVisible()
        await expect(picker.getByRole('option'), 'the picker offers inventories at all').not.toHaveCount(1)
        await expect(picker.getByRole('option', {name: drawer})).toHaveCount(0)

        const listed = await page.request.get('/api/v1/inventories', {headers}).then(r => r.json())
        expect(listed.some((inv: {name?: string}) => inv.name === drawer), 'the drawer exists; this screen does not offer it')
            .toBeTruthy()
    })

    /**
     * Splitting an inventory is a move rather than a delete and a rewrite, which is what keeps the
     * pieces the pieces they were. The story moves one and expects it in the other inventory with
     * the identifier it started with.
     */
    test('a piece moves to another inventory and stays the piece it was', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const stamp = Date.now()
        const from = await page.request.post('/api/v1/inventories',
            {headers, data: {name: `Bundhose leicht ${stamp}`, inventoryType: 'INTERNAL', hasSizes: false}})
            .then(r => r.json())
        const to = await page.request.post('/api/v1/inventories',
            {headers, data: {name: `Bundhose schwer ${stamp}`, inventoryType: 'INTERNAL', hasSizes: false}})
            .then(r => r.json())
        const code = `BH-${stamp}`
        const made = await page.request.post(`/api/v1/inventories/${from.id}/items`, {
            headers,
            data: {internalId: code, name: 'Bundhose', sizeId: null, metadata: null,
                ownerKind: 'STATION', ownerClusterId: null},
        })
        expect(made.ok(), `a piece is recorded (${await made.text()})`).toBeTruthy()
        const item = await made.json()

        await page.goto(`/station/inventory/move/${from.id}`)
        await page.getByTestId('move-target').selectOption({label: `Bundhose schwer ${stamp}`})
        await page.getByTestId('move-select-all').check()
        await page.getByTestId('move-submit').click()

        await expect(page.getByTestId('move-done')).toBeVisible()

        const moved = await page.request.get(`/api/v1/inventories/${to.id}/items`, {headers})
            .then(r => r.json())
        expect(moved.length, 'the piece arrived').toBe(1)
        expect(moved[0].id, 'as the same row it always was').toBe(item.id)
        expect(moved[0].internalId, 'with the number it started with').toBe(code)
    })

    /**
     * Tidying a drawer up into kinds. The point of the story is the rename: setting a kind leaves
     * the name alone, and the name is what every list and both exports read, so a typo would go on
     * reading as a typo under a heading that reads otherwise. Merging therefore rewrites it.
     */
    test('two spellings of one thing become one kind, and the typo is written out', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const stamp = Date.now()
        const drawer = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name: `Funkgeräte ${stamp}`, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: false},
        }).then(r => r.json())

        const right = 'Funkgerät orange'
        const typo = 'Funkgerät organge'
        for (const name of [right, right, typo]) {
            const made = await page.request.post(`/api/v1/inventories/${drawer.id}/items`, {
                headers,
                data: {internalId: null, name, sizeId: null, artId: null, metadata: null,
                    ownerKind: 'STATION', ownerClusterId: null},
            })
            expect(made.ok(), `a piece is recorded (${await made.text()})`).toBeTruthy()
        }

        await page.goto(`/station/inventory/tidy/${drawer.id}`)
        await expect(page.getByTestId('tidy-names')).toBeVisible()

        await page.getByTestId(`tidy-name-${right}`).check()
        await page.getByTestId(`tidy-name-${typo}`).check()
        await page.getByTestId('tidy-art-name').fill(right)
        await page.getByTestId('tidy-merge').click()

        await expect(page.getByTestId('tidy-done')).toBeVisible()

        const arts = await page.request.get(`/api/v1/inventories/${drawer.id}/arts`, {headers})
            .then(r => r.json())
        expect(arts.length, 'one kind was written down, and only one').toBe(1)
        expect(arts[0].name).toBe(right)

        const pieces = await page.request.get(`/api/v1/inventories/${drawer.id}/items`, {headers})
            .then(r => r.json())
        expect(pieces.every((p: {artId?: number}) => p.artId === arts[0].id),
            'every piece is of that kind').toBeTruthy()
        expect(pieces.some((p: {name?: string}) => p.name === typo),
            'and the misspelling is gone from the names as well').toBeFalsy()
    })

    /**
     * A word put on a piece finds that piece again, whatever inventory it is filed under and
     * however the word is typed the second time. The word is written into the picker rather than
     * created beforehand, because making one up on the spot is the ordinary way a word comes to
     * exist.
     */
    test('a word is put on a piece and finds it again', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const stamp = Date.now()
        const word = `Funk${stamp}`

        const drawer = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name: `Funklager ${stamp}`, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: true},
        }).then(r => r.json())
        const made = await page.request.post(`/api/v1/inventories/${drawer.id}/items`, {
            headers,
            data: {internalId: `FK-${stamp}`, name: 'Ladestation', sizeId: null, artId: null, metadata: null,
                ownerKind: 'STATION', ownerClusterId: null},
        })
        expect(made.ok(), `a piece is recorded (${await made.text()})`).toBeTruthy()
        const piece = await made.json()

        await page.goto(`/station/inventory/detail/${drawer.id}`)
        await page.getByTestId('actions-menu-trigger').first().click()
        await page.getByTestId('actions-menu').getByText('Bearbeiten').click()

        const picker = page.getByTestId('item-tags')
        await expect(picker).toBeVisible()
        await picker.getByTestId('label-select').click()
        await page.getByPlaceholder('Suchen oder erstellen...').fill(word)
        await page.getByTestId('label-select-create').click()
        await page.getByTestId('modal').getByRole('button', {name: 'Speichern'}).click()

        await expect(async () => {
            const worn = await page.request.get(`/api/v1/inventory-items/${piece.id}/tags`, {headers})
                .then(r => r.json())
            expect(worn.map((tag: {name: string}) => tag.name), 'the piece wears the word').toContain(word)
        }).toPass()

        const found = await page.request.get('/api/v1/inventory-tags/items', {
            headers,
            params: {tag: ` ${word.toLowerCase()} `},
        }).then(r => r.json())
        expect(found.map((item: {itemId: number}) => item.itemId),
            'and the word finds it again however it is typed').toContain(piece.id)
    })

    /**
     * Narrowing the queue is what makes exporting part of it possible.
     *
     * <p>The export sends the numbers of the rows the filters leave standing, so whoever wants the
     * movements of one inventory no longer picks them out of everything the station has. The story
     * filters the queue and reads the numbers that actually leave the browser: the ones the filter
     * hid must not be among them, or the button would quietly export the whole station.
     */
    test('the movement queue narrows down and the export carries only what is left',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const raised: {id: number; inventoryId: number; inventoryName: string; state: string}[] =
                await page.request.get('/api/v1/movements', {headers}).then(r => r.json())
            const open = raised.filter(movement => movement.state === 'OPEN')
            expect(open.length, 'the seeded station has movements to narrow down').toBeGreaterThan(1)

            const inventories = [...new Set(open.map(movement => movement.inventoryId))]
            expect(inventories.length, 'spread over more than one inventory').toBeGreaterThan(1)

            const inInventory = (id: number) => open.filter(movement => movement.inventoryId === id)
            const chosen = inventories.reduce((best, id) =>
                inInventory(id).length > inInventory(best).length ? id : best)
            const expected = inInventory(chosen).map(movement => movement.id)
            const chosenName = must(inInventory(chosen)[0], 'a movement of the chosen inventory').inventoryName

            await page.goto('/station/inventory/movements')
            const rows = page.getByTestId('movement-row')
            const rowOf = (id: number) => movementRow(page, id)
            await expect(rows.first()).toBeVisible()
            await expect(rowOf(must(open[0], 'a movement still running').id),
                'the queue opens on what is still running').toHaveCount(1)
            for (const gone of raised.filter(movement => movement.state !== 'OPEN').slice(0, 3)) {
                await expect(rowOf(gone.id), 'and leaves out the ones that have ended').toHaveCount(0)
            }

            await setMovementFilter(page, MovementFilterColumn.SUBJECT, [chosenName])
            for (const kept of expected) {
                await expect(rowOf(kept), 'ticking one inventory keeps its movements').toHaveCount(1)
            }
            for (const hidden of open.filter(movement => movement.inventoryId !== chosen).slice(0, 3)) {
                await expect(rowOf(hidden.id), 'and hides the ones filed elsewhere').toHaveCount(0)
            }

            await page.getByTestId('movement-export').click()
            await expect(page.getByTestId('movement-pick').first(),
                'the rows are ticked before the sheet is made, all of them to begin with').toBeVisible()

            const [sent] = await Promise.all([
                page.waitForRequest(req => req.url().includes('/movements/export') && req.method() === 'POST'),
                page.getByTestId('movement-export-download').click(),
            ])
            const carried: number[] = sent.postDataJSON().movementIds
            expect(carried, 'every row the filter left standing is exported')
                .toEqual(expect.arrayContaining(expected))
            const elsewhere = open.filter(movement => movement.inventoryId !== chosen).map(movement => movement.id)
            expect(carried.filter(id => elsewhere.includes(id)),
                'and nothing the filter hid travels with it').toEqual([])
        })

    /**
     * A filter that takes several ticks is what lets two sorts of movement be looked at as one job.
     *
     * <p>Ticking two kinds and quietly keeping only the last one would look exactly the same on
     * screen as keeping both, so the story counts the rows and then reads the numbers that leave
     * the browser: both sorts have to travel. Taking every tick off is the other half of it, since
     * a filter that emptied the queue when its last tick went would read as a fault rather than as
     * a filter asking for nothing.
     */
    test('two ticked kinds stand in the queue together and both reach the export',
        async ({managerPage: page}) => {
            const headers = await apiHeaders(page)
            const raised: {id: number; purpose: string; state: string}[] =
                await page.request.get('/api/v1/movements', {headers}).then(r => r.json())
            const open = raised.filter(movement => movement.state === 'OPEN')

            const byPurpose = new Map<string, number[]>()
            for (const movement of open) {
                byPurpose.set(movement.purpose, [...byPurpose.get(movement.purpose) ?? [], movement.id])
            }
            const sorts = [...byPurpose.keys()].slice(0, 2)
            expect(sorts.length, 'the seeded station has movements of more than one kind').toBe(2)
            const expected = sorts.flatMap(purpose => byPurpose.get(purpose) ?? [])

            await page.goto('/station/inventory/movements')
            const rows = page.getByTestId('movement-row')
            await expect(rows.first()).toBeVisible()

            const rowOf = (id: number) => movementRow(page, id)

            await setMovementFilter(page, MovementFilterColumn.STEP, [])
            for (const any of raised.slice(0, 3)) {
                await expect(rowOf(any.id),
                    'taking every tick off asks for nothing rather than for no rows').toHaveCount(1)
            }

            await setMovementFilter(page, MovementFilterColumn.PURPOSE,
                sorts.map(purpose => must(MOVEMENT_PURPOSE_LABELS[purpose], `a label for ${purpose}`)))
            for (const kept of expected) {
                await expect(rowOf(kept), 'and two ticks show the rows of both kinds at once')
                    .toHaveCount(1)
            }
            for (const hidden of open.filter(movement => !sorts.includes(movement.purpose)).slice(0, 3)) {
                await expect(rowOf(hidden.id), 'while a third kind stays out of the way').toHaveCount(0)
            }

            await page.getByTestId('movement-export').click()
            await expect(page.getByTestId('movement-pick').first()).toBeVisible()

            const [sent] = await Promise.all([
                page.waitForRequest(req => req.url().includes('/movements/export') && req.method() === 'POST'),
                page.getByTestId('movement-export-download').click(),
            ])
            const carried: number[] = sent.postDataJSON().movementIds
            expect(carried, 'both sorts of row travel into the export')
                .toEqual(expect.arrayContaining(expected))
            const otherKinds = open
                .filter(movement => !sorts.includes(movement.purpose))
                .map(movement => movement.id)
            expect(carried.filter(id => otherKinds.includes(id)),
                'and a third kind travels with neither').toEqual([])
        })

    /**
     * Every open row of the queue wears a badge showing which step it stands on, and a badge picks
     * light or dark letters from the colours behind it. Switching the theme repaints those colours,
     * so the badge has to answer again: the pale one is what turns, and white letters on it are the
     * thing this story stands guard over.
     */
    test('the badges take readable letters after the theme is switched',
        async ({managerPage: page}) => {
            await page.goto('/station/inventory/movements')
            const row = page.getByTestId('movement-row').first()
            await expect(row).toBeVisible()
            const badge = row.getByTestId('movement-step')

            const started = await darkModeClass(page)

            await switchThemeTo(page, 'dark')
            await expect.poll(() => lettersOf(badge), {message: 'light letters on the dark page'})
                .toBe('rgb(255, 255, 255)')

            await switchThemeTo(page, 'light')
            await expect.poll(() => lettersOf(badge), {message: 'dark letters on the light page'})
                .toBe('rgb(26, 26, 26)')

            await switchThemeTo(page, started)
        })

    /**
     * A member's name in the queue leads to what they are holding, and a name nobody gave a colour
     * has no colour of its own to defend: it belongs in whatever this theme paints a link. What it
     * must never be is a third colour nobody chose, which is what a stylesheet reaching past the
     * component does. The story is here because that stylesheet is the one thing a mounted component
     * in a unit test does not have.
     */
    test('a member name without a colour of its own reads as a link',
        async ({managerPage: page}) => {
            await page.goto('/station/inventory/movements')
            await expect(page.getByTestId('movement-row').first()).toBeVisible()

            const started = await darkModeClass(page)
            await switchThemeTo(page, 'light')

            await expect.poll(() => namesAgainstThePage(page),
                {message: 'every name carrying no colour of its own reads as this theme paints a link'})
                .toEqual(['the link colour'])

            await switchThemeTo(page, started)
        })
})

test.describe('Damaged pieces', () => {
    /**
     * A piece marked damaged on its own page stays out of everybody's hands until it is repaired.
     *
     * <p>The note is what whoever repairs it reads, so it is read back off the piece and off the list
     * of damaged pieces. Handing the piece out is asked of the backend directly, because the screens
     * already leave a damaged piece out of every picker and only the route can show the refusal.
     * Marking it repaired takes it off the list again.
     */
    test('a damaged piece is listed, refused for hand-out and released once repaired', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const piece = await pieceOfItsOwn(page, headers)
        const note = `Reißverschluss gerissen ${piece.code}`

        await page.goto(`/station/inventory/item/${piece.id}`)
        const panel = page.getByTestId('item-defect-panel')
        await expect(panel).toBeVisible({timeout: 15000})
        await expect(panel.getByTestId('item-defect-badge')).toBeHidden()

        await panel.getByTestId('item-defect-mark').click()
        await page.getByTestId('item-defect-note-input').fill(note)
        await page.getByTestId('item-defect-save').click()

        await expect(panel.getByTestId('item-defect-badge'), 'the piece shows as damaged').toBeVisible()
        await expect(panel.getByTestId('item-defect-note')).toHaveText(note)

        await page.goto('/station/inventory/damaged')
        const damaged = page.getByTestId('inventory-damaged')
        await expect(damaged.getByText(piece.code).first(), 'the piece is on the list of damaged pieces')
            .toBeVisible({timeout: 15000})
        await expect(damaged.getByText(note).first()).toBeVisible()

        const {memberId} = await ownMember(page, 'Beschädigt')
        const refused = await page.request.put(`/api/v1/inventory-items/${piece.id}/assign`,
            {headers, data: {memberId, memberName: ''}})
        expect(refused.status(), 'a damaged piece is not handed to anybody').toBe(409)
        expect((await refused.json()).code).toBe('I-334')

        await page.goto(`/station/inventory/item/${piece.id}`)
        await expect(panel.getByTestId('item-defect-badge')).toBeVisible({timeout: 15000})
        await panel.getByTestId('item-defect-repaired').click()
        await expect(panel.getByTestId('item-defect-badge'), 'the repaired piece no longer shows as damaged')
            .toBeHidden()
        await expect(panel.getByTestId('item-defect-mark')).toBeVisible()

        await page.goto('/station/inventory/damaged')
        await expect(page.getByTestId('inventory-damaged')
            .or(page.getByText('Im Moment ist kein Stück als beschädigt gemeldet.'))).toBeVisible({timeout: 15000})
        await expect(page.getByText(piece.code), 'the repaired piece leaves the list').toHaveCount(0)
    })

    /**
     * A damaged piece is replaced through a procurement: ordered from its row, marked ordered, delivered.
     *
     * <p>The piece is the story's own, in an inventory of copies nobody holds, so the order window asks
     * for nobody and the delivery leaves the new piece in storage. The delivery books the damaged piece
     * as replaced, which takes it out of the inventory: its own address answers that it is not there.
     */
    test('a damaged piece is replaced through a procurement and leaves the inventory on delivery', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const piece = await pieceOfItsOwn(page, headers)
        const marked = await page.request.put(`/api/v1/inventory-items/${piece.id}/defect`,
            {headers, data: {note: `Schale gesprungen ${piece.code}`}})
        expect(marked.ok(), `the piece is marked damaged (${marked.status()})`).toBeTruthy()

        await page.goto('/station/inventory/damaged')
        const row = page.getByTestId('inventory-damaged').locator('tr', {hasText: piece.code})
        await row.getByTestId('replacement-procure').click({timeout: 15000})
        await page.getByTestId('procurement-submit').click()
        await page.getByTestId('procurement-close').click()
        await expect(row.getByTestId('replacement-stage'), 'the row shows the planned replacement')
            .toHaveText('Ersatz geplant')

        await page.goto('/station/inventory/procurement')
        const entry = page.getByTestId('procurement-entry')
            .filter({has: page.getByTestId('procurement-replaces').filter({hasText: piece.code})})
        await expect(entry.getByTestId('procurement-stage')).toHaveText('Geplant', {timeout: 15000})
        await entry.getByTestId('procurement-ordered').click()
        await expect(entry.getByTestId('procurement-stage')).toHaveText('Bestellt')

        await page.goto('/station/inventory/damaged')
        await expect(row.getByTestId('replacement-stage'), 'the row shows the ordered replacement')
            .toHaveText('Ersatz bestellt', {timeout: 15000})

        await page.goto('/station/inventory/procurement')
        await entry.getByTestId('procurement-fulfill').click({timeout: 15000})
        await expect(page.getByTestId('procurement-open').getByTestId('procurement-replaces')
            .filter({hasText: piece.code})).toHaveCount(0)

        const gone = await page.request.get(`/api/v1/inventory-items/${piece.id}`, {headers})
        expect(gone.status(), 'the replaced piece left the inventory').toBe(404)
    })

    /**
     * A check is where damage is usually found, so the member check marks a piece damaged on the spot.
     *
     * <p>The member is the story's own and holds one piece of an inventory of the story's own
     * ({@link memberHoldingAPiece}), so the check has exactly one row and the piece it marks is known.
     * The note typed beside the row is the note the piece carries afterwards.
     */
    test('a member check marks a held piece damaged with the note typed in the check', async ({managerPage: page}) => {
        const note = `Visier gesprungen ${test.info().workerIndex}-${Date.now()}`
        const member = await memberHoldingAPiece(page, 'Schaden')

        await page.goto(`/station/inventory/checks/${member}`)
        const damagedButton = page.locator('[data-testid^="damaged-item-"]')
        await expect(damagedButton).toHaveCount(1, {timeout: 15000})
        const pieceId = Number((await damagedButton.getAttribute('data-testid'))?.replace('damaged-item-', ''))
        expect(pieceId, 'the row carries the id of the piece').toBeGreaterThan(0)

        await damagedButton.click()
        await page.getByPlaceholder('Optionale Notiz...').fill(note)

        const finish = page.getByRole('button', {name: 'Prüfung abschließen'})
        await expect(finish).toBeEnabled()
        await finish.click()
        const headers = await apiHeaders(page)
        await expect.poll(async () => (await page.request.get(`/api/v1/inventory-items/${pieceId}`, {headers})
            .then(r => r.json())).defectAt, {message: 'the finished check records the damage', timeout: 15000})
            .toBeTruthy()

        await page.goto(`/station/inventory/item/${pieceId}`)
        const panel = page.getByTestId('item-defect-panel')
        await expect(panel.getByTestId('item-defect-badge'), 'the checked piece shows as damaged')
            .toBeVisible({timeout: 15000})
        await expect(panel.getByTestId('item-defect-note')).toHaveText(note)
    })
})

/** Where a piece lies and what it is called: ids that may not repeat and the box a piece came from. */
test.describe('Ids and places', () => {
    /**
     * An id another piece of the inventory carries is refused at the id field of the new piece, however it
     * is spelled, and nothing is written. Once the inventory lets ids repeat, the same save goes through.
     */
    test('a taken id is refused at its field until the inventory lets ids repeat', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const code = unique('KN')
        const drawer = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name: `Kennungen ${code}`, inventoryType: 'INTERNAL', hasSizes: false},
        })
        expect(drawer.ok(), `the story keeps an inventory of its own (${await drawer.text()})`).toBeTruthy()
        const inventoryId: number = (await drawer.json()).id
        const first = await page.request.post(`/api/v1/inventories/${inventoryId}/items`, {
            headers,
            data: {internalId: code, name: 'Helm', sizeId: null, metadata: null, ownerKind: 'STATION', ownerClusterId: null},
        })
        expect(first.ok(), `the first piece carries the id (${await first.text()})`).toBeTruthy()
        const piecesHeld = async () => (await page.request.get(`/api/v1/inventories/${inventoryId}/items`, {headers})
            .then(r => r.json())).length

        async function addPieceCarrying(id: string) {
            await page.getByRole('button', {name: 'Gegenstand hinzufügen'}).first().click()
            const dialog = page.getByTestId('modal')
            await dialog.getByPlaceholder('z.B. HLM-001').fill(id)
            await dialog.getByPlaceholder('z.B. Helm').fill('Zweiter Helm')
            await dialog.getByRole('button', {name: 'Speichern'}).click()
            return dialog
        }

        await page.goto(`/station/inventory/edit/${inventoryId}`)
        const respelled = ` ${code.toLowerCase()} `
        const dialog = await addPieceCarrying(respelled)
        await expect(dialog.getByTestId('item-id-error'), 'the refusal stands at the id field')
            .toContainText('trägt diese Kennung schon')
        await expect(dialog.getByPlaceholder('z.B. HLM-001'), 'the dialog stays open with what was typed')
            .toHaveValue(respelled)
        expect(await piecesHeld(), 'nothing was written').toBe(1)
        await dialog.getByRole('button', {name: 'Abbrechen'}).click()

        const settings = page.getByTestId('inventory-settings')
        const uniqueSwitch = settings.getByTestId('inventory-unique-ids')
        await expect(uniqueSwitch).toHaveAttribute('aria-checked', 'true')
        await uniqueSwitch.click()
        await settings.getByRole('button', {name: 'Speichern'}).click()
        await expect(async () => {
            const read = await page.request.get(`/api/v1/inventories/${inventoryId}`, {headers}).then(r => r.json())
            expect(read.uniqueInternalIds, 'the inventory lets ids repeat').toBe(false)
        }).toPass()

        await page.reload()
        await addPieceCarrying(respelled)
        await expect(page.getByTestId('modal')).toHaveCount(0)
        await expect.poll(piecesHeld, {message: 'the second piece is written'}).toBe(2)
    })

    /**
     * A piece handed out of a box remembers it. Taking it back from the item list offers "back into" that
     * box, ticked, and once confirmed the piece lies in the box again.
     */
    test('a piece taken back goes into the box it was handed out of', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const piece = await pieceOfItsOwn(page, headers)
        const boxName = unique('Fach')
        const box = await page.request.post('/api/v1/inventory-containers', {
            headers,
            data: {parentId: null, internalId: null, name: boxName, kindId: null, description: null},
        })
        expect(box.ok(), `the story keeps a box of its own (${await box.text()})`).toBeTruthy()
        const boxId: number = (await box.json()).id
        const placed = await page.request.put(`/api/v1/inventory-items/${piece.id}/container`,
            {headers, data: {containerId: boxId}})
        expect(placed.ok(), `the piece lies in the box (${await placed.text()})`).toBeTruthy()
        const {memberId} = await ownMember(page, 'Letzter Behälter')
        const handed = await page.request.put(`/api/v1/inventory-items/${piece.id}/assign`,
            {headers, data: {memberId, memberName: ''}})
        expect(handed.ok(), `the piece is handed out (${await handed.text()})`).toBeTruthy()

        await page.goto(`/station/inventory/detail/${piece.inventoryId}`)
        await page.getByTestId('actions-menu-trigger').first().click()
        await page.getByTestId('actions-menu').getByText('Zurücknehmen').click()

        const choice = page.getByTestId('last-box-choice')
        await expect(choice, 'the take-back offers the box').toHaveText(`Zurück in ${boxName}`)
        await expect(choice.getByRole('checkbox')).toBeChecked()
        await page.locator('[data-confirm]').click()

        await expect(async () => {
            const location = await page.request.get(`/api/v1/inventory-items/${piece.id}/location`, {headers})
                .then(r => r.json())
            expect(location.containerId, 'the piece lies in the box again').toBe(boxId)
        }).toPass()
        await page.goto(`/station/inventory/storage/${boxId}`)
        await expect(page.getByText(piece.code).first(), 'the box lists the piece').toBeVisible({timeout: 15000})
    })
    /**
     * Two pieces chosen in the item list are put in a box at once. The toast shows how many changed, and
     * the storage page of the box lists both.
     */
    test('two selected pieces are put in a box at once', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const first = await pieceOfItsOwn(page, headers)
        const secondCode = unique('ZU')
        const second = await page.request.post(`/api/v1/inventories/${first.inventoryId}/items`, {
            headers,
            data: {internalId: secondCode, name: `Helm ${secondCode}`, sizeId: null, metadata: null,
                ownerKind: 'STATION', ownerClusterId: null},
        })
        expect(second.ok(), `a second piece is recorded (${await second.text()})`).toBeTruthy()
        const boxName = unique('Regal')
        const box = await page.request.post('/api/v1/inventory-containers', {
            headers,
            data: {parentId: null, internalId: null, name: boxName, kindId: null, description: null},
        })
        expect(box.ok(), `the story keeps a box of its own (${await box.text()})`).toBeTruthy()
        const boxId: number = (await box.json()).id

        await page.goto(`/station/inventory/detail/${first.inventoryId}`)
        await page.getByTestId('items-select-mode').click()
        const ticks = page.getByTestId('item-select')
        await expect(ticks).toHaveCount(2)
        await ticks.nth(0).check()
        await ticks.nth(1).check()

        const bar = page.getByTestId('batch-action-bar')
        await bar.getByRole('button', {name: 'Ort setzen'}).filter({visible: true}).click()
        const dialog = page.getByTestId('batch-place-modal')
        await dialog.getByTestId('batch-place-select').selectOption({label: boxName})
        await dialog.getByTestId('batch-place-apply').click()

        await expect(page.getByText('Geändert: 2. Unverändert geblieben: 0.'), 'the toast shows the counts')
            .toBeVisible()
        await page.goto(`/station/inventory/storage/${boxId}`)
        await expect(page.getByText(first.code).first(), 'the box lists the first piece').toBeVisible({timeout: 15000})
        await expect(page.getByText(secondCode).first(), 'and the second').toBeVisible()
    })

    /**
     * Ids taken twice while the inventory let them repeat are marked once it asks for unique ids again.
     * Narrowing the list to them and removing their ids takes the mark away.
     */
    test('ids taken twice are found by their column and removed', async ({managerPage: page}) => {
        const headers = await apiHeaders(page)
        const code = unique('DOP')
        const drawer = await page.request.post('/api/v1/inventories', {
            headers,
            data: {name: `Doppelt ${code}`, inventoryType: 'INTERNAL', hasSizes: false, uniqueInternalIds: false},
        })
        expect(drawer.ok(), `the story keeps an inventory of its own (${await drawer.text()})`).toBeTruthy()
        const inventoryId: number = (await drawer.json()).id
        const made: number[] = []
        for (const internalId of [code, ` ${code.toLowerCase()} `, `${code}-EINZELN`]) {
            const piece = await page.request.post(`/api/v1/inventories/${inventoryId}/items`, {
                headers,
                data: {internalId, name: 'Helm', sizeId: null, metadata: null, ownerKind: 'STATION', ownerClusterId: null},
            })
            expect(piece.ok(), `a piece carrying ${internalId} is recorded (${await piece.text()})`).toBeTruthy()
            made.push((await piece.json()).id)
        }
        const twiceA = must(made[0], 'the first piece carrying the id')
        const twiceB = must(made[1], 'the second piece carrying the id')
        const once = must(made[2], 'the piece with an id of its own')
        const strict = await page.request.put(`/api/v1/inventories/${inventoryId}`, {
            headers,
            data: {name: `Doppelt ${code}`, inventoryType: 'INTERNAL', hasSizes: false, uniqueInternalIds: true},
        })
        expect(strict.ok(), `the inventory asks for unique ids again (${await strict.text()})`).toBeTruthy()

        await page.goto(`/station/inventory/detail/${inventoryId}`)
        await expect(page.getByTestId(`item-duplicate-id-${twiceA}`), 'the list marks the id taken twice').toBeVisible()
        await expect(page.getByTestId(`item-duplicate-id-${twiceB}`)).toBeVisible()
        await expect(page.getByTestId(`item-duplicate-id-${once}`)).toHaveCount(0)

        await page.getByRole('button', {name: 'Filtern: Doppelte Kennung', exact: true}).click()
        const filter = page.getByTestId('column-filter')
        await filter.getByRole('button', {name: 'Keine', exact: true}).click()
        await filter.getByLabel('doppelt', {exact: true}).check()
        await filter.getByTestId('column-filter-apply').click()

        await page.getByTestId('items-select-mode').click()
        await expect(page.getByTestId('item-select'), 'only the two pieces stand in the list').toHaveCount(2)
        await page.getByTestId('items-select-shown').click()
        const bar = page.getByTestId('batch-action-bar')
        await bar.getByRole('button', {name: 'Kennung entfernen'}).filter({visible: true}).click()
        await page.getByTestId('batch-clear-ids-confirm').click()

        await expect(page.getByTestId(`item-duplicate-id-${twiceA}`), 'the mark is gone').toHaveCount(0)
        await expect(page.getByTestId(`item-duplicate-id-${twiceB}`)).toHaveCount(0)
        const stock = await page.request.get(`/api/v1/inventories/${inventoryId}/items`, {headers}).then(r => r.json())
        const idOf = (id: number) => stock.find((item: {id: number}) => item.id === id)?.internalId ?? null
        expect(idOf(twiceA), 'the first piece lost its id').toBeNull()
        expect(idOf(twiceB), 'the second piece lost its id').toBeNull()
        expect(idOf(once), 'the piece with its own id keeps it').toBe(`${code}-EINZELN`)
    })
})
