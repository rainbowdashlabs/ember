/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {statSync} from 'node:fs'
import {test, expect, apiHeaders, pageAsThrowaway} from './fixtures/auth'
import {stationDayAhead, displayedDay} from './fixtures/stationDay'
import {demoSignIn, sessionHeaders} from './fixtures/session'
import {unique} from './fixtures/unique'
import {createMember} from './fixtures/member'
import {pickMemberByName} from './fixtures/memberMenu'
import type {Page} from '@playwright/test'
import {cast} from './fixtures/cast'
import {must} from './fixtures/must'

/**
 * Puts a question already written down to the station's ordinary members.
 *
 * <p>A question and who is asked it are two things now, so writing one down no longer puts it on
 * anybody's form. The stories below want it on the members' one, and this is the walk that gets it
 * there.
 */
async function askOfMembers(page: Page, field: string) {
    await page.getByTestId(`field-row-${field}`).click()
    const panel = page.getByTestId('audiences-panel')
    await panel.getByTestId('audience-add').selectOption('ROLE:MEMBER')
    await expect(panel.getByTestId('audience-Mitglieder')).toBeVisible({timeout: 15000})
}

test.describe('Members', () => {
    test('a member is created through the wizard', async ({managerPage: page}) => {
        const surname = await createMember(page)

        await page.goto('/org/members/list')
        await expect(page.getByText(surname).first()).toBeVisible()
    })

    /**
     * Somebody the station still has something with cannot simply be written off - equipment in
     * their hands, profiles in their care. The page refuses and shows what stands in the way, and
     * the reason being given is the part worth holding.
     *
     * The story looks for such a person rather than naming one: who holds what changes as the rest
     * of the suite hands equipment out and takes it back, and a story that insists on one member
     * would be testing the seeder's mood.
     */
    test('a member with something outstanding cannot be marked former', async ({managerPage: page}) => {
        const warning = page.getByText('Dieses Mitglied kann derzeit nicht als ehemalig markiert werden:')

        const rows = page.getByTestId('member-row')

        await page.goto('/org/members/list')
        await expect(rows.first()).toBeVisible()

        for (let index = 0; index < Math.min(await rows.count(), 6); index += 1) {
            if (index > 0) {
                await page.goto('/org/members/list')
                await expect(rows.first()).toBeVisible()
            }

            await rows.nth(index).getByRole('link', {name: 'Details'}).click()
            await page.waitForURL(/\/org\/members\/detail\/\d+/)

            const mark = page.getByRole('button', {name: 'Als ehemalig markieren'})
            const offered = await mark.waitFor({state: 'visible', timeout: 5_000}).then(() => true, () => false)
            if (!offered) continue

            await mark.click()
            await expect(page.getByText('Mitglied als ehemalig markieren')).toBeVisible()

            const refused = await warning.waitFor({state: 'visible', timeout: 5_000}).then(() => true, () => false)
            if (!refused) continue

            await expect(page.getByRole('listitem').first(), 'the page names what stands in the way').toBeVisible()
            return
        }

        throw new Error('No member of the station had anything outstanding to be held back by')
    })

    /**
     * Somebody who joined and left again without ever taking anything out has nothing standing in
     * the way, so the same button confirms rather than warns - and they leave the active list.
     */
    test('a member with nothing outstanding is marked former', async ({managerPage: page}) => {
        const surname = unique('Abschied')

        await page.goto('/org/members/create')
        await page.getByRole('button', {name: 'Weiter'}).first().click()
        await page.getByPlaceholder('Vorname').fill('Testperson')
        await page.getByPlaceholder('Nachname').fill(surname)
        await page.getByPlaceholder('E-Mail-Adresse').fill(`${surname.toLowerCase()}@example.test`)
        await page.getByRole('button', {name: 'Weiter'}).first().click()
        for (let step = 0; step < 4; step += 1) {
            const next = page.getByRole('button', {name: /Weiter|Konto erstellen|Erstellen/}).first()
            if (!await next.isVisible().catch(() => false)) break
            await next.click()
        }

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(surname)
        await page.getByTestId('member-row').filter({hasText: surname}).first()
            .getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/\d+/)

        await page.getByRole('button', {name: 'Als ehemalig markieren'}).first().click()
        await expect(page.getByText('Mitglied als ehemalig markieren')).toBeVisible()
        await page.getByRole('dialog').getByRole('button', {name: 'Als ehemalig markieren'}).click()
        await expect(page.getByRole('button', {name: 'Als ehemalig markieren'})).toHaveCount(0)

        await page.goto('/org/members/former')
        await expect(page.getByText(surname).first()).toBeVisible()
    })

    /**
     * Somebody with an account at another station who chose to be findable is found by their name in
     * the member wizard and asked to link their account, without anybody here knowing their address.
     */
    test('somebody of another station who chose to be findable is found by name and asked to link', async ({
        managerPage: page, partnerManagerPage: elsewhere, browser,
    }) => {
        const surname = unique('Gefunden')
        const email = `${surname.toLowerCase()}@example.test`

        const invited = await elsewhere.request.post('/api/v1/members/invite', {
            headers: await apiHeaders(elsewhere),
            data: {email, firstName: 'Testperson', lastName: surname, sendSetupMail: false},
        })
        expect(invited.ok(), `the other station takes the person in (${await invited.text()})`).toBeTruthy()

        const own = await browser.newContext()
        try {
            const person = await demoSignIn(own.request, email)
            const headers = sessionHeaders(person)
            const chosen = await own.request.put('/api/v1/session/preferences/findable', {
                headers, data: {findable: true},
            })
            expect(chosen.ok(), 'the person makes themselves findable').toBeTruthy()

            await page.goto('/org/members/create')
            await page.getByRole('button', {name: 'Weiter', exact: true}).first().click()
            await page.getByPlaceholder('Name eingeben').fill(surname)
            await page.getByTestId('invite-candidate').filter({hasText: surname})
                .getByRole('button', {name: 'Auswählen'}).click()
            await expect(page.getByText(`Testperson ${surname} ist ausgewählt.`)).toBeVisible()
            await expect(page.getByPlaceholder('E-Mail-Adresse')).toHaveCount(0)
            const done = page.getByTestId('link-pending')
            const next = page.getByRole('button', {name: /^(Weiter|Konto erstellen)$/}).first()
            for (let step = 0; step < 5; step += 1) {
                await expect(next.or(done)).toBeVisible()
                if (await done.isVisible()) break
                await next.click()
            }
            await expect(done).toBeVisible()

            const waiting = await own.request.get('/api/v1/account/link-requests', {headers})
            const prompts = await waiting.json() as {uid: string; origin: string; memberName: string | null}[]
            const prompt = must(prompts.find(candidate =>
                candidate.origin === 'NAME_INVITE' && candidate.memberName?.includes(surname)),
            'the request of somebody found by name')
            const accepted = await own.request.post(`/api/v1/account/link-requests/${prompt.uid}/accept`, {headers})
            expect(accepted.ok(), `the person accepts (${await accepted.text()})`).toBeTruthy()
        } finally {
            await own.close()
        }
    })

    test('the member list shows the station and filters by name', async ({managerPage: page}) => {
        await page.goto('/org/members/list')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        const rows = page.getByRole('row')
        await expect(rows.first()).toBeVisible()

        const before = await rows.count()
        await page.getByPlaceholder(/Suche/).first().fill('zzzz-kein-treffer')
        await expect(async () => {
            expect(await rows.count()).toBeLessThan(before)
        }).toPass()
    })

    /**
     * A member's own details are the point of the member list. The story creates somebody, changes
     * their name and looks at the change from the detail page - where whoever needs it reads it,
     * rather than in the form that wrote it.
     */
    test('the details of a member are edited', async ({managerPage: page}) => {
        const surname = unique('Umbenannt')
        const created = await createMember(page)

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(created)
        await page.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/(\d+)/)
        const id = page.url().match(/detail\/(\d+)/)?.[1]

        await page.goto(`/org/members/edit/${id}`)
        await page.getByTestId('member-last-name').fill(surname)
        await page.getByRole('button', {name: 'Speichern'}).first().click()

        await page.goto(`/org/members/detail/${id}`)
        await expect(page.getByText(surname).first()).toBeVisible()
    })

    /**
     * An address is corrected precisely when it is wrong, so waiting for the wrong address to confirm
     * the change would mean it never happens. Whoever may edit members writes it, and it stands. Moving
     * an address takes a fresh proof, so the story waits for the save before navigating away.
     */
    test('a manager puts a wrong address right', async ({managerPage: page}) => {
        const created = await createMember(page)
        const address = `${unique('neu').toLowerCase()}@test.example`

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(created)
        await page.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/(\d+)/)
        const id = page.url().match(/detail\/(\d+)/)?.[1]

        await page.goto(`/org/members/edit/${id}`)
        await page.getByTestId('member-email').fill(address)
        await page.getByRole('button', {name: 'Speichern'}).first().click()
        await expect(page.getByRole('button', {name: 'Gespeichert'}), 'the save went through after its fresh proof')
            .toBeVisible({timeout: 15_000})

        await page.goto(`/org/members/edit/${id}`)
        await expect(page.getByTestId('member-email'), 'the new address is the one on the account')
            .toHaveValue(address)
    })

    /**
     * A tag is how a station marks a handful of people as belonging together without giving them a
     * group. The story makes one and puts somebody in it.
     *
     * <p>Somebody of its own, rather than whoever the menu happens to offer first: the seeded people
     * are shared with every other story, and one of them marking that person former took the row this
     * story was waiting for off the page.
     *
     * <p>Picking the member shows them at once and saves in the background, so the story waits for
     * that save before reloading: a reload that comes first cuts the save off, and nobody carries the
     * tag afterwards.
     */
    test('a tag is created and a member carries it', async ({managerPage: page}) => {
        const tag = unique('Tag')
        const surname = await createMember(page)

        await page.goto('/org/members/tags')
        await page.getByRole('button', {name: 'Tag erstellen'}).click()
        await page.getByPlaceholder('Tag-Name eingeben').fill(tag)
        await page.getByRole('button', {name: 'Speichern'}).click()

        await expect(page.getByText(tag).first()).toBeVisible()
        await page.getByText(tag).first().click()

        const saved = page.waitForResponse(res =>
            res.request().method() === 'PUT' && /\/tags\/\d+\/members$/.test(new URL(res.url()).pathname))
        await pickMemberByName(page, surname)
        await saved

        await page.reload()
        await page.getByText(tag).first().click()
        await expect(page.getByText(surname).first()).toBeVisible()
    })

    /**
     * A station asks its members for things no other station asks for, so it can add a field of its
     * own. The story adds one and then finds it where it has to appear: in the form that edits a
     * member.
     */
    test('a custom member field is configured and offered on a member', async ({managerPage: page}) => {
        const field = unique('Feld')
        const created = await createMember(page)

        await page.goto('/org/members/config')
        await page.getByRole('button', {name: 'Feld hinzufügen'}).first().click()
        await page.getByPlaceholder('Name des Feldes').fill(field)
        await page.getByRole('button', {name: 'Speichern'}).click()

        await expect(page.getByTestId(`field-row-${field}`)).toBeVisible()
        await askOfMembers(page, field)

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(created)
        await page.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/(\d+)/)
        const id = page.url().match(/detail\/(\d+)/)?.[1]

        await page.goto(`/org/members/edit/${id}`)
        await expect(page.getByText(field).first()).toBeVisible()
    })

    /**
     * A question that offers a set of answers is written one choice to a row of its own. Every
     * feature used to pull one box of text apart afterwards, and one of them asked for commas while
     * splitting on line breaks, so a station could only ever have a single choice. A comma inside a
     * choice stays inside it.
     */
    test('a choice field is given two choices and offers both', async ({managerPage: page}) => {
        const field = unique('Auswahlfeld')
        const created = await createMember(page)

        await page.goto('/org/members/config')
        await page.getByRole('button', {name: 'Feld hinzufügen'}).first().click()
        const dialog = page.locator('[role="dialog"]').first()
        await dialog.getByPlaceholder('Name des Feldes').fill(field)
        await dialog.getByRole('combobox').first().selectOption('CHOICE')

        await dialog.getByTestId('question-option-add').click()
        await dialog.getByTestId('question-option-0').fill('Ja, mit Begleitung')
        await dialog.getByTestId('question-option-add').click()
        await dialog.getByTestId('question-option-1').fill('Nein')
        await dialog.getByRole('button', {name: 'Speichern'}).click()

        await expect(page.getByTestId(`field-row-${field}`)).toBeVisible()
        await askOfMembers(page, field)

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(created)
        await page.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/(\d+)/)
        const id = page.url().match(/detail\/(\d+)/)?.[1]

        await page.goto(`/org/members/edit/${id}`)
        const choice = page.locator('select').filter({hasText: 'Ja, mit Begleitung'}).first()
        await expect(choice, 'both choices reached the member').toBeVisible()
        await expect(choice.locator('option', {hasText: 'Nein'}).first()).toHaveCount(1)
    })

    /**
     * A heading is not a field: it is asked of nobody and holds no answer. It earns its place by
     * appearing among the fields where the station put it, which is what turns a long list into
     * something that reads.
     */
    test('a heading is placed among the fields and asks for nothing', async ({managerPage: page}) => {
        const heading = unique('Abschnitt')

        await page.goto('/org/members/config')
        await page.getByRole('button', {name: 'Feld hinzufügen'}).first().click()
        const dialog = page.getByRole('dialog')
        await dialog.getByPlaceholder('Name des Feldes').fill(heading)
        await dialog.getByRole('combobox').first().selectOption('SECTION')

        await expect(dialog.getByText('Pflichtfeld')).toHaveCount(0)

        await dialog.getByRole('button', {name: 'Speichern'}).click()

        await expect(page.getByText(heading).first()).toBeVisible()
    })

    /**
     * The profile as it is read, rather than as it is filled in.
     *
     * <p>Two things were only ever checked on the form that writes them. A heading was rendered on
     * the reading page as though it were a question with no answer, "Ausrüstung: -", which turns the
     * arrangement the station made into noise. And a date was shown exactly as it is stored, so a
     * birthday read 2019-11-03 instead of the 03.11.2019 it is.
     */
    test('the profile of a member reads with its headings and its dates', async ({managerPage: page}) => {
        const heading = unique('Abschnitt')
        const dateField = unique('Eintritt')
        const created = await createMember(page)

        await page.goto('/org/members/config')
        await page.getByRole('button', {name: 'Feld hinzufügen'}).first().click()
        const sectionDialog = page.getByRole('dialog')
        await sectionDialog.getByPlaceholder('Name des Feldes').fill(heading)
        await sectionDialog.getByRole('combobox').first().selectOption('SECTION')
        await sectionDialog.getByRole('button', {name: 'Speichern'}).click()
        await expect(page.getByTestId(`field-row-${heading}`)).toBeVisible()
        await askOfMembers(page, heading)

        await page.getByRole('button', {name: 'Feld hinzufügen'}).first().click()
        const dateDialog = page.getByRole('dialog')
        await dateDialog.getByPlaceholder('Name des Feldes').fill(dateField)
        await dateDialog.getByRole('combobox').first().selectOption('DATE')
        await dateDialog.getByRole('button', {name: 'Speichern'}).click()
        await expect(page.getByTestId(`field-row-${dateField}`)).toBeVisible()
        await askOfMembers(page, dateField)

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(created)
        await page.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/(\d+)/)
        const id = page.url().match(/detail\/(\d+)/)?.[1]

        await page.goto(`/org/members/edit/${id}`)
        const birthday = stationDayAhead(-2600)
        await page.locator(`[data-field="${dateField}"] input`).fill(birthday)
        const save = page.locator('.save-button').last()
        await save.click()
        await expect(save, 'the answer was kept before the page is left').toHaveClass(/bg-success/)

        await page.goto(`/org/members/detail/${id}`)
        await expect(page.getByTestId('field-section').filter({hasText: heading}),
            'the heading stands as one').toHaveCount(1)
        await expect(page.getByTestId('field-entry').filter({hasText: heading}),
            'and not as a question nobody answered').toHaveCount(0)
        await expect(page.locator(`[data-testid="field-entry"][data-field="${dateField}"]`),
            'a date reads the way a date is written here').toContainText(displayedDay(birthday))
    })

    /**
     * A group is one of the audiences a question can be put to, and the assignment that records that is a
     * row of its own.
     *
     * <p>It used to live inside the question's configuration, as one opaque lump that no type on
     * either side described, and a question that lost its group belonged nowhere and was shown
     * nowhere. Only walking both ends shows whether it survived being saved.
     */
    test('a question put to a group is still at that group afterwards', async ({managerPage: page}) => {
        const field = unique('Gruppenfeld')

        await page.goto('/org/members/config')
        await page.getByRole('button', {name: 'Feld hinzufügen'}).first().click()
        await page.getByPlaceholder('Name des Feldes').fill(field)
        await page.getByRole('button', {name: 'Speichern'}).click()
        await expect(page.getByTestId(`field-row-${field}`)).toBeVisible()

        await page.getByTestId(`field-row-${field}`).click()
        const panel = page.getByTestId('audiences-panel')
        const add = panel.getByTestId('audience-add')
        const group = (await add.locator('option').last().textContent())?.trim() ?? ''
        await add.selectOption({index: (await add.locator('option').count()) - 1})
        await expect(panel.getByTestId(`audience-${group}`)).toBeVisible({timeout: 15000})

        await page.reload()
        await page.getByTestId(`field-row-${field}`).click()
        await expect(page.getByTestId('audiences-panel').getByTestId(`audience-${group}`))
            .toBeVisible({timeout: 15000})
    })

    /**
     * A station arriving with its members in a spreadsheet imports them. The story walks the whole
     * wizard and then looks for the imported person in the member list, which is the only place
     * that shows the import did anything.
     *
     * The file uses semicolons, the separator the wizard starts with, and maps at least the name,
     * without which the wizard does not go on. The person is searched for by the name the address is
     * derived from, so one match is one imported member.
     */
    test('members are imported from a file', async ({managerPage: page}) => {
        const surname = unique('Importiert')

        await uploadCsv(page, `Vorname;Nachname\nTestperson;${surname}\n`)

        await mapColumn(page, 'Vorname', 'firstName')
        await mapColumn(page, 'Nachname', 'lastName')

        await page.getByRole('button', {name: 'Vorschau'}).click()
        await expect(page.getByText(/1 Mitglieder erkannt/)).toBeVisible()

        await page.getByRole('button', {name: 'Importieren'}).click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(surname)
        await expect(page.getByTestId('member-row')).toHaveCount(1)
    })

    /**
     * A row struck out in the preview stays out, and reading the same list again adds nobody.
     *
     * <p>Both are what a station does with a list it exports afresh every year: one line belongs to
     * somebody who left, and everybody else is already here. Without either, the second reading left
     * the station with two of everybody.
     *
     * <p>The second walk takes the whole file, struck-out row included: the one already here is
     * passed over and the other joins, which is what the reading is for.
     */
    test('a struck out row is left behind and a second reading adds nobody', async ({managerPage: page}) => {
        const stays = unique('Bleibt')
        const struck = unique('Gestrichen')
        const csv = `Vorname;Nachname\nTestperson;${stays}\nTestperson;${struck}\n`

        async function walkTheWizard() {
            await uploadCsv(page, csv)
            await mapColumn(page, 'Vorname', 'firstName')
            await mapColumn(page, 'Nachname', 'lastName')
            await page.getByRole('button', {name: 'Vorschau'}).click()
            await expect(page.getByTestId('preview-row')).toHaveCount(2)
        }

        await walkTheWizard()
        await page.getByTestId('preview-row').filter({hasText: struck}).getByTestId('toggle-row').click()
        await expect(page.getByTestId('preview-row').filter({hasText: struck})).toHaveClass(/line-through/)

        await page.getByRole('button', {name: 'Importieren'}).click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(stays)
        await expect(page.getByTestId('member-row')).toHaveCount(1)
        await page.getByPlaceholder(/Suche/).first().fill(struck)
        await expect(page.getByTestId('member-row'), 'the struck out row was never imported').toHaveCount(0)

        await walkTheWizard()
        await page.getByRole('button', {name: 'Importieren'}).click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(stays)
        await expect(page.getByTestId('member-row'), 'nobody was doubled').toHaveCount(1)
        await page.getByPlaceholder(/Suche/).first().fill(struck)
        await expect(page.getByTestId('member-row')).toHaveCount(1)
    })

    /**
     * A list read in again updates the people it finds instead of adding them twice, and a row that only
     * partly names somebody waits for a decision before anything is written.
     *
     * <p>The second file names the person by an initial, which fits them but could fit others as well, so the
     * row is open and the import cannot start until it is settled. Updating it with "overwrite" on writes the
     * new answer over the old one, which the member's page then shows.
     */
    test('a second reading updates the member and waits on a partial name', async ({managerPage: page}) => {
        const surname = unique('Abgleich')
        const before = unique('Pollen')
        const after = unique('Nuesse')

        await uploadCsv(page, `Vorname;Nachname;Allergie\nTestperson;${surname};${before}\n`)
        await mapColumn(page, 'Vorname', 'firstName')
        await mapColumn(page, 'Nachname', 'lastName')
        await mapColumn(page, 'Allergie', {label: 'Allergien (Text)'})
        await page.getByRole('button', {name: 'Vorschau'}).click()
        await expect(page.getByTestId('row-state')).toHaveAttribute('data-state', 'NEW')
        await page.getByTestId('commit-import').click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()

        await uploadCsv(page, `Vorname;Nachname;Allergie\nT.;${surname};${after}\n`)
        await mapColumn(page, 'Vorname', 'firstName')
        await mapColumn(page, 'Nachname', 'lastName')
        await mapColumn(page, 'Allergie', {label: 'Allergien (Text)'})
        await page.getByRole('button', {name: 'Vorschau'}).click()

        const row = page.getByTestId('preview-row').first()
        await expect(row.getByTestId('row-state')).toHaveAttribute('data-state', 'POSSIBLE')
        await expect(page.getByTestId('commit-import'), 'an open row holds the import back').toBeDisabled()

        await page.getByTestId('settle-update').click()
        await expect(page.getByTestId('commit-import')).toBeEnabled()
        await expect(row.getByTestId('update-change').first()).toHaveAttribute('data-kept', 'true')
        await page.getByTestId('overwrite-toggle').getByRole('switch').click()
        await expect(row.getByTestId('update-change').first()).toHaveAttribute('data-kept', 'false')

        await page.getByTestId('commit-import').click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()
        await expect(page.getByTestId('done-updated')).toContainText('1')
        await expect(page.getByTestId('done-created')).toContainText('0')

        await openImported(page, surname)
        await expect(page.getByText(after).first(), 'the new answer reached the member').toBeVisible()
    })

    /**
     * Points one column of the file at what it holds, found by the heading it carries.
     *
     * <p>By what the target is worth rather than by what it is called: every column offers "Vorname"
     * twice over, once for the member and once for each of their guardians, and a story picking by
     * name would take whichever came first.
     */
    async function mapColumn(page: Page, column: string, target: string | {label: string}) {
        await page.locator(`[data-testid="mapping-row"][data-column="${column}"]`).first()
            .locator('select').first()
            .selectOption(target)
    }

    /** Puts a file in front of the wizard and carries it to the mapping step. */
    async function uploadCsv(page: Page, csv: string) {
        await page.goto('/org/members/import')
        await page.setInputFiles('input[type="file"]',
            {name: 'mitglieder.csv', mimeType: 'text/csv', buffer: Buffer.from(csv, 'utf-8')})
        await page.getByRole('button', {name: 'Weiter'}).click()
        await expect(page.getByTestId('mapping-row').first()).toBeVisible()
    }

    /** Opens the imported person, found by the surname they were read in under. */
    async function openImported(page: Page, surname: string) {
        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(surname)
        await page.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await page.waitForURL(/\/org\/members\/detail\/\d+/)
    }

    /**
     * A youth list as a station actually keeps one: names, answers to the station's own questions,
     * a group, and a parent on every row. Everything the reading is for at once, because each part
     * of it broke on its own while the parts beside it went on working.
     *
     * <p>The answers are read back off the member rather than off the report the import writes: a
     * count of what was set shows nothing about whether it reached the person it was set on, which is
     * exactly how a mapped question came to be dropped while the wizard showed it had been kept.
     */
    test('a list with questions, a group and a parent is read in whole', async ({managerPage: page}) => {
        const surname = unique('Vollstaendig')
        const parent = unique('Elternteil')
        const allergy = unique('Heuschnupfen')
        const birthday = displayedDay(stationDayAhead(-5600))

        await uploadCsv(page, 'Vorname;Nachname;Allergie;Geburtstag;Kontakt;Telefon;Kontakt Email\n'
            + `Testperson;${surname};${allergy};${birthday};Anja ${parent};01700000000;`
            + `${parent.toLowerCase()}@example.test\n`)

        await mapColumn(page, 'Vorname', 'firstName')
        await mapColumn(page, 'Nachname', 'lastName')
        await mapColumn(page, 'Allergie', {label: 'Allergien (Text)'})
        await mapColumn(page, 'Geburtstag', {label: 'Geburtstag (Geburtsdatum)'})
        await mapColumn(page, 'Kontakt', 'manager:1:firstName')
        await mapColumn(page, 'Telefon', 'manager:1:phone')
        await mapColumn(page, 'Kontakt Email', 'manager:1:email')

        await page.getByRole('button', {name: 'Vorschau'}).click()
        await expect(page.getByText(/1 Mitglieder erkannt/)).toBeVisible()
        await page.getByRole('button', {name: 'Importieren'}).click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()

        await openImported(page, surname)
        await expect(page.getByText(allergy).first(), 'the answer reached the member').toBeVisible()

        await page.getByRole('tab', {name: 'Erziehungsberechtigte'}).click()
        await expect(page.getByTestId('guardian-row'), 'the parent was written down and linked').toHaveCount(1)
        await expect(page.getByTestId('guardian-row').first()).toContainText(parent)
    })

    /**
     * A parent the list gives no address for is still a parent.
     *
     * <p>A youth list carries a telephone number far more often than an address, and a contact
     * without one used to be dropped where it stood: no guardian, no link, and nothing shown. An
     * address is made up for them the same way it is for a member who arrives without one.
     */
    test('a parent without an address is written down all the same', async ({managerPage: page}) => {
        const surname = unique('Ohnemail')
        const parent = unique('Namenlos')

        await uploadCsv(page, `Vorname;Nachname;Kontakt;Telefon\nTestperson;${surname};Bea ${parent};01700000000\n`)

        await mapColumn(page, 'Vorname', 'firstName')
        await mapColumn(page, 'Nachname', 'lastName')
        await mapColumn(page, 'Kontakt', 'manager:1:firstName')
        await mapColumn(page, 'Telefon', 'manager:1:phone')

        await page.getByRole('button', {name: 'Vorschau'}).click()
        await page.getByRole('button', {name: 'Importieren'}).click()
        await expect(page.getByText('Import abgeschlossen')).toBeVisible()

        await openImported(page, surname)
        await page.getByRole('tab', {name: 'Erziehungsberechtigte'}).click()
        await expect(page.getByTestId('guardian-row')).toHaveCount(1)
        await expect(page.getByTestId('guardian-row').first()).toContainText(parent)
    })

    /**
     * The editor that maps a column's answers onto the station's own offers each answer once.
     *
     * <p>A column of thirty rows answered in three ways is three things to map, not thirty. It used
     * to list the first few rows as they stood, so the same answer arrived several times over and
     * the ones further down the file never arrived at all.
     *
     * <p>The question has its own answers, so the target is picked from them rather than typed: one
     * spelled by hand matches nothing, and the value then arrives exactly as the file had it.
     */
    test('the value editor offers every answer of a column once', async ({managerPage: page}) => {
        await uploadCsv(page, 'Vorname;Nachname;Geschlecht\n'
            + 'Eine;Person;m\nZweite;Person;m\nDritte;Person;w\nVierte;Person;m\n')

        await mapColumn(page, 'Geschlecht', {label: 'Geschlecht (Geschlecht)'})
        await page.locator('[data-testid="mapping-row"][data-column="Geschlecht"]')
            .getByRole('button', {name: 'Werte zuordnen'}).click()

        await expect(page.getByTestId('value-map-row'), 'm and w, each once').toHaveCount(2)

        const target = page.getByTestId('value-map-target').first()
        await target.selectOption({label: 'männlich'})
        await expect(target).toHaveValue('männlich')
    })

    /**
     * A station that has to hand a list of its members to somebody else exports one. The story
     * walks the whole picking - export mode, a member, the columns - and takes the file, because a
     * file with nothing in it looks like a success until it is opened.
     */
    test('the member list exports a file', async ({managerPage: page}) => {
        await page.goto('/org/members/list')

        await page.getByRole('button', {name: 'Exportieren'}).click()
        await page.getByRole('checkbox').nth(1).check()
        await page.getByRole('button', {name: 'Weiter'}).click()

        const download = page.waitForEvent('download')
        await page.getByRole('button', {name: 'Exportieren'}).last().click()

        const file = await (await download).path()
        expect(statSync(file!).size).toBeGreaterThan(0)
    })

    /**
     * What a member changes about themselves is not silently taken over: it waits for somebody to
     * look at it. The story reads that list, which is where a station notices a new address.
     */
    test('the changes members made are listed for the manager', async ({managerPage: page}) => {
        await page.goto('/org/members/changes')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        await expect(page.getByRole('tab', {name: 'Offene Änderungen'})).toBeVisible()
    })

    /**
     * What is written about a member is not for everyone who may look at them. The station keeps one
     * helper who may read the members but not their notes, which is the whole point of the story:
     * the manager writes a note and the helper, on the same member, is not even offered the tab.
     *
     * The note is one field per member, so it is kept when the field still holds it after a reload.
     * The helper is cast rather than picked by the note right alone: the right to manage members
     * carries the right to read notes, and the grants show nothing of what they imply.
     */
    test('a note is shown to whoever may read notes and hidden from the rest', async ({managerPage, browser, request}) => {
        const note = unique('Notiz')

        await managerPage.goto('/org/members/list')
        await managerPage.getByTestId('member-row').first().getByRole('link', {name: 'Details'}).click()
        await managerPage.waitForURL(/\/org\/members\/detail\/(\d+)/)
        const id = managerPage.url().match(/detail\/(\d+)/)?.[1]

        await managerPage.getByRole('tab', {name: 'Notizen'}).click()
        await managerPage.getByPlaceholder(/Notiz schreiben/).fill(note)
        await managerPage.getByRole('button', {name: 'Speichern'}).last().click()

        await managerPage.reload()
        await managerPage.getByRole('tab', {name: 'Notizen'}).click()
        await expect(managerPage.getByPlaceholder(/Notiz schreiben/)).toHaveValue(note)

        const helper = (await cast()).plainTeam
        const helperPage = await pageAsThrowaway(browser, request, [], helper)

        await helperPage.goto(`/org/members/detail/${id}`)
        await expect(helperPage.getByTestId('app-shell')).toBeVisible()
        await expect(helperPage.getByRole('tab', {name: 'Notizen'})).toHaveCount(0)
        await expect(helperPage.getByText(note)).toHaveCount(0)

        await helperPage.context().close()
    })

    /**
     * Entering somebody and telling them about it need not happen on the same day, so the wizard
     * offers to hold the mail back. This stack has no mail provider, which is a real way to run an
     * instance and the one case where the offer would promise something that cannot happen: it is
     * left out and the reason put in its place, rather than asked and quietly ignored.
     *
     * What has to hold either way is that nobody is stranded. The member list still offers to send
     * the mail, and sending it there is what makes the link, so a member entered today and written
     * to next month gets a link that has not run out in between.
     */
    /**
     * A child entered without a login of their own gets no address, rather than one made up to look
     * like one. The list has to show that plainly: an empty address, and no offer to write to them,
     * because there is nowhere for that mail to go until a guardian with an address is attached.
     */
    /**
     * Types a name into the list's search box until the list answers with it.
     *
     * <p>The list is rendered by the server, so the box is on screen and focused before Vue is
     * listening to it: a name typed at that moment sits in the field and the list never asks again.
     * Retyping is what the help centre stories already do about the same race.
     */
    async function searchForMember(page: Page, surname: string) {
        const row = page.getByTestId('member-row').filter({hasText: surname}).first()
        await expect(async () => {
            await page.getByPlaceholder(/Suche/).first().fill(surname)
            await expect(row).toBeVisible({timeout: 5000})
        }).toPass({timeout: 30000})
        return row
    }

    /**
     * Clicks on until the wizard shows the account was made.
     *
     * <p>Counting clicks was the trouble: four instant visibility checks ended the walk while a step
     * was still rendering, and the story then looked for a member nobody had created and blamed the
     * list. The wizard shows when it is finished, so that is what to wait for, and the click stops
     * the moment it does.
     */
    async function finishTheWizard(page: Page) {
        const done = page.getByText('Konto erstellt')
        for (let step = 0; step < 6; step += 1) {
            if (await done.isVisible().catch(() => false)) return
            const next = page.getByRole('button', {name: /Weiter|Konto erstellen|Erstellen/}).first()
            if (!await next.isVisible().catch(() => false)) break
            await next.click()
        }
        await expect(done, 'the wizard says the account was made').toBeVisible()
    }

    test('a member entered without a login carries no address', async ({managerPage: page}) => {
        const surname = unique('Ohnezugang')

        await page.goto('/org/members/create')
        await expect(page.getByTestId('app-shell')).toBeVisible()
        await page.getByRole('button', {name: 'Weiter'}).first().click()

        await page.getByPlaceholder('Vorname').fill('Testperson')
        await page.getByPlaceholder('Nachname').fill(surname)

        await page.getByRole('switch').first().click()
        await expect(page.getByPlaceholder('E-Mail-Adresse'), 'without a login there is no address to type')
            .toHaveCount(0)

        await page.getByRole('button', {name: 'Weiter'}).first().click()
        await finishTheWizard(page)

        await page.goto('/org/members/list')
        const row = await searchForMember(page, surname)

        await expect(row, 'no address was invented on the way to the server').not.toContainText('.local')
        await expect(row.getByRole('button', {name: 'Einrichtungs-Mail erneut senden'})).toHaveCount(0)
    })

    test('a member entered today is written to from the list afterwards', async ({managerPage: page}) => {
        const surname = unique('Spaeter')

        await page.goto('/org/members/create')
        await expect(page.getByTestId('app-shell')).toBeVisible()
        await page.getByRole('button', {name: 'Weiter'}).first().click()

        await page.getByPlaceholder('Vorname').fill('Testperson')
        await page.getByPlaceholder('Nachname').fill(surname)
        await page.getByPlaceholder('E-Mail-Adresse').fill(`${surname.toLowerCase()}@example.test`)

        await expect(page.getByTestId('setup-mail-choice')).toHaveCount(0)
        await expect(page.getByTestId('setup-mail-impossible')).toBeVisible()

        await page.getByRole('button', {name: 'Weiter'}).first().click()
        for (let step = 0; step < 4; step += 1) {
            const next = page.getByRole('button', {name: /Weiter|Konto erstellen|Erstellen/}).first()
            if (!await next.isVisible().catch(() => false)) break
            await next.click()
        }

        await page.goto('/org/members/list')
        await page.getByPlaceholder(/Suche/).first().fill(surname)
        const row = page.getByTestId('member-row').first()
        await expect(row).toBeVisible()

        await expect(row.getByTestId('setup-link-expired'), 'nobody was written to yet, so no link has run out')
            .toHaveCount(0)
        await row.getByRole('button', {name: 'Einrichtungs-Mail erneut senden'}).click()

        await page.getByTestId('modal').getByRole('button', {name: 'Erneut senden'}).click()
        await expect(page.getByText('Einrichtungs-Mail wurde erneut versendet.')).toBeVisible()
    })

    /**
     * A permission is not a hidden button: the page has to be unreachable for someone without it,
     * which is what stops a guessed URL from working.
     */
    test('a member without the right cannot open the member list', async ({memberPage: page}) => {
        await page.goto('/org/members/list')

        await expect(page.getByRole('table')).toHaveCount(0)
    })
})
