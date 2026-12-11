/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {APIResponse, Browser, Page} from '@playwright/test'
import {apiHeaders, expect, freshStepUpProof, test} from './fixtures/auth'
import {stationDayAhead} from './fixtures/stationDay'
import {unique} from './fixtures/unique'

/** How many benches the station rents out, more than the guest asks for. */
const BENCHES = 22
/** How many the guest asks for, more than the public sees without a maximum of the station's own. */
const ASKED = 20

interface OpenRental {
    stationUid: string
    inventoryId: number
    benches: string
    /** Takes back a loan the story made, when the rental is closed, unless it was answered or withdrawn before. */
    undoLoan(loanId: number): void
    close(): Promise<void>
}

/**
 * Runs every undo, the last change first, even where one fails, and fails afterwards with all that went wrong.
 *
 * @param undos what takes each change back, in the order the changes were made
 */
async function undoAll(undos: (() => Promise<void>)[]): Promise<void> {
    const failures: string[] = []
    for (const undo of [...undos].reverse()) {
        try {
            await undo()
        } catch (error) {
            failures.push(String(error))
        }
    }
    expect(failures, 'every change of the story is taken back').toEqual([])
}

/** What a story sets on the rental besides opening it: the benches' public prices and the longest a loan lasts. */
interface RentalSetup {
    /** The benches' public prices in cents, a flat 5 € per loan where left out. */
    prices?: {dayCents?: number, weekendCents?: number, weekCents?: number, rentalCents?: number}
    /** The longest a loan of the station lasts, as the station has it where left out. */
    longestDays?: number
}

/**
 * Opens the public rental of the manager's station for one story and gives back how to close it again.
 *
 * <p>A rental opens only for a station that can send mail, since guests confirm by mail, and no demo station has a
 * provider of its own. The instance administrator lets the station send through the instance's providers for the
 * story and takes that back afterwards, unless the station had it before. The station's rental settings are put back
 * as they were, and the story's own benches are removed.
 *
 * <p>Every change is noted with its undo as soon as it is made, so a setup that fails part-way takes back what it did
 * before it fails, and closing takes back everything even where one undo fails.
 *
 * <p>The benches are an inventory of the story's own, offered to the public with a maximum per request of 30, so a
 * guest may ask for twenty, at the prices the story sets.
 *
 * @param setup the prices and the longest period of the story, a flat 5 € and the station's own period where left out
 */
