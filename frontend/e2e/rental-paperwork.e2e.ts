/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {APIRequestContext, APIResponse, Browser, Page} from '@playwright/test'
import {apiHeaders, demoAccounts, expect, freshStepUpProof, otherStationManager, pageAsThrowaway, test} from './fixtures/auth'
import type {DemoAccount} from './fixtures/auth'
import {cast} from './fixtures/cast'
import {demoSignIn, sessionHeaders} from './fixtures/session'
import {drawSignature} from './fixtures/signing'
import {stationDayAhead} from './fixtures/stationDay'
import {unique} from './fixtures/unique'

/** How many tables the station rents out. */
const TABLES = 3
/** How many of them the guest asks for. */
const ASKED = 2

/** What the story set up at the manager's station, and how to take it back. */
interface Paperwork {
    stationUid: string
    inventoryId: number
    tables: string
    /** Brings a loan the story made to an end when the story closes: declined while open, returned once lent. */
    endLoan(loanId: number): void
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

/**
 * Somebody who runs a station of their own that no other rental story touches, and who proves themself with the seeded
 * password. The shared manager's station keeps the books the finance stories work on, the partner manager's station is
 * the one the public rental story opens, and both managers prove themselves with an authenticator code that counts once
 * per period, so a story asking for one at the same moment as another story refuses the other.
 */
async function quietStationManager(request: APIRequestContext): Promise<DemoAccount> {
    const {manager} = await cast()
    const partner = await otherStationManager(request, manager.stationId, manager.email)
    const taken = new Set([manager.stationId, partner.stationId])
    for (const account of await demoAccounts(request)) {
        const runsIt = account.permissions.includes('STATION_ADMINISTRATOR') || account.permissions.includes('STATION_MANAGER')
        if (!account.email || !account.stationId || !runsIt || taken.has(account.stationId)) continue
        const session = await demoSignIn(request, account.email)
        const status = await request.get('/api/v1/account/2fa/status', {headers: sessionHeaders(session, account.stationId)})
        if (status.ok() && !(await status.json()).enrolled) return account
    }
    throw new Error('No station of its own has a manager who proves themself with the password')
}

/**
 * Sets the manager's station up to rent tables to guests with all the paperwork. It is a station no other rental
 * story opens, since they change the same rental settings and a request form asks for a billing address only while
 * the station invoices: a mail provider sending to the local mail catcher where the station has none, the public
 * rental open with a public price on the story's own tables, an account of the story's own that the manager keeps the
 * books of, an income category, the invoices of loans booked there, an invoice template where the station has none,
 * and a rental agreement template with a signature line for the borrower that has to be signed before the gear is
 * handed out.
 *
 * <p>Every change is noted with its undo as soon as it is made. An account or a category that carries an invoice by
 * the end cannot be removed, since the finances keep what was issued; those are archived instead.
 */
async function openPaperwork(manager: Page): Promise<Paperwork> {
    const headers = await apiHeaders(manager)
    const stationUid = headers['X-Station-Id']
    expect(stationUid, 'the manager works at a station').toBeTruthy()
    const undos: (() => Promise<void>)[] = []

    /** Removes something, or archives it where the finances keep it for what was recorded on it. */
    async function removedOrArchived(what: string, remove: () => Promise<APIResponse>, archive: () => Promise<APIResponse>) {
        if ((await remove()).ok()) return
        await checked(`${what} is archived`, archive())
    }

    try {
        const providers = await (await checked('the station\'s mail providers are read',
            manager.request.get('/api/v1/station/manage/mail/providers', {headers}))).json() as unknown[]
        if (providers.length === 0) {
            await freshStepUpProof(manager)
            await checked('the station sends through the local mail catcher', manager.request.put('/api/v1/station/manage/mail/providers', {
                headers,
                data: [{
                    provider: 'SMTP', providerName: 'Lokaler Mailfänger', providerUrl: '', smtpHost: 'localhost', smtpPort: 1025,
                    smtpUser: 'demo', smtpPassword: 'demo', smtpEncryption: 'NONE', apiKey: '', senderAddress: 'post@verleih.local',
                    senderName: 'Verleih', attempts: 1, dailySendLimit: 200, deliveryWebhookUrl: '',
                }],
            }))
            undos.push(async () => {
                await freshStepUpProof(manager)
                await checked('the mail settings are cleared again',
                    manager.request.delete('/api/v1/station/manage/mail', {headers}))
            })
        }

        const read = await checked('the rental settings are read', manager.request.get('/api/v1/lending/rental/settings', {headers}))
        const {stationId: _station, ...settings} = (await read.json()).settings
        await checked('the rental opens', manager.request.put('/api/v1/lending/rental/settings', {
            headers,
            data: {...settings, enabled: true, termsText: 'Bitte sauber und pünktlich zurückbringen.', noticeDays: 0},
        }))
        undos.push(async () => {
            await checked('the rental settings are put back',
                manager.request.put('/api/v1/lending/rental/settings', {headers, data: settings}))
        })

        const tables = unique('Biertische')
        const made = await checked('the station keeps an inventory of tables', manager.request.post('/api/v1/inventories', {
            headers,
            data: {name: tables, inventoryType: 'INTERNAL', hasSizes: false, homogeneous: true},
        }))
        const inventoryId: number = (await made.json()).id
        undos.push(async () => {
            await checked('the tables are removed', manager.request.delete(`/api/v1/inventories/${inventoryId}`, {headers}))
        })
        for (let index = 1; index <= TABLES; index++) {
            await checked(`table ${index} is recorded`, manager.request.post(`/api/v1/inventories/${inventoryId}/items`,
                {headers, data: {internalId: `${tables}-${index}`, name: `Tisch ${index}`}}))
        }
        await checked('the tables are offered to the public', manager.request.put(
            `/api/v1/lending/shares/inventory/${inventoryId}?audience=PUBLIC`,
            {headers, data: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}}))
        await checked('the tables carry a public price', manager.request.put(
            `/api/v1/lending/terms/inventory/${inventoryId}?audience=PUBLIC`,
            {headers, data: {rentalCents: 800, priceNote: null, maxPerRequest: 10, position: null}}))

        const session = await checked('the manager reads their session', manager.request.get('/api/v1/session', {headers}))
        const memberId: number = (await session.json()).member.id

        await freshStepUpProof(manager)
        const holder = await checked('the story\'s holder is set up', manager.request.post('/api/v1/finance/holders', {
            headers,
            data: {name: unique('Verleih e. V.'), address: 'Hauptstraße 1\n12345 Musterstadt', vatLiable: false, vatNote: 'Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.'},
        }))
        const holderId: number = (await holder.json()).id
        undos.push(async () => {
            const removed = await manager.request.delete(`/api/v1/finance/holders/${holderId}`, {headers})
            expect([200, 204, 409].includes(removed.status()), `the holder is removed or kept for its account (${removed.status()})`).toBeTruthy()
        })

        const account = await checked('the story\'s account is set up', manager.request.post('/api/v1/finance/setup/accounts', {
            headers,
            data: {
                holderId,
                name: unique('Verleihkonto'),
                kind: 'BANK',
                iban: 'DE89370400440532013000',
                bic: 'COBADEFFXXX',
                bankName: 'Musterbank',
                bookkeepers: {groupIds: [], memberIds: [memberId], tagIds: [], userTypes: [], mode: 'OR'},
                viewers: null,
                openToMembers: false,
            },
        }))
        const accountId: number = (await account.json()).account.id
        undos.push(() => removedOrArchived('the story\'s account',
            () => manager.request.delete(`/api/v1/finance/setup/accounts/${accountId}`, {headers}),
            () => manager.request.put(`/api/v1/finance/setup/accounts/${accountId}/archived`, {headers, data: {archived: true}})))

        const category = await checked('an income category is set up', manager.request.post('/api/v1/finance/categories', {
            headers,
            data: {name: unique('Vermietung'), direction: 'INCOME', donation: false, parentId: null, receiptKind: null},
        }))
        const categoryId: number = (await category.json()).id
        undos.push(() => removedOrArchived('the income category',
            () => manager.request.delete(`/api/v1/finance/categories/${categoryId}`, {headers}),
            () => manager.request.put(`/api/v1/finance/categories/${categoryId}/archived`, {headers, data: {archived: true}})))

        const choices = await checked('the funds to invoice on are read', manager.request.get('/api/v1/lending/invoicing', {headers}))
        const before = (await choices.json()) as {setting: {accountId: number; fundId: number; categoryId: number} | null; funds: {accountId: number; fundId: number}[]}
        const fund = before.funds.find(choice => choice.accountId === accountId)
        expect(fund, 'the story\'s account has a fund the manager keeps the books of').toBeTruthy()
        await checked('loan invoices go to the story\'s account', manager.request.put('/api/v1/lending/invoicing', {
            headers, data: {accountId, fundId: fund!.fundId, categoryId},
        }))
        undos.push(async () => {
            if (before.setting) {
                await checked('the invoicing is put back', manager.request.put('/api/v1/lending/invoicing', {
                    headers, data: {accountId: before.setting.accountId, fundId: before.setting.fundId, categoryId: before.setting.categoryId},
                }))
            } else {
                await checked('the invoicing is stopped again', manager.request.delete('/api/v1/lending/invoicing', {headers}))
            }
        })

        const templates = await (await checked('the station\'s templates are read', manager.request.get('/api/v1/document-templates', {headers}))).json() as {items?: {financeKind?: string}[]}
        if (!(templates.items ?? []).some(item => item.financeKind === 'INVOICE')) {
            const invoiceTemplate = await checked('an invoice template is made', manager.request.post('/api/v1/document-templates', {
                headers,
                data: {
                    name: unique('Rechnung'),
                    kind: 'LETTER',
                    financeKind: 'INVOICE',
                    body: [
                        {sortOrder: 0, cells: [{sortOrder: 0, widthPercent: 100, contentType: 'MARKDOWN', content: 'Rechnung {{finance.number}} vom {{finance.date}} an {{finance.recipientName}} für die Ausleihe'}]},
                        {sortOrder: 1, cells: [{sortOrder: 0, widthPercent: 100, contentType: 'FINANCE_POSITIONS', content: ''}]},
                    ],
                },
            }))
            const invoiceTemplateId: number = (await invoiceTemplate.json()).id
            undos.push(async () => {
                await checked('the invoice template is archived', manager.request.post(`/api/v1/document-templates/${invoiceTemplateId}/archive`, {headers}))
            })
        }

        const template = await checked('a rental agreement template is made', manager.request.post('/api/v1/document-templates', {
            headers,
            data: {
                name: unique('Mietvertrag'),
                kind: 'LETTER',
                financeKind: 'RENTAL_AGREEMENT',
                body: [
                    {sortOrder: 0, cells: [{sortOrder: 0, widthPercent: 100, contentType: 'MARKDOWN', content: '{{loan.borrowerName}} mietet {{loan.lines}} für {{loan.period}}. Die Gegenstände werden pfleglich behandelt.'}]},
                    {sortOrder: 1, cells: [{sortOrder: 0, widthPercent: 100, contentType: 'SIGNATURE', content: 'Ausleihende Person', config: {signer: 'BORROWER'}}]},
                ],
            },
        }))
        const templateId: number = (await template.json()).id
        undos.push(async () => {
            await checked('the agreement template is archived', manager.request.post(`/api/v1/document-templates/${templateId}/archive`, {headers}))
        })

        const agreementBefore = await (await checked('the agreement settings are read',
            manager.request.get('/api/v1/lending/rental/agreement', {headers}))).json() as {templateId: number | null; signedBeforeHandout: boolean}
        await checked('guest loans are signed before the handout', manager.request.put('/api/v1/lending/rental/agreement', {
            headers, data: {templateId, signedBeforeHandout: true},
        }))
        undos.push(async () => {
            await checked('the agreement settings are put back', manager.request.put('/api/v1/lending/rental/agreement', {
                headers, data: {templateId: agreementBefore.templateId, signedBeforeHandout: agreementBefore.signedBeforeHandout},
            }))
        })

        return {
            stationUid: stationUid!,
            inventoryId,
            tables,
            endLoan: loanId => undos.push(async () => {
                const loan = await checked('the story\'s loan is read', manager.request.get(`/api/v1/lending/requests/${loanId}`, {headers}))
                const status = (await loan.json()).request?.request?.status
                if (status === 'REQUESTED' || status === 'APPROVED') {
                    await checked('the story\'s loan is declined', manager.request.post(`/api/v1/lending/requests/${loanId}/decline`,
                        {headers, data: {reason: 'Nur ein Test'}}))
                }
                if (status === 'LENT') {
                    const pieces = await (await checked('the lent tables are listed',
                        manager.request.get(`/api/v1/lending/requests/${loanId}/return-check`, {headers}))).json() as {itemId: number}[]
                    await checked('the tables come back', manager.request.post(`/api/v1/lending/requests/${loanId}/return-check`, {
                        headers, data: {pieces: pieces.map(piece => ({itemId: piece.itemId, state: 'OK', comment: null}))},
                    }))
                }
            }),
            close: () => undoAll(undos),
        }
    } catch (error) {
        await undoAll(undos).catch(() => undefined)
        throw error
    }
}

