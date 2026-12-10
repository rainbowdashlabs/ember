/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders, pageAsThrowaway, type Page} from './fixtures/auth'

/**
 * A list of this story's own, for a story that changes the fields of one.
 *
 * <p>A list takes one date of birth and no more, so two stories adding one to the seeded
 * Schnupperstunde at the same time settle it between them: whichever arrives second is refused, and
 * the column the first went looking for is whatever the other left behind.
 *
 * @param page a page signed in as somebody who may keep the waiting lists
 * @return the id of the new list
 */
async function ownList(page: Page): Promise<string> {
    const created = await page.request.post('/api/v1/waiting-lists', {
        headers: await apiHeaders(page),
        data: {name: `Eigene Liste ${Date.now()}-${Math.floor(Math.random() * 10000)}`},
    })
    expect(created.ok(), `the story makes a list of its own (${await created.text()})`).toBeTruthy()
    return String((await created.json()).id)
}

test.describe('Waiting lists', () => {
    test('the waiting lists of the station are reachable', async ({managerPage: page}) => {
        await page.goto('/station/members/waiting-lists')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        expect(page.url()).toContain('/station/members/waiting-lists')
    })

    test('a member does not reach the waiting lists', async ({memberPage: page}) => {
        await page.goto('/station/members/waiting-lists')

        await expect(page.getByRole('table')).toHaveCount(0)
    })

    /**
     * The public list is how somebody who is not in the station yet gets in touch. The story fills
     * it in as a stranger - no session at all - and sees what happens next, which is the address
     * being confirmed by mail.
     *
     * It takes the list that asks for nothing beyond a name and an address. The other two insist on
     * answers of their own, and a story guessing at what a station chose to ask would be testing the
     * seed rather than the registration. The applicant's own fields carry labels rather than
     * placeholders, so they are filled in the order they are asked, and the consent to what is done
     * with the address is given where it is asked for.
     */
    test('a stranger registers on the public waiting list', async ({page}) => {
        const surname = `Interessent-${Date.now()}`

        await page.goto('/public/station/jugendfeuerwehr-musterstadt/waitlist')

        await page.getByText('Warteliste auswählen').waitFor()
        await page.getByText('Schnupperstunde').first().click()

        const fields = page.getByRole('textbox')
        await fields.nth(0).fill('Neu')
        await fields.nth(1).fill(surname)
        await fields.nth(2).fill(`${surname.toLowerCase()}@example.test`)

        const consent = page.getByRole('checkbox')
        if (await consent.count() > 0) await consent.first().check()

        await page.getByRole('button', {name: 'Anmeldung absenden'}).click()

        await expect(page.getByText(/Fast geschafft/)).toBeVisible()
    })

    /**
     * Not everybody arrives through the public form: somebody rings up and a manager writes them
     * down. The story does that on the same undemanding list and finds the entry on it afterwards.
     * By hand the form asks for the person and then, required here unlike on the public form, for
     * whoever looks after them.
     */
    test('an entry is added to a waiting list by hand', async ({managerPage: page}) => {
        const surname = `Anruf-${Date.now()}`

        await page.goto('/station/members/waiting-lists')
        await page.getByText('Schnupperstunde').first().click()
        await page.waitForURL(/\/station\/members\/waiting-lists\/(\d+)/)
        const id = page.url().match(/waiting-lists\/(\d+)/)?.[1]

        await page.goto(`/station/members/waiting-lists/${id}/entries/new`)
        await page.getByPlaceholder('Vorname').first().fill('Neu')
        await page.getByPlaceholder('Nachname').first().fill(surname)
        await page.getByPlaceholder('Vorname').nth(1).fill('Erika')
        await page.getByPlaceholder('Nachname').nth(1).fill('Muster')
        await page.getByPlaceholder('E-Mail-Adresse').first()
            .fill(`${surname.toLowerCase()}@example.test`)

        await page.getByRole('button', {name: 'Eintrag hinzufügen'}).click()

        await page.goto(`/station/members/waiting-lists/${id}`)
        await expect(page.getByText(surname).first()).toBeVisible()
    })

    /**
     * A list that knows where the date of birth is can work with ages. The field carries that by
     * its type, so an ordinary date field becomes the birth date without the answers moving. Somebody
     * is put on the list first, since an empty list draws no columns at all.
     */
    test('a date field becomes the date of birth and the list sorts by it', async ({managerPage: page}) => {
        const fieldName = `Geburtstag-${Date.now()}`
        const id = await ownList(page)

        await page.goto(`/station/members/waiting-lists/${id}/fields`)
        await page.getByRole('button', {name: 'Feld hinzufügen'}).click()
        const added = page.getByTestId('waiting-list-field-row').last()
        await added.getByPlaceholder('Name des Feldes').fill(fieldName)
        await added.getByTestId('question-type').selectOption('BIRTH_DATE')
        await page.getByRole('button', {name: 'Felder speichern'}).click()

        await page.reload()
        await expect(page.getByTestId('waiting-list-field-row').last().getByTestId('question-type'))
            .toHaveValue('BIRTH_DATE')

        const entered = await page.request.post(`/api/v1/waiting-lists/${id}/entries`, {
            headers: await apiHeaders(page),
            data: {firstname: 'Testperson', lastname: `Wartend-${Date.now()}`},
        })
        expect(entered.ok(), `somebody stands on the list (${await entered.text()})`).toBeTruthy()

        await page.goto(`/station/members/waiting-lists/${id}`)
        await expect(page.getByRole('columnheader', {name: new RegExp(fieldName)}), 'the date of birth has a column of its own')
            .toBeVisible()
        await page.getByRole('columnheader', {name: 'Vorname'}).getByTestId('column-sort').click()
        await expect(page.getByRole('columnheader', {name: 'Vorname'})).toHaveAttribute('aria-sort', 'ascending')
    })

    /**
     * One is what makes the age findable without being shown where it is; two would be a guess. The
     * first is the story's own, so the second runs into a field nobody else can take away.
     */
    test('a list takes only one date of birth field', async ({managerPage: page}) => {
        const id = await ownList(page)

        const first = await page.request.post(`/api/v1/waiting-lists/${id}/fields`, {
            headers: await apiHeaders(page),
            data: {name: `Erstes-${Date.now()}`, fieldType: 'BIRTH_DATE', position: 0, required: false},
        })
        expect(first.ok(), `the list has one to begin with (${await first.text()})`).toBeTruthy()

        await page.goto(`/station/members/waiting-lists/${id}/fields`)
        await page.getByRole('button', {name: 'Feld hinzufügen'}).click()
        const added = page.getByTestId('waiting-list-field-row').last()
        await added.getByPlaceholder('Name des Feldes').fill(`Zweites-${Date.now()}`)
        await added.getByTestId('question-type').selectOption('BIRTH_DATE')
        await page.getByRole('button', {name: 'Felder speichern'}).click()

        await expect(page.getByText(/schon ein Feld für das Geburtsdatum|Fehler/)).toBeVisible()
    })

    /**
     * The whole of the first contact: a station invites somebody to one occurrence, they answer from
     * the link in the mail without signing in, and the answer is back on the entry the station is
     * looking at. Nothing is created along the way, and nobody is signed up for the appointment.
     *
     * The occurrence is picked out of what is coming up, so it is an appointment and one date of it.
     * The link the answer is given from is the entry's own and needs no session, which is the whole
     * point: somebody with no interest will not walk through an account just to say no.
     */
    test('an invitation names an occurrence and is answered from the entry link', async ({managerPage: page, page: visitor}) => {
        const surname = `Einladung-${Date.now()}`

        await page.goto('/station/members/waiting-lists')
        await page.getByText('Schnupperstunde').first().click()
        await page.waitForURL(/\/station\/members\/waiting-lists\/(\d+)/)
        const id = page.url().match(/waiting-lists\/(\d+)/)?.[1]

        await page.goto(`/station/members/waiting-lists/${id}/entries/new`)
        await page.getByPlaceholder('Vorname').first().fill('Neu')
        await page.getByPlaceholder('Nachname').first().fill(surname)
        await page.getByPlaceholder('Vorname').nth(1).fill('Erika')
        await page.getByPlaceholder('Nachname').nth(1).fill('Muster')
        await page.getByPlaceholder('E-Mail-Adresse').first()
            .fill(`${surname.toLowerCase()}@example.test`)
        await page.getByRole('button', {name: 'Eintrag hinzufügen'}).click()

        await page.goto(`/station/members/waiting-lists/${id}`)
        const row = page.getByRole('row').filter({hasText: surname})
        await row.getByRole('button', {name: 'Einladen'}).click()

        await expect(page.getByTestId('waitlist-invite-recipients'), 'the dialog names where the mail goes')
            .toContainText(`${surname.toLowerCase()}@example.test`)
        await expect(page.getByTestId('waitlist-invite-send'), 'nothing goes out before an appointment is picked')
            .toBeDisabled()
        const occurrence = page.getByTestId('waitlist-invite-occurrence')
        await occurrence.locator('input[type="search"]').click()
        await occurrence.getByRole('button').first().click()
        await page.getByTestId('waitlist-invite-message').fill('Bring bitte Sportschuhe mit.')
        await page.getByTestId('waitlist-invite-send').click()
        await expect(page.getByTestId('waitlist-invite-modal')).toHaveCount(0)

        const headers = await apiHeaders(page)
        const entries = await page.request.get(`/api/v1/waiting-lists/${id}/entries`, {headers})
        expect(entries.ok(), `the entries were readable (${entries.status()})`).toBeTruthy()
        const body = await entries.json()
        const invited = body.find((item: {entry: {lastname: string}}) => item.entry.lastname === surname)
        expect(invited, 'the entry that was just invited is on the list').toBeTruthy()

        await visitor.goto(`/waiting-list/status?token=${invited.entry.accessToken}`)
        await expect(visitor.getByTestId('waitlist-invitation'), 'the page says what it is about').toBeVisible()
        await expect(visitor.getByTestId('waitlist-invitation-message'), 'with the note the station wrote')
            .toHaveText('Bring bitte Sportschuhe mit.')
        await visitor.getByTestId('waitlist-answer-coming').click()
        await expect(visitor.getByTestId('waitlist-answer-given')).toBeVisible()

        await page.reload()
        await expect(
            page.getByRole('row').filter({hasText: surname}).getByTestId('waitlist-answer-badge'),
            'the station finds the answer where it is already looking',
        ).toBeVisible()
    })

    /**
     * An invitation can offer several dates, and the family picks the one that suits. The station's
     * side is walked through the API; picking is walked on the page, where "I'm coming" waits for a
     * date to be chosen.
     */
    test('an invited family picks one of several dates', async ({managerPage: page, page: visitor}) => {
        const surname = `Wahl-${Date.now()}`
        const headers = await apiHeaders(page)
        const list = await ownList(page)

        const created = await page.request.post(`/api/v1/waiting-lists/${list}/entries`, {
            headers,
            data: {firstname: 'Neu', lastname: surname, guardians: [{firstname: 'Erika', lastname: surname, email: ''}]},
        })
        expect(created.ok(), `the entry was written down (${await created.text()})`).toBeTruthy()
        const entry = await created.json()

        const coming = await page.request.get('/api/v1/events/upcoming?limit=2&notBegun=true', {headers})
        const occurrences = await coming.json()
        expect(occurrences.length, 'the seed has two dates coming up to offer').toBeGreaterThanOrEqual(2)
        const invited = await page.request.post(`/api/v1/waiting-lists/${list}/entries/${entry.id}/invite`, {
            headers,
            data: {
                options: occurrences.slice(0, 2).map((occurrence: {event: {id: number}, date: string}) => ({
                    eventId: occurrence.event.id,
                    date: occurrence.date,
                })),
            },
        })
        expect(invited.ok(), `the invitation went out (${await invited.text()})`).toBeTruthy()

        await visitor.goto(`/waiting-list/status?token=${entry.accessToken}`)
        await expect(visitor.getByTestId('waitlist-invitation-appointment'), 'both dates are on the page')
            .toHaveCount(2)
        await expect(visitor.getByTestId('waitlist-answer-coming'), 'coming waits for a date to be picked')
            .toBeDisabled()
        await visitor.getByTestId('waitlist-answer-pick').getByRole('radio').nth(1).check()
        await visitor.getByTestId('waitlist-answer-coming').click()
        await expect(visitor.getByTestId('waitlist-answer-given')).toBeVisible()

        const entries = await page.request.get(`/api/v1/waiting-lists/${list}/entries`, {headers})
        const answered = (await entries.json()).find((item: {entry: {id: number}}) => item.entry.id === entry.id)
        expect(answered.entry.answer.position, 'the station learns which date was picked').toBe(1)
    })

    /**
     * When the date does not suit, the station answers with other dates in one step, and the family
     * can answer again: the entry never leaves the invited section and the old answer goes with the
     * old dates.
     */
    test('the station offers other dates after the first did not suit', async ({managerPage: page, page: visitor}) => {
        const surname = `Anders-${Date.now()}`
        const headers = await apiHeaders(page)
        const list = await ownList(page)

        const created = await page.request.post(`/api/v1/waiting-lists/${list}/entries`, {
            headers,
            data: {firstname: 'Neu', lastname: surname, guardians: [{firstname: 'Erika', lastname: surname, email: ''}]},
        })
        expect(created.ok(), `the entry was written down (${await created.text()})`).toBeTruthy()
        const entry = await created.json()

        const coming = await page.request.get('/api/v1/events/upcoming?limit=1&notBegun=true', {headers})
        const [occurrence] = await coming.json()
        const invited = await page.request.post(`/api/v1/waiting-lists/${list}/entries/${entry.id}/invite`, {
            headers,
            data: {options: [{eventId: occurrence.event.id, date: occurrence.date}]},
        })
        expect(invited.ok(), `the invitation went out (${await invited.text()})`).toBeTruthy()

        await visitor.goto(`/waiting-list/status?token=${entry.accessToken}`)
        await visitor.getByTestId('waitlist-answer-date').click()
        await expect(visitor.getByTestId('waitlist-answer-given')).toBeVisible()

        await page.goto(`/station/members/waiting-lists/${list}`)
        const row = page.getByRole('row').filter({hasText: surname})
        await row.getByRole('button', {name: 'Aktionen zum Eintrag'}).click()
        await page.getByTestId('waitlist-offer-other-dates').click()
        await expect(page.getByTestId('waitlist-other-dates-answer'), 'the station sees what was said first')
            .toBeVisible()
        const picker = page.getByTestId('waitlist-invite-occurrence')
        await picker.locator('input[type="search"]').click()
        await picker.getByRole('button').first().click()
        await page.getByTestId('waitlist-invite-message').fill('Wie wäre es an diesem Tag?')
        await page.getByTestId('waitlist-invite-send').click()
        await expect(page.getByTestId('waitlist-invite-modal')).toHaveCount(0)

        await visitor.reload()
        await expect(visitor.getByTestId('waitlist-invitation-message'), 'the family reads the new note')
            .toHaveText('Wie wäre es an diesem Tag?')
        await expect(visitor.getByTestId('waitlist-answer-coming'), 'and can answer the new dates').toBeVisible()
    })

    /**
     * A station nobody outside its own network can reach sends links nobody can open, so its lists
     * write to nobody. The story makes such a list, opens it to the public, and registers on it as
     * a stranger who leaves no address at all: the registration is on the list the moment it is
     * sent, rather than waiting for a confirmation that could never arrive.
     */
    /**
     * The family is there for the trial, not only once the child has joined. Starting the trial
     * gives the guardian an account, their dashboard shows the trial, and they can end it themselves.
     * The way to the trial is the station's and is walked through the API; the guardian's side is
     * walked on the page.
     */
    test('a guardian ends the trial from the dashboard', async ({managerPage: page, browser, request}) => {
        const surname = `Probezeit-${Date.now()}`
        const guardianAddress = `${surname.toLowerCase()}@example.test`
        const headers = await apiHeaders(page)
        const list = await ownList(page)

        const created = await page.request.post(`/api/v1/waiting-lists/${list}/entries`, {
            headers,
            data: {firstname: 'Neu', lastname: surname, guardians: [{firstname: 'Erika', lastname: surname, email: guardianAddress}]},
        })
        expect(created.ok(), `the entry was written down (${await created.text()})`).toBeTruthy()
        const entryId = (await created.json()).id

        const coming = await page.request.get('/api/v1/events/upcoming?limit=1&notBegun=true', {headers})
        const [occurrence] = await coming.json()
        expect(occurrence, 'the seed has something coming up to invite to').toBeTruthy()
        const invited = await page.request.post(`/api/v1/waiting-lists/${list}/entries/${entryId}/invite`, {
            headers,
            data: {options: [{eventId: occurrence.event.id, date: occurrence.date}]},
        })
        expect(invited.ok(), `the invitation went out (${await invited.text()})`).toBeTruthy()
        const testing = await page.request.post(`/api/v1/waiting-lists/${list}/entries/${entryId}/testing`, {headers})
        expect(testing.ok(), `the trial began (${await testing.text()})`).toBeTruthy()

        const guardian = await pageAsThrowaway(browser, request, [], {
            email: guardianAddress,
            stationId: headers['X-Station-Id'],
        })
        await guardian.goto('/station/dashboard/overview')
        const panel = guardian.getByTestId('trial-panel')
        await expect(panel, 'the guardian sees the trial on their dashboard').toContainText(`Neu ${surname}`)
        await expect(panel.getByTestId('trial-visits')).toContainText('0')

        await panel.getByTestId('trial-end').click()
        await guardian.getByTestId('trial-end-confirm').click()
        await expect(guardian.getByTestId('trial-panel'), 'the trial is over').toHaveCount(0)

        const entries = await page.request.get(`/api/v1/waiting-lists/${list}/entries`, {headers})
        const body = await entries.json()
        expect(
            body.some((item: {entry: {id: number}}) => item.entry.id === entryId),
            'the entry has left the list',
        ).toBeFalsy()
    })

    test('a list that sends no mail takes a registration without confirming it', async ({managerPage: page, page: visitor}) => {
        const listName = `Ohne Mail ${Date.now()}`
        const surname = `Ohnemail-${Date.now()}`

        await page.goto('/station/members/waiting-lists')
        await page.getByRole('button', {name: 'Erstellen'}).click()

        const dialog = page.getByTestId('modal')
        await dialog.getByPlaceholder('z.B. Warteliste 2026').fill(listName)
        await dialog.getByTestId('waitlist-mail-toggle').getByRole('switch').click()
        await dialog.getByRole('button', {name: 'Erstellen'}).click()

        await page.waitForURL(/\/station\/members\/waiting-lists\/(\d+)/)
        const id = page.url().match(/waiting-lists\/(\d+)/)?.[1]

        await page.getByRole('button', {name: 'Bearbeiten', exact: true}).first().click()
        await expect(
            page.getByTestId('waitlist-mail-toggle').getByRole('switch'),
            'the list was made with its mails switched off',
        ).toHaveAttribute('aria-checked', 'false')
        await page.getByTestId('waitlist-public-toggle').getByRole('switch').click()
        await page.getByRole('button', {name: 'Speichern'}).click()

        const headers = await apiHeaders(page)
        const station = await page.request.get('/api/v1/station/manage', {headers})
        expect(station.ok(), `the station was readable (${station.status()})`).toBeTruthy()
        const slug = (await station.json()).publicSlug

        await visitor.goto(`/public/station/${slug}/waitlist`)
        await visitor.getByText(listName).first().click()

        const fields = visitor.getByRole('textbox')
        await fields.nth(0).fill('Kein')
        await fields.nth(1).fill(surname)
        const consent = visitor.getByRole('checkbox')
        if (await consent.count() > 0) await consent.first().check()

        await visitor.getByRole('button', {name: 'Anmeldung absenden'}).click()

        await expect(
            visitor.getByText('Anmeldung eingegangen'),
            'nobody is sent to an inbox for a link that was never written',
        ).toBeVisible()

        const entries = await page.request.get(`/api/v1/waiting-lists/${id}/entries`, {headers})
        expect(entries.ok(), `the entries were readable (${entries.status()})`).toBeTruthy()
        const body = await entries.json()
        const landed = body.find((item: {entry: {lastname: string; status: string}}) => item.entry.lastname === surname)
        expect(landed, 'the registration is on the list without anything being confirmed').toBeTruthy()
        expect(landed.entry.status, 'and waits for the station to look at it').toBe('PENDING')
    })

    /**
     * A field offering a choice is only worth having if the choices come back. They are saved as
     * an object and were read as though they were text, which left every such field looking empty
     * everywhere it was shown while the answers sat in the database intact.
     */
    test('the choices of a selection field survive being saved', async ({managerPage: page}) => {
        const fieldName = `Farbe-${Date.now()}`

        await page.goto('/station/members/waiting-lists')
        await page.getByText('Schnupperstunde').first().click()
        await page.waitForURL(/\/station\/members\/waiting-lists\/(\d+)/)
        const id = page.url().match(/waiting-lists\/(\d+)/)?.[1]

        await page.goto(`/station/members/waiting-lists/${id}/fields`)
        await page.getByRole('button', {name: 'Feld hinzufügen'}).click()
        const added = page.getByTestId('waiting-list-field-row').last()
        await added.getByPlaceholder('Name des Feldes').fill(fieldName)
        await added.getByTestId('question-type').selectOption('CHOICE')

        await added.getByTestId('question-option-add').click()
        await added.getByTestId('question-option-0').fill('rot')
        await added.getByTestId('question-option-add').click()
        await added.getByTestId('question-option-1').fill('blau, dunkel')
        await page.getByRole('button', {name: 'Felder speichern'}).click()

        await page.reload()
        const saved = page.getByTestId('waiting-list-field-row').last()
        await expect(saved.getByTestId('question-name')).toHaveValue(fieldName)

        await expect(saved.getByTestId('question-option-0')).toHaveValue('rot')
        await expect(
            saved.getByTestId('question-option-1'),
            'a choice with a comma in it is one choice and not two',
        ).toHaveValue('blau, dunkel')
        await expect(saved.getByTestId('question-option-2')).toHaveCount(0)
    })
})
