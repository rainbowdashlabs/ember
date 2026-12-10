/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {apiHeaders, demoAccounts, expect, freshStepUpProof, pageAsThrowaway, test} from './fixtures/auth'
import {demoSignIn, sessionHeaders} from './fixtures/session'
import type {DemoAccount, Page} from './fixtures/auth'
import {must} from './fixtures/must'
import {firstSignIn, handedOver} from './fixtures/oneTimePassword'
import {createIdentifiedMember} from './fixtures/member'
import {unique} from './fixtures/unique'
import {displayedDay, stationDay, stationDayAhead} from './fixtures/stationDay'
import type {APIRequestContext, Browser} from '@playwright/test'

/**
 * The people of one demo station's treasury as the demo seeds them: whoever keeps the books of the giro account,
 * whoever only reads it as cash auditor, an ordinary member with no role on any account who files
 * reimbursements, and whoever runs the station, who sets up the finances without a role on an account.
 */
interface Treasury {
    stationId: string
    treasurer: DemoAccount
    member: DemoAccount
    auditor: DemoAccount
    manager: DemoAccount
}

interface ReadableAccount {
    account: {id: number; name: string}
    access: string
}

interface InvoiceView {
    invoice: {id: number; status: string; invoiceNumber: string; accountId: number | null}
}

interface Reimbursement {
    id: number
    description: string
    status: string
    invoiceId: number | null
}

/** A one pixel PNG, the smallest receipt a phone camera could hand over. */
const RECEIPT_PNG = Buffer.from(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==',
    'base64',
)

const RUNS_A_STATION = ['STATION_ADMINISTRATOR', 'STATION_MANAGER']

const found = new Map<number, Treasury>()

/** What a person may do on the giro account of their station, asked as them. */
async function giroAccessOf(request: APIRequestContext, person: DemoAccount): Promise<string> {
    const session = await demoSignIn(request, person.email)
    const response = await request.get('/api/v1/finance/accounts', {headers: sessionHeaders(session, person.stationId)})
    if (!response.ok()) return 'NONE'
    const readable = await response.json() as ReadableAccount[]
    return readable.find(entry => entry.account.name === 'Girokonto')?.access ?? 'NONE'
}

/**
 * The treasury of the demo station at the given place. Its people are found by what they may do on the giro
 * account rather than by name, since stories rename people: the bookkeeper, the reader, and a member who may do
 * neither. A station whose giro account nobody keeps has no treasury and is passed over.
 */
async function treasury(request: APIRequestContext, place: number): Promise<Treasury> {
    const known = found.get(place)
    if (known) return known
    const accounts = await demoAccounts(request)
    const stations = [...new Set(accounts.map(account => account.stationId).filter((id): id is string => !!id))]
    let seen = 0
    for (const stationId of stations) {
        const people = accounts.filter(account => account.stationId === stationId && !!account.email)
        const manager = people.find(account => RUNS_A_STATION.some(permission => account.permissions.includes(permission)))
        if (!manager) continue
        let treasurer: DemoAccount | undefined
        let auditor: DemoAccount | undefined
        let member: DemoAccount | undefined
        for (const person of people) {
            if (treasurer && auditor && member) break
            if (person === manager) continue
            const access = await giroAccessOf(request, person)
            if (access === 'BOOKKEEPER') treasurer ??= person
            else if (access === 'VIEWER') auditor ??= person
            else if (person.userType === 'MEMBER' && !RUNS_A_STATION.some(permission => person.permissions.includes(permission))) {
                member ??= person
            }
        }
        if (!treasurer || !auditor || !member) continue
        if (seen === place) {
            const treasury = {stationId, treasurer, member, auditor, manager}
            found.set(place, treasury)
            return treasury
        }
        seen += 1
    }
    throw new Error(`The demo seeds no treasury at station ${place + 1}`)
}

async function pageOf(browser: Browser, request: APIRequestContext, person: DemoAccount): Promise<Page> {
    return pageAsThrowaway(browser, request, [], person)
}

async function getJson<T>(page: Page, path: string): Promise<T> {
    const response = await page.request.get(`/api/v1${path}`, {headers: await apiHeaders(page)})
    expect(response.ok(), `${path} answered ${response.status()}`).toBe(true)
    return await response.json() as T
}

/** An amount in cents as it is typed into a money field, such as 1234,56. */
function centsAsInput(cents: number): string {
    const sign = cents < 0 ? '-' : ''
    const whole = Math.abs(cents)
    return `${sign}${Math.floor(whole / 100)},${String(whole % 100).padStart(2, '0')}`
}

/** Clicks a download button and reads the file it saves: its first four bytes and its name. */
async function downloadOf(page: Page, testId: string): Promise<{head: string; name: string}> {
    const download = page.waitForEvent('download')
    await page.getByTestId(testId).click()
    const file = await download
    const stream = must(await file.createReadStream(), 'the downloaded file')
    const chunks: Buffer[] = []
    for await (const chunk of stream) chunks.push(chunk as Buffer)
    return {head: Buffer.concat(chunks).subarray(0, 4).toString('latin1'), name: file.suggestedFilename()}
}

/** The giro account the reader of the page keeps or reads. */
async function giroOf(page: Page): Promise<number> {
    const readable = await getJson<ReadableAccount[]>(page, '/finance/accounts')
    return must(readable.find(entry => entry.account.name === 'Girokonto'), 'the giro account').account.id
}