async function openRental(manager: Page, admin: Page, setup: RentalSetup = {}): Promise<OpenRental> {
    const headers = await apiHeaders(manager)
    const stationUid = headers['X-Station-Id']
    expect(stationUid, 'the manager works at a station').toBeTruthy()
    const adminHeaders = await apiHeaders(admin)
    const undos: (() => Promise<void>)[] = []

    async function checked(what: string, answer: Promise<APIResponse>): Promise<APIResponse> {
        const response = await answer
        expect(response.ok(), `${what} (${await response.text()})`).toBeTruthy()
        return response
    }

    try {
        const mailing = await (await admin.request.get(`/api/v1/admin/config/mailing/stations/${stationUid}`, {headers: adminHeaders})).json()
        if (!mailing.granted) {
            await freshStepUpProof(admin)
            await checked('the station may send through the instance', admin.request.put(
                `/api/v1/admin/config/mailing/stations/${stationUid}`, {headers: adminHeaders, data: {dailyLimit: 100}}))
            undos.push(async () => {
                await freshStepUpProof(admin)
                await checked('the instance mail is taken back',
                    admin.request.delete(`/api/v1/admin/config/mailing/stations/${stationUid}`, {headers: adminHeaders}))
            })
        }

        const read = await checked('the rental settings are read', manager.request.get('/api/v1/lending/rental/settings', {headers}))
        const {stationId: _station, ...settings} = (await read.json()).settings
        await checked('the rental opens', manager.request.put('/api/v1/lending/rental/settings', {
            headers,
            data: {
                ...settings,
                enabled: true,
                termsText: 'Bitte sauber und pünktlich zurückbringen.',
                noticeDays: 0,
                longestDays: setup.longestDays ?? settings.longestDays,
            },
        }))
        undos.push(async () => {
            await checked('the rental settings are put back',
                manager.request.put('/api/v1/lending/rental/settings', {headers, data: settings}))
        })

        const benches = unique('Bierbänke')
        const made = await checked('the station keeps an inventory of benches', manager.request.post('/api/v1/inventories', {
            headers,
            data: {name: benches, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: true},
        }))
        const inventoryId: number = (await made.json()).id
        undos.push(async () => {
            await checked('the benches are removed', manager.request.delete(`/api/v1/inventories/${inventoryId}`, {headers}))
        })
        for (let index = 1; index <= BENCHES; index++) {
            await checked(`bench ${index} is recorded`, manager.request.post(`/api/v1/inventories/${inventoryId}/items`,
                {headers, data: {internalId: `${benches}-${index}`, name: `Bank ${index}`}}))
        }
        await checked('the benches are offered to the public', manager.request.put(
            `/api/v1/lending/shares/inventory/${inventoryId}?audience=PUBLIC`,
            {headers, data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}}))
        await checked('the benches carry public terms', manager.request.put(
            `/api/v1/lending/terms/inventory/${inventoryId}?audience=PUBLIC`,
            {headers, data: {...(setup.prices ?? {rentalCents: 500}), priceNote: null, maxPerRequest: 30, position: null}}))

        return {
            stationUid: stationUid!,
            inventoryId,
            benches,
            undoLoan: loanId => undos.push(async () => {
                const loan = await checked('the story\'s loan is read', manager.request.get(`/api/v1/lending/requests/${loanId}`, {headers}))
                const status = (await loan.json()).request?.request?.status
                expect(status, 'the story\'s loan has a status').toBeTruthy()
                if (status !== 'REQUESTED' && status !== 'APPROVED') return
                await checked('the story\'s loan is taken back', manager.request.post(`/api/v1/lending/requests/${loanId}/decline`,
                    {headers, data: {reason: 'Nur ein Test'}}))
            }),
            close: () => undoAll(undos),
        }
    } catch (error) {
        await undoAll(undos).catch(() => undefined)
        throw error
    }
}

/** The link to the guest's own page from the last mail sent to them, read from the instance's development mailbox. */
async function manageLinkFor(page: Page, mail: string): Promise<string> {
    let link: string | undefined
    await expect(async () => {
        const answer = await page.request.get('/api/v1/dev/mails/latest', {params: {recipient: mail}})
        expect(answer.ok(), 'a mail was sent to the guest').toBeTruthy()
        link = (await answer.json()).body.match(/\/public\/rental\/[A-Za-z0-9_-]+/)?.[0]
        expect(link, 'the mail carries the link to the guest\'s page').toBeTruthy()
    }).toPass({timeout: 20_000})
    return link!
}

/**
 * A visitor of the public pages with nobody signed in, who has accepted the browser storage unless told otherwise.
 *
 * @param keepsStorage whether the visitor accepted the browser storage
 */
async function guestPage(browser: Browser, keepsStorage = true): Promise<Page> {
    const context = await browser.newContext()
    const page = await context.newPage()
    if (keepsStorage) await page.addInitScript(() => window.localStorage.setItem('storage_consent', 'accepted'))
    return page
}

/**
 * Picks a day in the list's calendar, turning to later months until the month holding the day shows, and waits until
 * the calendar has taken the pick, since a click while the previous pick is still being checked is dropped.
 */
async function pickDay(guest: Page, day: string): Promise<void> {
    const calendar = guest.getByTestId('lending-list-calendar')
    const days = calendar.locator('[data-day]')
    await expect(days.first(), 'the calendar shows its month').toBeVisible()
    for (let turns = 0; turns < 3; turns++) {
        const last = await days.last().getAttribute('data-day')
        if (last !== null && last >= day) break
        await calendar.getByRole('button', {name: 'Nächster Monat'}).click()
        await expect(days.last(), 'the next month shows').not.toHaveAttribute('data-day', last ?? '')
    }
    const cell = calendar.locator(`[data-day="${day}"]`).first()
    await expect(cell, `the calendar reaches ${day}`).toBeVisible()
    await cell.click()
    await expect(cell, `the calendar takes ${day}`).toHaveAttribute('aria-pressed', 'true')
}