/** An answer of the API that went through, failing the story with what it was and why where it did not. */
async function checked(what: string, answer: Promise<APIResponse>): Promise<APIResponse> {
    const response = await answer
    expect(response.ok(), `${what} (${response.status()} ${await response.text()})`).toBeTruthy()
    return response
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

/** A visitor of the public pages with nobody signed in, who has accepted the browser storage. */
async function guestPage(browser: Browser): Promise<Page> {
    const context = await browser.newContext()
    const page = await context.newPage()
    await page.addInitScript(() => window.localStorage.setItem('storage_consent', 'accepted'))
    return page
}

/** The guest puts tables on their list, takes the next free day and sends the request with their billing address. */
async function requestTables(guest: Page, paperwork: Paperwork, name: string, mail: string): Promise<void> {
    await guest.goto(`/public/org/${paperwork.stationUid}/rental/${paperwork.inventoryId}`)
    const stepper = guest.getByRole('group', {name: /Anzahl/}).first()
    await stepper.getByRole('spinbutton').fill(String(ASKED))
    await stepper.getByRole('spinbutton').press('Tab')
    await guest.getByTestId('lending-cart-add').first().click()
    await expect(guest.getByTestId('lending-row-in-cart').first(), 'the tables are on the list').toBeVisible()

    await guest.goto(`/public/org/${paperwork.stationUid}/rental/list`)
    await guest.getByTestId('lending-list-next-free').click()
    await expect(guest.getByTestId('public-rental-estimate'), 'a day is taken and the price shows').toBeVisible()
    const form = guest.getByTestId('rental-request-form')
    await form.getByTestId('rental-request-name').fill(name)
    await form.getByTestId('rental-request-mail').fill(mail)
    await form.getByTestId('rental-request-occasion').fill('Gartenfest')
    await form.getByTestId('rental-request-billing-address').fill(`${name}\nGartenweg 2\n12345 Musterstadt`)
    await form.getByTestId('rental-request-consent').check()
    await form.getByTestId('rental-request-send').click()
    await expect(guest.getByTestId('rental-request-sent'), 'the request is taken').toBeVisible()
}

test.describe('Rental paperwork', () => {
    test.describe.configure({mode: 'serial'})

    /**
     * A guest rents tables and the station handles the paperwork: the guest confirms by mail, the manager approves
     * and adjusts the charges taken over from the price, handing out waits for the rental agreement, which the guest
     * signs on their link page, and once the tables are out the manager issues and sends the invoice, which the
     * guest finds on their page with a payment code.
     */
    test('a guest signs the rental agreement by link, gets the tables and finds the invoice with its payment code',
        async ({browser, request}) => {
            test.setTimeout(240_000)
            const manager = await pageAsThrowaway(browser, request, [], await quietStationManager(request))
            const paperwork = await openPaperwork(manager)
            const guest = await guestPage(browser)
            const name = unique('Gast')
            const mail = `${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}@example.org`
            try {
                await requestTables(guest, paperwork, name, mail)
                const link = await manageLinkFor(guest, mail)
                await guest.goto(link)
                await guest.getByTestId('rental-confirm').click()
                await expect(guest.getByTestId('rental-manage-summary'), 'the request reaches the station').toContainText('Angefragt')

                await manager.goto('/org/inventory/lending')
                const waiting = manager.getByTestId('lending-overview-lend').getByTestId('lending-overview-row').filter({hasText: name})
                await waiting.getByRole('link').first().click()
                await manager.waitForURL(/\/org\/inventory\/lending\/request\/\d+/)
                const loanId = Number(manager.url().match(/request\/(\d+)/)?.[1])
                paperwork.endLoan(loanId)
                await manager.getByRole('button', {name: 'Genehmigen'}).click()
                await expect(manager.getByText('Genehmigt').first(), 'the station approves it').toBeVisible()

                await manager.reload()
                const charges = manager.getByTestId('loan-charges')
                const charge = charges.getByTestId('invoice-position-row').first()
                await expect(charge.getByTestId('invoice-position-text'), 'the price became the first charge').toHaveValue(new RegExp(paperwork.tables))
                await charge.getByTestId('invoice-position-quantity').fill('1')
                await charge.getByTestId('invoice-position-price').fill('25,00')
                await charge.getByTestId('invoice-position-price').press('Tab')
                const chargesSaved = manager.waitForResponse(response =>
                    response.url().endsWith(`/api/v1/lending/requests/${loanId}/charges`) && response.request().method() === 'PUT')
                await charges.getByTestId('loan-charges-save').click()
                expect((await chargesSaved).ok(), 'the changed charge is kept').toBeTruthy()

                await expect(manager.getByTestId('lending-agreement-required'), 'the agreement waits for the guest').toBeVisible()
                await manager.getByRole('button', {name: 'Ausgeben'}).click()
                await expect(manager.getByText('Der Mietvertrag muss unterschrieben sein').first(),
                    'handing out waits for the signature').toBeVisible()

                await guest.goto(link)
                const agreement = guest.getByTestId('rental-manage-agreement')
                await expect(agreement.getByTestId('rental-agreement-required'), 'the guest sees the agreement to sign').toBeVisible()
                await agreement.getByTestId('rental-agreement-confirm').check()
                await agreement.getByTestId('rental-agreement-name').fill(name)
                await guest.getByTestId('signature-canvas').scrollIntoViewIfNeeded()
                await drawSignature(guest)
                await agreement.getByTestId('rental-agreement-sign').click()
                await expect(agreement.getByTestId('rental-agreement-signed'), 'the guest has signed').toBeVisible()

                await manager.reload()
                await expect(manager.getByTestId('lending-agreement-signed'), 'the station sees the signature').toBeVisible()
                await expect(manager.getByTestId('lending-agreement-way')).toContainText('Per Link')
                const handedOut = manager.waitForResponse(response =>
                    response.url().includes(`/api/v1/lending/requests/${loanId}/`) && response.url().endsWith('/lent')
                    && response.request().method() === 'POST')
                const cardReloaded = manager.waitForResponse(response =>
                    response.url().endsWith(`/api/v1/lending/requests/${loanId}/invoice`) && response.request().method() === 'GET')
                await manager.getByRole('button', {name: 'Ausgeben'}).click()
                expect((await handedOut).ok(), 'the tables are handed out').toBeTruthy()
                await cardReloaded
                await expect(manager.getByText('Ausgeliehen').first(), 'the loan shows as handed out').toBeVisible()

                const invoice = manager.getByTestId('loan-invoice')
                const issued = manager.waitForResponse(response =>
                    response.url().endsWith(`/api/v1/lending/requests/${loanId}/invoice`) && response.request().method() === 'POST')
                await invoice.getByTestId('loan-invoice-issue').click()
                const issuedAnswer = await issued
                expect(issuedAnswer.ok(), `the invoice is issued (${await issuedAnswer.text()})`).toBeTruthy()
                await expect(invoice.getByTestId('loan-invoice-current'), 'the invoice is issued from the charges').toContainText('25,00')
                const sent = manager.waitForResponse(response =>
                    response.url().endsWith(`/api/v1/lending/requests/${loanId}/invoice/sent`) && response.request().method() === 'POST')
                await invoice.getByTestId('loan-invoice-send').click()
                expect((await sent).ok(), 'the invoice is mailed to the guest').toBeTruthy()

                await guest.goto(link)
                const bill = guest.getByTestId('borrower-invoice')
                await expect(bill, 'the guest finds the invoice').toContainText('25,00')
                await expect(bill.getByTestId('borrower-invoice-open'), 'with the amount still open').toBeVisible()
                const code = bill.getByTestId('borrower-invoice-code')
                await expect(code, 'and a payment code to scan').toBeVisible()
                await expect.poll(() => code.evaluate(image => (image as HTMLImageElement).naturalWidth), 'the payment code is drawn').toBeGreaterThan(0)
            } finally {
                await guest.context().close()
                await paperwork.close()
                await manager.context().close()
            }
        })

    test('a manager loads the rental agreement from the library and a guest loan draws it with a mark on the overview',
        async ({browser, request}) => {
            test.setTimeout(180_000)
            const manager = await pageAsThrowaway(browser, request, [], await quietStationManager(request))
            const paperwork = await openPaperwork(manager)
            const headers = await apiHeaders(manager)
            let templateId: number | null = null
            try {
                await manager.goto('/org/documents/templates')
                await manager.getByTestId('template-library-open').click()
                await manager.getByTestId('template-library-entry').filter({hasText: 'Mietvertrag'}).click()
                await expect(manager.getByTestId('generated-preview'), 'the entry is drawn with sample data').toBeVisible()
                await manager.getByTestId('template-library-load').click()
                await manager.waitForURL(/\/org\/documents\/templates\/\d+/)
                templateId = Number(manager.url().match(/templates\/(\d+)/)?.[1])
                await manager.getByRole('tab', {name: 'Brief'}).click()
                await expect(manager.getByTestId('loan-lines-cell'), 'the copy lists the items of a loan as a table').toBeVisible()

                const chosen = await manager.request.put('/api/v1/lending/rental/agreement', {
                    headers, data: {templateId, signedBeforeHandout: true},
                })
                expect(chosen.ok(), `the library's agreement is chosen (${await chosen.text()})`).toBeTruthy()

                const name = unique('Bibliotheksgast')
                const made = await manager.request.post('/api/v1/lending/guest-loans', {headers, data: {
                    name,
                    mail: `${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}@example.org`,
                    phone: '0171 1234',
                    dateFrom: stationDayAhead(30),
                    dateTo: stationDayAhead(32),
                    occasion: 'Sommerfest',
                    lines: [{inventoryId: paperwork.inventoryId, artId: null, itemId: null, quantity: 2}],
                }})
                expect(made.ok(), `the guest loan is made (${await made.text()})`).toBeTruthy()
                const loanId: number = (await made.json()).id
                paperwork.endLoan(loanId)

                await expect.poll(async () => {
                    const papers = await manager.request.get(`/api/v1/lending/requests/${loanId}/paperwork`, {headers})
                    return papers.ok() ? ((await papers.json()) as unknown[]).length : 0
                }, {message: 'the agreement is drawn from the library\'s template'}).toBeGreaterThan(0)

                await manager.goto('/org/inventory/lending')
                const row = manager.getByTestId('lending-request-row').filter({hasText: name}).first()
                await expect(row.getByTestId('agreement-mark-unsigned'), 'the overview marks the agreement as open').toBeVisible()
            } finally {
                if (templateId != null) {
                    await manager.request.post(`/api/v1/document-templates/${templateId}/archive`, {headers})
                }
                await paperwork.close()
            }
        })

    /**
     * A guest loan asks the deposit its pieces ask, capped by the rental settings: the manager records taking it in at
     * the agreed loan, the overview marks the loan while the deposit is held, the tables go out and come back, and the
     * manager keeps a part for cleaning, which becomes a charge of the loan.
     */
    test('a guest loan asks a capped deposit that is taken in, marked on the overview and settled with a kept part as a charge',
        async ({browser, request}) => {
            test.setTimeout(180_000)
            const manager = await pageAsThrowaway(browser, request, [], await quietStationManager(request))
            const paperwork = await openPaperwork(manager)
            const headers = await apiHeaders(manager)
            const read = await checked('the rental settings are read', manager.request.get('/api/v1/lending/rental/settings', {headers}))
            const {stationId: _station, ...settings} = (await read.json()).settings
            try {
                await checked('a guest loan asks a deposit of 20,00 at most', manager.request.put('/api/v1/lending/rental/settings',
                    {headers, data: {...settings, depositCapCents: 2000}}))
                const agreement = await (await checked('the agreement setting is read',
                    manager.request.get('/api/v1/lending/rental/agreement', {headers}))).json() as {templateId: number | null}
                await checked('the tables go out without waiting for the signature', manager.request.put('/api/v1/lending/rental/agreement',
                    {headers, data: {templateId: agreement.templateId, signedBeforeHandout: false}}))
                await checked('the tables ask a deposit of 15,00 each', manager.request.put(
                    `/api/v1/lending/terms/inventory/${paperwork.inventoryId}?audience=PUBLIC`,
                    {headers, data: {rentalCents: 800, priceNote: null, maxPerRequest: 10, position: null, depositCents: 1500}}))

                const name = unique('Kautionsgast')
                const made = await manager.request.post('/api/v1/lending/guest-loans', {headers, data: {
                    name,
                    mail: `${name.toLowerCase().replace(/[^a-z0-9]+/g, '-')}@example.org`,
                    phone: '0171 1234',
                    dateFrom: stationDayAhead(0),
                    dateTo: stationDayAhead(1),
                    occasion: 'Gartenfest',
                    lines: [{inventoryId: paperwork.inventoryId, artId: null, itemId: null, quantity: 2}],
                }})
                expect(made.ok(), `the guest loan is made (${await made.text()})`).toBeTruthy()
                const loanId: number = (await made.json()).id
                paperwork.endLoan(loanId)

                await manager.goto(`/org/inventory/lending/request/${loanId}`)
                const card = manager.getByTestId('loan-deposit-card')
                await expect(card, 'two tables at 15,00 ask the cap of 20,00').toContainText('20,00')
                await expect(card.getByTestId('loan-deposit-open')).toBeVisible()
                await card.getByTestId('loan-deposit-receive').click()
                await expect(card.getByTestId('loan-deposit-held'), 'the deposit is held').toBeVisible()

                await manager.goto('/org/inventory/lending')
                const row = manager.getByTestId('lending-request-row').filter({hasText: name}).first()
                await expect(row.getByTestId('lending-deposit-mark'), 'the overview marks the held deposit').toBeVisible()

                await checked('the tables are handed out', manager.request.post(`/api/v1/lending/requests/${loanId}/lent`, {headers}))
                const pieces = await (await checked('the lent tables are listed',
                    manager.request.get(`/api/v1/lending/requests/${loanId}/return-check`, {headers}))).json() as {itemId: number}[]
                await checked('the tables come back', manager.request.post(`/api/v1/lending/requests/${loanId}/return-check`, {
                    headers, data: {pieces: pieces.map(piece => ({itemId: piece.itemId, state: 'OK', comment: null}))},
                }))

                await manager.goto(`/org/inventory/lending/request/${loanId}`)
                await card.getByTestId('loan-deposit-settle').click()
                await card.getByTestId('loan-deposit-kept').fill('10')
                await card.getByTestId('loan-deposit-reason').fill('Reinigung')
                await card.getByTestId('loan-deposit-keep').click()
                await expect(card.getByTestId('loan-deposit-settled'), 'the deposit is settled').toBeVisible()
                await expect(card.getByTestId('loan-deposit-result')).toContainText('Reinigung')
                await manager.reload()
                await expect.poll(async () => manager.getByTestId('loan-charges').getByRole('textbox').evaluateAll(
                    fields => fields.map(field => (field as HTMLInputElement).value)),
                {message: 'the kept part is a charge of the loan'}).toContain('Einbehaltene Kaution: Reinigung')
            } finally {
                await manager.request.put('/api/v1/lending/rental/settings', {headers, data: settings})
                await paperwork.close()
            }
        })

    test('a level is set from its chip on the offer page and the filter of that level finds the product', async ({browser, request}) => {
        test.setTimeout(120_000)
        const manager = await pageAsThrowaway(browser, request, [], await quietStationManager(request))
        const paperwork = await openPaperwork(manager)
        try {
            await manager.goto('/org/inventory/lending/offer?filter=MEMBERS')
            await expect(manager.getByTestId('lending-offer-card').filter({hasText: paperwork.tables}),
                'the tables are not offered to members yet').toHaveCount(0)

            await manager.goto('/org/inventory/lending/offer?filter=PUBLIC')
            const card = manager.getByTestId('lending-offer-card').filter({hasText: paperwork.tables})
            const product = card.getByTestId('lending-offer-row').first()
            await expect(product.getByTestId('lending-offer-level-PUBLIC-trigger')).toHaveAttribute('data-choice', 'all')
            await expect(product.getByTestId('lending-offer-price-PUBLIC'), 'the public price stands under its chip').toBeVisible()
            const members = product.getByTestId('lending-offer-level-MEMBERS-trigger')
            await expect(members).toHaveAttribute('data-choice', 'none')

            await members.click()
            const saved = manager.waitForResponse(response =>
                response.url().includes(`/api/v1/lending/shares/inventory/${paperwork.inventoryId}`) && response.request().method() === 'PUT')
            await manager.getByTestId('lending-offer-share-all').click()
            expect((await saved).ok(), 'the members\' rule is kept').toBeTruthy()
            await expect(members, 'the chip turns to offered').toHaveAttribute('data-choice', 'all')

            await manager.goto('/org/inventory/lending/offer?filter=MEMBERS')
            await expect(manager.getByTestId('lending-offer-card').filter({hasText: paperwork.tables}),
                'the members\' filter finds the tables').toHaveCount(1)
        } finally {
            await paperwork.close()
        }
    })
})