interface FederatedAccount {
    stationUid: string
    accountUid: string
    readable: ReadableAccount
}

/**
 * Whoever at another station keeps the books of a giro account shared with their station, with the account as
 * they reach it. Found by what they reach rather than by name: the demo shares the first station's giro account
 * with its federation partner, whose team names somebody to keep its books.
 */
async function partnerBookkeeper(request: APIRequestContext): Promise<{person: DemoAccount; account: FederatedAccount}> {
    const accounts = await demoAccounts(request)
    for (const person of accounts.filter(account => !!account.email && !!account.stationId && account.userType === 'TEAM')) {
        const session = await demoSignIn(request, person.email)
        const response = await request.get('/api/v1/federated/finance/accounts', {
            headers: sessionHeaders(session, person.stationId),
        })
        if (!response.ok()) continue
        const shared = (await response.json() as FederatedAccount[])
            .find(entry => entry.readable.access === 'BOOKKEEPER' && entry.readable.account.name === 'Girokonto')
        if (shared) return {person, account: shared}
    }
    throw new Error('The demo shares no giro account with a partner station that somebody there keeps the books of')
}

interface OpenItem {
    claimId: number
    kind: 'INVOICE' | 'DUES' | 'PARTNER'
    invoiceId: number | null
    duesEntryId: number | null
    purpose: string
    partyName: string
    amountCents: number
    paidCents: number
}

const STATEMENT_COLUMNS = JSON.stringify({
    dateColumn: 'Buchungstag', amountColumn: 'Betrag', purposeColumn: 'Verwendungszweck', nameColumn: 'Name', ibanColumn: 'IBAN',
})

/** Reads a bank statement for an account with one line per payment given, the way a bookkeeper uploads one. */
async function readStatement(page: Page, accountId: number, lines: {cents: number; purpose: string; name: string}[]): Promise<{statement: {id: number}}> {
    const date = displayedDay(stationDay())
    const rows = lines.map(line => `${date};${(line.cents / 100).toFixed(2).replace('.', ',')};${line.purpose};${line.name};`)
    const csv = ['Buchungstag;Betrag;Verwendungszweck;Name;IBAN', ...rows].join('\n') + '\n'
    const response = await page.request.post(`/api/v1/finance/accounts/${accountId}/statements`, {
        headers: await apiHeaders(page),
        multipart: {
            file: {name: `${unique('umsaetze')}.csv`, mimeType: 'text/csv', buffer: Buffer.from(csv, 'utf-8')},
            mapping: STATEMENT_COLUMNS,
        },
    })
    expect(response.ok(), `the statement upload answered ${response.status()}`).toBe(true)
    return await response.json() as {statement: {id: number}}
}

/**
 * Somebody who keeps the books of the youth warden's fund only, with that fund as their reach shows it; at the station
 * named, or at any station.
 */
async function fundKeeper(request: APIRequestContext, stationId?: string): Promise<{person: DemoAccount; accountId: number; fundId: number}> {
    const accounts = await demoAccounts(request)
    for (const person of accounts.filter(account => !!account.email && !!account.stationId && (!stationId || account.stationId === stationId))) {
        const session = await demoSignIn(request, person.email)
        const response = await request.get('/api/v1/finance/funds/mine', {headers: sessionHeaders(session, person.stationId)})
        if (!response.ok()) continue
        const funds = await response.json() as {account: {id: number}; fund: {id: number; name: string}; access: string}[]
        const kept = funds.find(entry => entry.access === 'BOOKKEEPER' && entry.fund.name === 'Jugendkasse')
        if (kept) return {person, accountId: kept.account.id, fundId: kept.fund.id}
    }
    throw new Error('The demo seeds no bookkeeper of the youth fund')
}

/**
 * Files a reimbursement on "My finances" the way a member does, with a photo of the receipt, and waits until it
 * stands there as requested.
 */
async function fileReimbursement(page: Page, description: string, amount: string): Promise<void> {
    await page.goto('/station/finance')
    await page.getByTestId('finance-reimbursement-create').click()
    const dialog = page.getByRole('dialog')
    await page.getByTestId('finance-reimbursement-description').fill(description)
    await page.getByTestId('finance-reimbursement-amount').fill(amount)
    await dialog.locator('input[type="file"]').setInputFiles({
        name: 'kassenbon.png',
        mimeType: 'image/png',
        buffer: RECEIPT_PNG,
    })
    await page.getByTestId('finance-reimbursement-submit').click()
    const own = page.getByTestId('finance-own-reimbursements').locator('li').filter({hasText: description})
    await expect(own).toContainText('Beantragt')
}

/** Adds permissions to a member's own ones, as somebody who edits the member register. */
async function grant(page: Page, memberId: number, permissions: string[]): Promise<void> {
    const all = await getJson<{id: number; permission: string}[]>(page, '/permissions')
    const held = await getJson<{id: number}[]>(page, `/station-members/${memberId}/permissions`)
    const ids = new Set([
        ...held.map(permission => permission.id),
        ...all.filter(permission => permissions.includes(permission.permission)).map(permission => permission.id),
    ])
    await freshStepUpProof(page)
    const response = await page.request.put(`/api/v1/station-members/${memberId}/permissions`, {
        headers: await apiHeaders(page),
        data: {permissionIds: [...ids]},
    })
    expect(response.ok(), `granting ${permissions.join(', ')} answered ${response.status()}`).toBe(true)
}