/** Puts a number of the story's benches on the guest's list from their product page. */
async function addBenches(guest: Page, rental: OpenRental, count: number): Promise<void> {
    await guest.goto(`/public/org/${rental.stationUid}/rental/${rental.inventoryId}`)
    const stepper = guest.getByRole('group', {name: /Anzahl/}).first()
    await stepper.getByRole('spinbutton').fill(String(count))
    await stepper.getByRole('spinbutton').press('Tab')
    await guest.getByTestId('lending-cart-add').first().click()
    await expect(guest.getByTestId('lending-row-in-cart').first(), 'the benches are on the list').toBeVisible()
}

test.describe('Public rental', () => {
    test.describe.configure({mode: 'serial'})

    /**
     * A guest rents twenty benches: they put them on their list, take the next free day, send the request, confirm it
     * through the mailed link, and withdraw it after the station has approved.
     */
    test('a guest asks for twenty benches, confirms by mail and withdraws after the approval',
        async ({browser, partnerManagerPage: manager, adminPage: admin}) => {
            const rental = await openRental(manager, admin)
            const guest = await guestPage(browser)
            const name = unique('Gast')
            const mail = `${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}@example.org`
            try {
                await addBenches(guest, rental, ASKED)

                await guest.goto(`/public/org/${rental.stationUid}/rental/list`)
                await expect(guest.getByTestId('public-rental-lines')).toContainText(rental.benches)
                await guest.getByTestId('lending-list-next-free').click()
                await expect(guest.getByTestId('public-rental-estimate'), 'a day is taken and the price shows').toBeVisible()

                const form = guest.getByTestId('rental-request-form')
                await form.getByTestId('rental-request-name').fill(name)
                await form.getByTestId('rental-request-mail').fill(mail)
                await form.getByTestId('rental-request-phone').fill('0170 1234567')
                await form.getByTestId('rental-request-occasion').fill('Sommerfest')
                await form.getByTestId('rental-request-billing-address').fill(`${name}\nGartenweg 2\n12345 Musterstadt`)
                await form.getByTestId('rental-request-consent').check()
                await form.getByTestId('rental-request-send').click()
                await expect(guest.getByTestId('rental-request-sent'), 'the request is taken').toBeVisible()

                const link = await manageLinkFor(guest, mail)
                await guest.goto(link)
                await expect(guest.getByTestId('rental-state-waiting'), 'the request waits for the guest').toBeVisible()
                await guest.getByTestId('rental-confirm').click()
                await expect(guest.getByTestId('rental-state-waiting'), 'and is sent once confirmed').toHaveCount(0)
                await expect(guest.getByTestId('rental-manage-summary')).toContainText('Angefragt')

                await manager.goto('/org/inventory/lending')
                const waiting = manager.getByTestId('lending-overview-lend').getByTestId('lending-overview-row').filter({hasText: name})
                await expect(waiting, 'the station finds the guest\'s request').toBeVisible()
                await waiting.getByRole('link').first().click()
                await manager.waitForURL(/\/station\/inventory\/lending\/request\/\d+/)
                rental.undoLoan(Number(manager.url().match(/request\/(\d+)/)?.[1]))
                const card = manager.getByTestId('lending-guest-card')
                await expect(card, 'the request shows how to reach the guest').toContainText(mail)
                await expect(card).toContainText('0170 1234567')
                await manager.getByRole('button', {name: 'Genehmigen'}).click()
                await expect(manager.getByText('Genehmigt').first(), 'the station approves it').toBeVisible()

                await guest.reload()
                await expect(guest.getByTestId('rental-manage-summary'), 'the guest reads it as approved').toContainText('Genehmigt')
                await guest.getByTestId('rental-manage-withdraw').click()
                await guest.locator('[data-confirm]').click()
                await expect(guest.getByTestId('rental-manage-withdraw'), 'the guest has withdrawn it').toHaveCount(0)
            } finally {
                await guest.context().close()
                await rental.close()
            }
        })

    /**
     * Somebody calls the station, and the manager lends them benches at once from the lending overview; the guest
     * gets the link by mail and finds the agreed loan.
     */
    test('the manager lends benches to a guest on the phone, who finds the loan by the mailed link',
        async ({partnerManagerPage: manager, adminPage: admin, browser}) => {
            const rental = await openRental(manager, admin)
            const guest = await guestPage(browser)
            const name = unique('Anrufer')
            const mail = `${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}@example.org`
            try {
                await manager.goto('/org/inventory/lending')
                await manager.getByTestId('lend-to-guest-open').click()
                const dialog = manager.getByTestId('lend-to-guest')
                await dialog.getByTestId('lend-to-guest-name').fill(name)
                await dialog.getByTestId('lend-to-guest-mail').fill(mail)
                await dialog.getByTestId('lend-to-guest-phone').fill('0170 7654321')
                await dialog.getByTestId('loan-draft-from').fill(stationDayAhead(40))
                await dialog.getByTestId('loan-draft-occasion').fill('Gartenfest')
                await dialog.getByTestId('lend-to-member-product').click()
                await manager.getByRole('option', {name: new RegExp(rental.benches)}).click()
                const stepper = dialog.getByRole('group', {name: /Anzahl/}).first()
                await stepper.getByRole('spinbutton').fill('5')
                await stepper.getByRole('spinbutton').press('Tab')
                await dialog.getByRole('button', {name: 'Hinzufügen'}).first().click()
                await expect(dialog.getByTestId('loan-draft-lines'), 'the benches are on the loan').toContainText(rental.benches)
                const answered = manager.waitForResponse(response =>
                    response.url().endsWith('/api/v1/lending/guest-loans') && response.request().method() === 'POST')
                await dialog.getByTestId('lend-to-guest-submit').click()
                const made = await answered
                expect(made.ok(), `the loan is made (${await made.text()})`).toBeTruthy()
                const loanId: number = (await made.json()).id
                rental.undoLoan(loanId)
                await expect(dialog, 'the dialog closes').toHaveCount(0)

                const row = manager.getByRole('row').filter({hasText: name}).first()
                await expect(row, 'the table of all requests shows the guest\'s loan').toBeVisible()
                await row.getByRole('link').first().click()
                await manager.waitForURL(new RegExp(`/org/inventory/lending/request/${loanId}`))
                await expect(manager.getByText('Genehmigt').first(), 'and is agreed at once').toBeVisible()
                await expect(manager.getByTestId('lending-guest-card')).toContainText(mail)

                await guest.goto(await manageLinkFor(guest, mail))
                await expect(guest.getByTestId('rental-manage-summary'), 'the guest finds the agreed loan').toContainText('Genehmigt')
                await expect(guest.getByTestId('rental-state-waiting'), 'with nothing left to confirm').toHaveCount(0)
            } finally {
                await guest.context().close()
                await rental.close()
            }
        })

    /** A guest who declines the browser storage keeps their list for the visit, and the list page shows that it is not kept. */
    test('a guest without browser storage keeps the list from the product to the list page',
        async ({partnerManagerPage: manager, adminPage: admin, browser}) => {
            const rental = await openRental(manager, admin)
            const guest = await guestPage(browser, false)
            try {
                await addBenches(guest, rental, 3)
                await guest.getByRole('button', {name: 'Zurück zum Katalog'}).click()
                await guest.getByTestId('lending-catalog-cart').click()
                await expect(guest.getByTestId('public-rental-lines'), 'the line is still on the list').toContainText(rental.benches)
                await expect(guest.getByTestId('public-rental-not-kept'), 'and the page shows it is kept for the visit only').toBeVisible()
            } finally {
                await guest.context().close()
                await rental.close()
            }
        })

    /**
     * Benches priced per day, per weekend and per week: for seven days the estimate takes the week, and the list
     * shows how the days are priced.
     */
    test('the estimate of seven days takes the week price',
        async ({browser, partnerManagerPage: manager, adminPage: admin}) => {
            const rental = await openRental(manager, admin, {prices: {dayCents: 300, weekendCents: 700, weekCents: 1500}})
            const guest = await guestPage(browser)
            try {
                await addBenches(guest, rental, 2)
                await guest.goto(`/public/org/${rental.stationUid}/rental/list`)
                await pickDay(guest, stationDayAhead(10))
                await pickDay(guest, stationDayAhead(16))

                await expect(guest.getByTestId('lending-price-cover'), 'the line is priced as one week').toHaveText('Berechnet als 1 Woche')
                await expect(guest.getByTestId('public-rental-estimate'), 'two benches for a week').toContainText('30,00')
            } finally {
                await guest.context().close()
                await rental.close()
            }
        })

    /** A station lends for three days at most: a guest picking four is shown the bound and asked for no estimate. */
    test('a guest cannot rent for longer than the station lends',
        async ({browser, partnerManagerPage: manager, adminPage: admin}) => {
            const rental = await openRental(manager, admin, {prices: {dayCents: 300}, longestDays: 3})
            const guest = await guestPage(browser)
            try {
                await addBenches(guest, rental, 1)
                await guest.goto(`/public/org/${rental.stationUid}/rental/list`)
                await pickDay(guest, stationDayAhead(10))
                await pickDay(guest, stationDayAhead(13))

                await expect(guest.getByTestId('public-rental-too-long'), 'the four days are too long').toContainText('3 Tage')
                await expect(guest.getByTestId('public-rental-estimate')).toHaveCount(0)
                const asked = await guest.request.get(`/api/v1/public/station/${rental.stationUid}/rental/estimate`, {
                    params: {from: stationDayAhead(10), to: stationDayAhead(13), lines: `inventory-${rental.inventoryId}:1`},
                })
                expect(asked.ok(), 'the station refuses the four days').toBeFalsy()
                expect(await asked.text()).toContain('X-238')
                const sent = await guest.request.post(`/api/v1/public/station/${rental.stationUid}/rental/requests`, {data: {
                    name: unique('Langgast'),
                    mail: 'langgast@example.org',
                    phone: null,
                    occasion: 'Zeltlager',
                    dateFrom: stationDayAhead(10),
                    dateTo: stationDayAhead(13),
                    lines: [{target: `inventory-${rental.inventoryId}`, quantity: 1}],
                    answers: {},
                    billingAddress: 'Langgast\nWeg 1\n12345 Musterstadt',
                    consent: true,
                    website: '',
                }})
                expect(sent.ok(), 'the station refuses a request for the four days').toBeFalsy()
                expect(await sent.text()).toContain('X-238')
            } finally {
                await guest.context().close()
                await rental.close()
            }
        })

    /** A loan of nine days agreed at once takes one charge for the week and one for the two days left. */
    test('a guest loan is charged per unit its days are priced in',
        async ({partnerManagerPage: manager, adminPage: admin}) => {
            const rental = await openRental(manager, admin, {prices: {dayCents: 300, weekCents: 1500}})
            const headers = await apiHeaders(manager)
            const name = unique('Wochengast')
            try {
                const made = await manager.request.post('/api/v1/lending/guest-loans', {headers, data: {
                    name,
                    mail: `${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}@example.org`,
                    phone: null,
                    dateFrom: stationDayAhead(40),
                    dateTo: stationDayAhead(48),
                    occasion: 'Zeltlager',
                    lines: [{inventoryId: rental.inventoryId, artId: null, itemId: null, quantity: 2}],
                }})
                expect(made.ok(), `the loan is made (${await made.text()})`).toBeTruthy()
                const loanId: number = (await made.json()).id
                rental.undoLoan(loanId)

                const read = await manager.request.get(`/api/v1/lending/requests/${loanId}/charges`, {headers})
                expect(read.ok(), 'the charges are read').toBeTruthy()
                const charges: {unit: string, quantity: number, unitPriceCents: number}[] = (await read.json()).charges
                expect(charges.map(charge => [charge.unit, Number(charge.quantity), charge.unitPriceCents]))
                    .toEqual(expect.arrayContaining([['Wochen', 1, 3000], ['Tage', 2, 600]]))
                expect(charges).toHaveLength(2)

                await manager.goto(`/org/inventory/lending/request/${loanId}`)
                await expect(manager.getByTestId('loan-charges'), 'the request page shows the charges').toBeVisible()
            } finally {
                await rental.close()
            }
        })
})