test.describe('Finance', () => {
    test.describe.configure({mode: 'serial'})

    /** The overview shows the treasurer the accounts, the invoices waiting, the budgets and the missing dues. */
    test('the treasurer sees the state of the treasury at a glance', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 0)
        const page = await pageOf(browser, request, treasurer)

        await page.goto('/station/finance')

        await expect(page.getByTestId('finance-overview-accounts')).toContainText('Girokonto')
        await expect(page.getByTestId('finance-overview-invoices')).toBeVisible()
        await expect(page.getByTestId('finance-overview-budgets')).toContainText('Jugendarbeit')
        await expect(page.getByTestId('finance-overview-dues')).toBeVisible()
        await page.context().close()
    })

    /** An expense booked on the giro account lowers the balance the year ends with. */
    test('the treasurer books an expense and the balance moves', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 0)
        const page = await pageOf(browser, request, treasurer)
        const giro = await giroOf(page)
        const purpose = unique('Kabeltrommel')

        await page.goto(`/station/finance/accounts/${giro}`)
        const closing = page.getByTestId('finance-summary-closing')
        await expect(closing).toHaveText(/\d/)
        const before = must(await closing.textContent(), 'the closing balance')
        await page.getByTestId('finance-booking-create').click()
        await page.getByTestId('finance-booking-amount').fill('12,34')
        await page.getByTestId('finance-booking-category').selectOption({label: 'Ausrüstung'})
        await page.getByTestId('finance-booking-payee-kind').selectOption('TEXT')
        await page.getByTestId('finance-booking-payee-name').fill('Baumarkt Musterstadt')
        await page.getByTestId('finance-booking-purpose').fill(purpose)
        await page.getByTestId('finance-booking-submit').click()

        await expect(page.getByTestId('finance-booking-row').filter({hasText: purpose})).toBeVisible()
        await expect(closing).not.toHaveText(before)
        await page.context().close()
    })

    /** Paying the open invoice books it, shows when it was paid and keeps a stamped copy beside the original. */
    test('the treasurer pays the open invoice', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 0)
        const page = await pageOf(browser, request, treasurer)
        const invoices = await getJson<InvoiceView[]>(page, '/finance/invoices')
        const open = must(
            invoices.find(view => view.invoice.status === 'OPEN' && view.invoice.invoiceNumber.endsWith('-117')),
            'the open invoice of the outfitter')

        await page.goto(`/station/finance/invoices/${open.invoice.id}`)
        await page.getByTestId('finance-invoice-pay').click()
        await page.getByTestId('finance-payment-submit').click()

        await expect(page.getByTestId('finance-invoice-paid-line')).toBeVisible()
        await expect(page.getByTestId('finance-invoice-original')).toBeVisible()
        await page.context().close()
    })

    /**
     * Reviewing the bank statement pays the open invoice with the line that matches it and leaves another line
     * out. On the second station, whose open invoice no other story pays.
     */
    test('the treasurer reviews the bank statement', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 1)
        const page = await pageOf(browser, request, treasurer)
        const giro = await giroOf(page)
        const statements = await getJson<{id: number}[]>(page, `/finance/accounts/${giro}/statements`)
        let statement: {id: number} | undefined
        for (const candidate of statements) {
            const view = await getJson<{lines: {line: {purpose: string}}[]}>(page, `/finance/statements/${candidate.id}`)
            if (view.lines.some(entry => entry.line.purpose.includes('-117'))) {
                statement = candidate
                break
            }
        }
        statement = must(statement, 'the statement waiting for review with the outfitter\'s invoice')

        await page.goto(`/station/finance/statements/${statement.id}`)
        const lineId = async (text: string) => {
            const card = page.locator('[data-testid^="finance-statement-line-"]').filter({hasText: text})
            const testId = must(await card.first().getAttribute('data-testid'), `the line ${text}`)
            return testId.replace('finance-statement-line-', '')
        }
        const invoiceLine = await lineId('-117')
        const ignoredLine = await lineId('Spende Sommerfest')
        await page.getByTestId(`finance-statement-action-${invoiceLine}`).selectOption('SETTLE')
        const invoiceChoice = page.getByTestId(`finance-statement-claim-${invoiceLine}`)
        if (await invoiceChoice.evaluate(select => (select as HTMLSelectElement).selectedIndex === 0)) await invoiceChoice.selectOption({index: 1})
        await page.getByTestId(`finance-statement-action-${ignoredLine}`).selectOption('IGNORE')
        await page.getByTestId('finance-statement-confirm').click()

        await expect(page.getByTestId(`finance-statement-outcome-${invoiceLine}`)).toBeVisible()
        await expect(page.getByTestId(`finance-statement-outcome-${ignoredLine}`)).toBeVisible()
        const invoices = await getJson<InvoiceView[]>(page, '/finance/invoices')
        const paid = invoices.find(view => view.invoice.invoiceNumber.endsWith('-117'))
        expect(paid?.invoice.status).toBe('PAID')
        await page.context().close()
    })

    /**
     * A member files a reimbursement with the organisation, with a photo of the receipt, and sees it submitted; they
     * cannot sort it themselves. Whoever sets up the finances assigns it to the youth fund of the giro account, and the
     * fund's bookkeeper approves and pays it, so the member sees it paid.
     */
    test('a reimbursement is filed, assigned to a fund, approved and paid', async ({browser, request}) => {
        const {stationId, member, manager} = await treasury(request, 0)
        const {person: warden} = await fundKeeper(request, stationId)
        const filer = await pageOf(browser, request, member)
        const description = unique('Grillkohle')

        await test.step('the member files it with a receipt', async () => {
            await fileReimbursement(filer, description, '18,50')
        })

        const filed = must(
            (await getJson<Reimbursement[]>(filer, '/finance/reimbursements/mine'))
                .find(entry => entry.description === description),
            'the reimbursement just filed')

        await test.step('the member, who sorts no reimbursements, cannot assign it', async () => {
            await filer.goto('/station/finance/reimbursements')
            await expect(filer.getByTestId('finance-reimbursements-closed')).toBeVisible()
            const assignment = await filer.request.post(`/api/v1/finance/reimbursements/${filed.id}/assignment`, {
                headers: await apiHeaders(filer),
                data: {accountId: 1, fundId: null},
            })
            expect(assignment.ok()).toBe(false)
        })

        const sorter = await pageOf(browser, request, manager)
        await test.step('whoever sets up the finances assigns it to the youth fund', async () => {
            await sorter.goto('/station/finance/reimbursements')
            await sorter.getByTestId(`finance-reimbursement-assign-${filed.id}`).click()
            await sorter.getByTestId('finance-reimbursement-assign-account').selectOption({label: 'Girokonto'})
            await sorter.getByTestId('finance-reimbursement-assign-fund').selectOption({label: 'Jugendkasse'})
            await sorter.getByTestId('finance-reimbursement-assign-submit').click()
            const row = sorter.getByTestId('finance-reimbursements-to-sort').getByTestId('finance-reimbursement-row').filter({hasText: description})
            await expect(row).toContainText('Zugeordnet')
            await expect(sorter.getByTestId(`finance-reimbursement-approve-${filed.id}`)).toHaveCount(0)
        })
        await sorter.context().close()

        const keeper = await pageOf(browser, request, warden)
        await test.step('the fund\'s bookkeeper approves and pays it', async () => {
            await keeper.goto('/station/finance/reimbursements')
            await keeper.getByTestId(`finance-reimbursement-approve-${filed.id}`).click()
            await expect(keeper.getByTestId('finance-reimbursement-approve-account')).toContainText('Jugendkasse')
            await keeper.getByTestId('finance-reimbursement-approve-category').selectOption({label: 'Ausrüstung'})
            await keeper.getByTestId('finance-reimbursement-approve-submit').click()
            await keeper.getByTestId(`finance-reimbursement-pay-${filed.id}`).click()
            await keeper.getByTestId('finance-reimbursement-pay-submit').click()
            await expect(keeper.getByTestId(`finance-reimbursement-pay-${filed.id}`)).toHaveCount(0)
        })
        await keeper.context().close()

        const paid = (await getJson<Reimbursement[]>(filer, '/finance/reimbursements/mine')).find(entry => entry.id === filed.id)
        expect(paid?.status).toBe('PAID')
        await filer.context().close()
    })

    /**
     * A second person sorts and approves a reimbursement: the treasurer files one of their own and is refused
     * assigning it, and the list shows it to them without actions.
     */
    test('the treasurer cannot sort their own reimbursement', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 0)
        const page = await pageOf(browser, request, treasurer)
        const description = unique('Briefmarken')

        await page.goto('/station/finance')
        await page.getByTestId('finance-reimbursement-create').click()
        await page.getByTestId('finance-reimbursement-description').fill(description)
        await page.getByTestId('finance-reimbursement-amount').fill('9,50')
        await page.getByRole('dialog').locator('input[type="file"]').setInputFiles({
            name: 'quittung.png',
            mimeType: 'image/png',
            buffer: RECEIPT_PNG,
        })
        await page.getByTestId('finance-reimbursement-submit').click()
        await expect(page.getByTestId('finance-own-reimbursements')).toContainText(description)

        const own = must(
            (await getJson<Reimbursement[]>(page, '/finance/reimbursements/mine'))
                .find(entry => entry.description === description),
            'the reimbursement just filed')
        const giro = await giroOf(page)
        const assignment = await page.request.post(`/api/v1/finance/reimbursements/${own.id}/assignment`, {
            headers: await apiHeaders(page),
            data: {accountId: giro, fundId: null},
        })

        expect(assignment.status()).toBe(403)
        expect((await assignment.json()).code).toBe('FI-081')
        await page.goto('/station/finance/reimbursements')
        await expect(page.getByTestId(`finance-reimbursement-own-${own.id}`)).toBeVisible()
        await expect(page.getByTestId(`finance-reimbursement-assign-${own.id}`)).toHaveCount(0)
        await page.context().close()
    })

    /**
     * Last year of the giro account is opened again by whoever sets up the finances and closed by the
     * treasurer with the counted balance. The cash auditor reads the account, books nothing on it and gets none of
     * the members' receipts, then downloads the account's year report and the year report of its holder, which covers
     * the giro account and the cash box the auditor both reads.
     */
    test('the treasurer closes last year and the cash auditor takes the account and holder reports', async ({browser, request}) => {
        const {treasurer, auditor, manager} = await treasury(request, 0)
        const keeper = await pageOf(browser, request, treasurer)
        const giro = await giroOf(keeper)
        const lastYear = Number(stationDay().slice(0, 4)) - 1
        const receipts = (await getJson<Reimbursement[]>(keeper, '/finance/reimbursements'))
            .map(entry => entry.invoiceId)
            .filter((id): id is number => id !== null)
        expect(receipts.length).toBeGreaterThan(0)

        const before = await getJson<{closed: boolean}>(keeper, `/finance/accounts/${giro}/years/${lastYear}`)
        if (before.closed) {
            const admin = await pageOf(browser, request, manager)
            const reopened = await admin.request.post(`/api/v1/finance/accounts/${giro}/years/${lastYear}/reopen`, {
                headers: await apiHeaders(admin),
                data: {reason: unique('Beleg nachgereicht')},
            })
            expect(reopened.ok(), `reopening answered ${reopened.status()}: ${await reopened.text()}`).toBe(true)
            await admin.context().close()
        }

        const state = await getJson<{closingCents: number}>(keeper, `/finance/accounts/${giro}/years/${lastYear}`)
        await keeper.goto(`/station/finance/accounts/${giro}?year=${lastYear}`)
        await expect(keeper.getByTestId('finance-year-ready')).toBeVisible()
        await keeper.getByTestId('finance-year-close-open').click()
        await keeper.getByTestId('finance-year-counted').fill(centsAsInput(state.closingCents))
        await keeper.getByTestId('finance-year-close-submit').click()
        await expect(keeper.getByTestId('finance-year-closed')).toBeVisible()
        await keeper.context().close()

        const page = await pageOf(browser, request, auditor)
        await page.goto(`/station/finance/accounts/${giro}?year=${lastYear}`)
        await expect(page.getByTestId('finance-summary-closing')).toBeVisible()
        await expect(page.getByTestId('finance-year-closed')).toBeVisible()
        await expect(page.getByTestId('finance-booking-create')).toHaveCount(0)

        const read = (await getJson<InvoiceView[]>(page, '/finance/invoices')).map(view => view.invoice.id)
        for (const receipt of receipts) expect(read).not.toContain(receipt)

        const report = await downloadOf(page, 'finance-year-report')
        expect(report.head).toBe('%PDF')
        expect(report.name).toContain(String(lastYear))

        const holderReport = await downloadOf(page, 'finance-year-holder-report')
        expect(holderReport.head).toBe('%PDF')
        expect(holderReport.name).toContain('Förderverein')
        expect(holderReport.name).toContain(String(lastYear))
        await page.context().close()
    })

    /**
     * A partner station's member signs up for a shared appointment the youth warden asks a fee for in her fund, as the
     * treasurer runs no appointments. The fee panel lists the sign-up as not billed yet; the treasurer bills the partner station with one collective invoice, which the
     * invoice list marks, and the organiser then sees the sign-up's state on the invoice, without any amount.
     */
    test('the treasurer bills a partner station with a collective invoice and the organiser sees its state', async ({browser, request}) => {
        const {stationId, treasurer, manager} = await treasury(request, 0)
        const {person: partnerPerson} = await partnerBookkeeper(request)
        const organiser = await pageOf(browser, request, manager)
        const start = new Date(Date.now() + 20 * 86_400_000)
        start.setUTCHours(10, 0, 0, 0)
        const eventDate = stationDay(start)
        const created = await organiser.request.post('/api/v1/events', {
            headers: await apiHeaders(organiser),
            data: {
                name: unique('Zeltlager mit Partnern'), description: '', eventType: 'ONE_TIME', startTime: start.toISOString(),
                endTime: new Date(start.getTime() + 3_600_000).toISOString(), requiresRegistration: true, registrationDeadline: null,
            },
        })
        expect(created.status(), await created.text()).toBe(201)
        const eventId = (await created.json()).id as number
        const shared = await organiser.request.put(`/api/v1/events/${eventId}/federation`, {
            headers: await apiHeaders(organiser), data: {scope: 'ALL_PARTNERS', partnerIds: []},
        })
        expect(shared.ok(), await shared.text()).toBe(true)

        const partner = await pageOf(browser, request, partnerPerson)
        const signedUp = await partner.request.post(`/api/v1/federated/${stationId}/events/${eventId}/register`, {
            headers: await apiHeaders(partner), data: {eventDate, memberId: null},
        })
        expect(signedUp.status(), await signedUp.text()).toBe(201)
        expect((await signedUp.json()).status, 'the partner\'s sign-up is accepted right away').toBe('ACCEPTED')
        await partner.context().close()

        const keeper = await pageOf(browser, request, treasurer)
        const categories = await getJson<{id: number; direction: string}[]>(keeper, '/finance/categories')
        const income = must(categories.find(category => category.direction !== 'EXPENSE'), 'a category taking money in')
        const {person: wardenPerson, accountId: giro, fundId} = await fundKeeper(request, stationId)
        const warden = await pageOf(browser, request, wardenPerson)
        const fee = await warden.request.post('/api/v1/finance/dues/plans/event', {
            headers: await apiHeaders(warden),
            data: {accountId: giro, eventId, eventDate, categoryId: income.id, name: unique('Zeltlager'), year: start.getUTCFullYear(),
                amountCents: 4500, dueOn: eventDate, rates: [], membersRaise: false, fundId, partnerAccountId: null},
        })
        expect(fee.status(), await fee.text()).toBe(201)
        const plan = await fee.json() as {id: number}
        await warden.context().close()

        const collectiveIds = async () => (await getJson<{invoice: {id: number}; origin: string}[]>(keeper, '/finance/invoices'))
            .filter(view => view.origin === 'COLLECTIVE')
            .map(view => view.invoice.id)
        const seeded = await collectiveIds()
        await keeper.goto(`/station/events/${eventId}/${eventDate}`)
        const billings = keeper.getByTestId('partner-billings')
        await expect(billings).toContainText('Nicht abgerechnet')
        await keeper.locator(`[data-testid^="partner-billing-bill-${plan.id}-"]`).click()
        await keeper.getByTestId('collective-invoice-due').fill(stationDayAhead(14))
        await keeper.getByTestId('collective-invoice-address').fill('Wehrstraße 3\n12346 Nachbarort')
        await keeper.getByTestId('collective-invoice-email').fill('kasse@partner.example')
        await keeper.getByTestId('collective-invoice-issue').click()
        await expect(billings).toContainText('Sammelrechnung offen')

        const collective = must((await collectiveIds()).find(id => !seeded.includes(id)), 'the collective invoice just issued')
        await keeper.goto('/station/finance/invoices#OUTGOING')
        await expect(keeper.getByTestId(`finance-invoice-origin-${collective}`)).toHaveText('Sammelrechnung')
        await keeper.context().close()

        const payments = await getJson<{partners: {registrationId: number; state: string}[]}>(organiser, `/events/${eventId}/dates/${eventDate}/payments`)
        expect(payments.partners.map(payment => payment.state)).toEqual(['OPEN'])
        await organiser.goto(`/station/events/${eventId}/${eventDate}#registrations`)
        await expect(organiser.locator('[data-testid^="partner-sign-up-payment-"]').first()).toHaveText('Sammelrechnung offen')
        await organiser.context().close()
    })

    /** Whoever sets up the finances without a role on an account sees the accounts in the setup but no money. */
    test('the finance manager sees the setup but no money', async ({browser, request}) => {
        const {manager} = await treasury(request, 0)
        const page = await pageOf(browser, request, manager)

        await page.goto('/station/finance/setup')
        await expect(page.getByText('Girokonto').first()).toBeVisible()
        await expect(page.getByText('Barkasse').first()).toBeVisible()

        expect(await getJson<ReadableAccount[]>(page, '/finance/accounts')).toEqual([])
        await page.goto('/station/finance')
        await expect(page.getByTestId('finance-own-reimbursements')).toBeVisible()
        await expect(page.getByTestId('finance-overview-accounts')).toHaveCount(0)
        await page.context().close()
    })

    /**
     * Dues the treasurer issues an invoice for are paid by a transfer: the statement line carrying their reference is
     * booked on import, which settles the dues and with them their invoice, whose file the treasurer then downloads as
     * it was issued.
     */
    test('dues paid by transfer settle their invoice from the statement', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 0)
        const page = await pageOf(browser, request, treasurer)
        const giro = await giroOf(page)
        const items = await getJson<OpenItem[]>(page, `/finance/accounts/${giro}/claims`)
        let invoiceId: number | null = null
        let dues: OpenItem | undefined
        for (const item of items.filter(open => open.kind === 'DUES' && open.paidCents === 0)) {
            const issued = await page.request.post(`/api/v1/finance/dues/entries/${item.duesEntryId}/invoice`, {
                headers: await apiHeaders(page),
                data: {issuedOn: null, dueDate: stationDayAhead(14), address: 'Musterweg 1, 12345 Musterstadt', email: null},
            })
            if (!issued.ok()) continue
            invoiceId = (await issued.json() as {invoiceId: number}).invoiceId
            dues = item
            break
        }
        const billed = must(dues, 'open dues an invoice could be issued for')
        const billing = {invoice: {id: must(invoiceId, 'the issued invoice')}}

        const read = await readStatement(page, giro, [{cents: billed.amountCents, purpose: billed.purpose, name: billed.partyName}])
        await page.goto(`/station/finance/statements/${read.statement.id}`)
        await expect(page.locator('[data-testid^="finance-statement-by-reference-"]').first()).toBeVisible()

        await page.goto(`/station/finance/invoices/${billing.invoice.id}`)
        await expect(page.getByTestId('finance-invoice-paid-line')).toBeVisible()
        const download = page.waitForEvent('download')
        await page.getByTestId('finance-invoice-download').click()
        const file = await download
        expect(file.suggestedFilename()).toMatch(/\.pdf$/)
        await page.context().close()
    })

    /**
     * A partner station collects its camp on a fund shared with it: the keeping station holds the camp fees as open
     * items, a statement line carrying one's reference is booked there on import, and the partner station sees its
     * member's camp fee paid.
     */
    test('a partner collects on a shared fund and the payment is reported back', async ({browser, request}) => {
        let keeper: DemoAccount | null = null
        let giro = 0
        let copy: OpenItem | undefined
        for (const place of [0, 1]) {
            const {treasurer} = await treasury(request, place)
            const page = await pageOf(browser, request, treasurer)
            const account = await giroOf(page)
            const items = await getJson<OpenItem[]>(page, `/finance/accounts/${account}/claims`)
            copy = items.find(item => item.kind === 'PARTNER' && item.paidCents === 0)
            await page.context().close()
            if (copy) {
                keeper = treasurer
                giro = account
                break
            }
        }
        const open = must(copy, 'an open camp fee a partner station collects')
        const {person, account} = await partnerBookkeeper(request)
        const partnerPage = await pageOf(browser, request, person)
        const campPaid = async (on: Page) => {
            const plans = await getJson<{id: number; name: string; paidCount: number}[]>(on, '/finance/dues/plans')
            return plans.filter(plan => plan.name.startsWith('Zeltlager')).reduce((sum, plan) => sum + plan.paidCount, 0)
        }
        const paidBefore = await campPaid(partnerPage)
        const page = await pageOf(browser, request, must(keeper, 'the keeping treasurer'))
        await page.goto(`/station/finance/accounts/${giro}`)
        await expect(page.getByTestId(`finance-claim-${open.claimId}`)).toBeVisible()

        await readStatement(page, giro, [{cents: open.amountCents, purpose: open.purpose, name: 'Familie Weber'}])
        const after = await getJson<OpenItem[]>(page, `/finance/accounts/${giro}/claims`)
        expect(after.find(item => item.claimId === open.claimId)).toBeUndefined()
        await page.context().close()

        await expect.poll(async () => campPaid(partnerPage), {message: `the camp fees of ${account.accountUid} reported paid`})
            .toBe(paidBefore + 1)
        await partnerPage.context().close()
    })

    /**
     * A booking corrected and then removed by mistake: its history shows who changed its purpose, and once removed it
     * leaves a gap in the numbering that shows its number, who removed it and its old content.
     */
    test('a removed booking leaves a gap and the history shows who changed what', async ({browser, request}) => {
        const {treasurer} = await treasury(request, 0)
        const page = await pageOf(browser, request, treasurer)
        const giro = await giroOf(page)
        const categories = await getJson<{id: number; direction: string}[]>(page, '/finance/categories')
        const expense = must(categories.find(category => category.direction === 'EXPENSE'), 'a category of expenses')
        const draft = (purpose: string) => ({bookedOn: stationDay(), amountCents: -990, categoryId: expense.id, counterpartyId: null,
            memberId: null, counterpartyName: null, purpose, fundId: null})
        const first = unique('Gebucht')
        const corrected = unique('Doppelt gebucht')
        const created = await page.request.post(`/api/v1/finance/accounts/${giro}/bookings`, {headers: await apiHeaders(page), data: draft(first)})
        expect(created.ok(), `the booking answered ${created.status()}`).toBe(true)
        const booking = await created.json() as {id: number; number: number}
        const changed = await page.request.put(`/api/v1/finance/bookings/${booking.id}`, {headers: await apiHeaders(page), data: draft(corrected)})
        expect(changed.ok(), `the change answered ${changed.status()}`).toBe(true)

        await page.goto(`/station/finance/accounts/${giro}`)
        await page.getByTestId(`finance-history-BOOKING-${booking.id}-trigger`).click()
        const history = page.getByTestId(`finance-history-BOOKING-${booking.id}`)
        await expect(history).toContainText(corrected)
        await expect(history).toContainText(treasurer.firstName)
        await page.keyboard.press('Escape')
        await page.getByTestId(`finance-booking-menu-${booking.id}-trigger`).click()
        await page.getByTestId(`finance-booking-remove-${booking.id}`).click()
        await page.getByTestId('finance-booking-remove-confirm').click()

        const gap = page.getByTestId(`finance-booking-gap-${booking.number}`)
        await expect(gap).toBeVisible()
        await expect(gap).toContainText(treasurer.firstName)
        await page.getByTestId(`finance-booking-gap-content-${booking.number}-trigger`).click()
        await expect(page.getByTestId(`finance-booking-gap-content-${booking.number}`)).toContainText(corrected)
        await page.context().close()
    })

    /**
     * The bookkeeper of the youth fund alone issues an invoice within the fund, finds it marked as issued among the
     * outgoing invoices with its document, takes in a first part of the money and then the rest, and the invoice ends
     * up paid.
     */
    test('a fund\'s bookkeeper issues an invoice, takes a part payment and then the rest', async ({browser, request}) => {
        const {person, accountId, fundId} = await fundKeeper(request)
        const page = await pageOf(browser, request, person)
        const categories = await getJson<{id: number; direction: string}[]>(page, '/finance/categories')
        const income = must(categories.find(category => category.direction !== 'EXPENSE'), 'a category taking money in')
        const issued = await page.request.post('/api/v1/finance/documents/invoices', {
            headers: await apiHeaders(page),
            data: {
                accountId, categoryId: income.id, fundId, purpose: unique('Zeltverleih'), issuedOn: stationDay(), dueDate: stationDayAhead(14),
                recipient: {memberId: null, counterpartyId: null, name: 'Freiwillige Feuerwehr Nachbarort', address: 'Wehrstraße 3\n12346 Nachbarort', email: null},
                positions: [{text: 'Zelt', quantity: 2, unit: 'Stück', unitPriceCents: 2500, vatRate: 0}],
            },
        })
        expect(issued.ok(), `issuing answered ${issued.status()}: ${await issued.text()}`).toBe(true)
        const document = await issued.json() as {reference: string; invoiceId: number}

        await page.goto('/station/finance/invoices#OUTGOING')
        await expect(page.getByTestId(`finance-invoice-origin-${document.invoiceId}`)).toHaveText('Ausgestellt')

        const items = await getJson<OpenItem[]>(page, `/finance/accounts/${accountId}/claims?fundId=${fundId}`)
        const item = must(items.find(open => open.invoiceId === document.invoiceId), 'the invoice among the open items')
        const part = await page.request.post(`/api/v1/finance/accounts/${accountId}/claims/${item.claimId}/payments`, {
            headers: await apiHeaders(page),
            data: {paidOn: stationDay(), amountCents: 2000, purpose: null},
        })
        expect(part.ok(), `the part payment answered ${part.status()}`).toBe(true)

        await page.goto(`/station/finance/invoices/${document.invoiceId}`)
        await expect(page.getByTestId('finance-invoice-document')).toContainText(document.reference)
        await page.getByTestId('finance-invoice-pay').click()
        await page.getByTestId('finance-payment-submit').click()
        await expect(page.getByTestId('finance-invoice-paid-line')).toBeVisible()
        const after = await getJson<OpenItem[]>(page, `/finance/accounts/${accountId}/claims?fundId=${fundId}`)
        expect(after.find(open => open.claimId === item.claimId)).toBeUndefined()
        await page.context().close()
    })

    /** The partner station's bookkeeper opens the shared giro account at their own station and sees its bookings. */
    test('a partner bookkeeper keeps the books of the shared account', async ({browser, request}) => {
        const {person, account} = await partnerBookkeeper(request)
        const page = await pageOf(browser, request, person)

        await page.goto('/station/finance/accounts')
        await expect(page.getByTestId(`finance-partner-account-${account.accountUid}`)).toBeVisible()
        await page.goto(`/station/finance/partners/${account.stationUid}/accounts/${account.accountUid}`)

        await expect(page.getByTestId('finance-summary-closing')).toBeVisible()
        await expect(page.getByTestId('finance-booking-row').first()).toBeVisible()
        await page.context().close()
    })

    /**
     * A member leaves while a reimbursement of theirs still runs. Marking them former shows the running reimbursement
     * as a warning with its amount to whoever sorts reimbursements, and does not refuse. The treasurers hear of it,
     * and the reimbursement is still assigned, approved and paid after the member has gone.
     */
    test('a member leaves with a running reimbursement, which is still paid', async ({browser, request}) => {
        const {manager, treasurer} = await treasury(request, 0)
        const office = await pageOf(browser, request, manager)
        const {surname, id: memberId} = await createIdentifiedMember(office)
        await grant(office, memberId, ['LOGIN', 'USER', 'FINANCE_REIMBURSE'])
        const {loginName, password} = await handedOver(office)
        const leaver = await firstSignIn(browser, loginName, password)
        const description = unique('Abschiedsgeschenk')

        await test.step('the member files a reimbursement', async () => {
            await fileReimbursement(leaver, description, '18,50')
        })
        const filed = must(
            (await getJson<Reimbursement[]>(leaver, '/finance/reimbursements/mine'))
                .find(entry => entry.description === description),
            'the reimbursement just filed')
        await leaver.context().close()

        await test.step('marking the member former warns of the running reimbursement and goes ahead', async () => {
            await office.goto(`/station/members/detail/${memberId}`)
            await office.getByRole('button', {name: 'Als ehemalig markieren'}).first().click()
            const dialog = office.getByRole('dialog')
            const open = dialog.getByTestId('former-open-points')
            await expect(open).toContainText('Laufende Erstattungen: 1')
            await expect(open).toContainText('18,50')
            await dialog.getByRole('button', {name: 'Als ehemalig markieren'}).click()
            await expect(office.getByRole('button', {name: 'Als ehemalig markieren'})).toHaveCount(0)
        })

        const keeper = await pageOf(browser, request, treasurer)
        await test.step('the treasurer hears that the member left with something open', async () => {
            await expect.poll(async () => {
                const notices = await getJson<{type: string; params: Record<string, string>}[]>(keeper, '/notifications')
                return notices.some(notice => notice.type === 'FINANCE_MEMBER_LEFT'
                    && (notice.params.memberName ?? '').includes(surname))
            }).toBe(true)
        })

        await test.step('the reimbursement is still assigned, approved and paid', async () => {
            const giro = await giroOf(keeper)
            const assigned = await office.request.post(`/api/v1/finance/reimbursements/${filed.id}/assignment`, {
                headers: await apiHeaders(office),
                data: {accountId: giro, fundId: null},
            })
            expect(assigned.ok(), `the assignment answered ${assigned.status()}`).toBe(true)
            await keeper.goto('/station/finance/reimbursements')
            await keeper.getByTestId(`finance-reimbursement-approve-${filed.id}`).click()
            await keeper.getByTestId('finance-reimbursement-approve-category').selectOption({label: 'Ausrüstung'})
            await keeper.getByTestId('finance-reimbursement-approve-submit').click()
            await keeper.getByTestId(`finance-reimbursement-pay-${filed.id}`).click()
            await keeper.getByTestId('finance-reimbursement-pay-submit').click()
            await expect(keeper.getByTestId(`finance-reimbursement-pay-${filed.id}`)).toHaveCount(0)
        })
        await keeper.context().close()
        await office.context().close()
    })
})
