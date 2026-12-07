/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {readFileSync} from 'node:fs'
import {fileURLToPath} from 'node:url'
import type {Locator, Page} from '@playwright/test'
import {test, expect, apiHeaders} from './fixtures/auth'
import {stationDayAhead} from './fixtures/stationDay'
import {ownMember} from './fixtures/ownMember'
import {unique} from './fixtures/unique'

/**
 * Adds a row of the given number of columns at the top of a block editor.
 *
 * @param area    the part of the letter the editor writes
 * @param columns how many columns the row has
 */
async function addRow(area: Locator, columns: number) {
    await area.getByRole('button', {name: 'Zeile hinzufügen'}).first().click()
    await area.page().getByTestId(`add-row-columns-${columns}`).click()
}

/**
 * Writes a text block: picks the text kind in an empty block, opens its editor and types, putting the
 * placeholders in with the picker above the text, found by searching for their key.
 *
 * @param area  the part of the letter the editor writes
 * @param parts the words, and the placeholders by their key written as `{key}`
 */
async function writeText(area: Locator, parts: string[]) {
    await area.getByRole('button', {name: 'Text', exact: true}).first().click()
    await area.getByRole('button', {name: 'Text bearbeiten'}).last().click()
    const dialog = area.page().getByRole('dialog').filter({has: area.page().locator('.markdown-editor-content')})
    const text = dialog.locator('.markdown-editor-content .tiptap')
    for (const part of parts) {
        const key = /^\{(.+)}$/.exec(part)?.[1]
        if (key) {
            const picker = dialog.getByTestId('placeholder-picker')
            await picker.getByTestId('placeholder-picker-search').locator('input').fill(key)
            await picker.getByTestId(`placeholder-${key}`).click()
        } else {
            await text.click()
            await area.page().keyboard.press('End')
            await area.page().keyboard.type(part)
        }
    }
    await dialog.getByRole('button', {name: 'Schließen'}).click()
    await expect(dialog).toBeHidden()
}

/**
 * Sets up the certificate of membership the way a station would: a header with the logo beside the
 * station's name, a body with the member's name and a pronoun as chips, open for self service with the
 * usual wait of 30 days.
 *
 * @param page a page of somebody who may write templates
 * @param name what the template is called
 */
async function setUpCertificate(page: Page, name: string) {
    await page.goto('/station/documents/templates')
    await page.getByTestId('template-new').click()
    await page.waitForURL(/\/station\/documents\/templates\/new/)
    await page.getByTestId('template-name').fill(name)

    await page.getByRole('tab', {name: 'Brief'}).click()
    const header = page.getByTestId('letter-header')
    await header.getByTestId('letter-edge-open').click()
    await addRow(header, 2)
    await header.getByRole('button', {name: 'Bild', exact: true}).first().click()
    await header.getByTestId('cell-image-logo').click()
    await writeText(header, ['Jugendfeuerwehr ', '{station.name}'])
    await page.getByTestId('letter-edge-bar-header').getByTestId('letter-edge-done').click()
    await expect(header.locator('.placeholder-chip')).toHaveCount(1)

    const body = page.getByTestId('letter-body')
    await addRow(body, 1)
    await writeText(body, [
        'Hiermit bestätigen wir, dass ', '{member.fullName}', ' aktives Mitglied ist. ',
        '{pronoun.subject.start}', ' nimmt regelmäßig teil.',
    ])
    await expect(body.locator('.placeholder-chip')).toHaveCount(2)

    await page.getByRole('tab', {name: 'Für wen'}).click()
    await page.getByTestId('template-self-service').getByRole('switch').click()
    await expect(page.getByTestId('template-cooldown')).toHaveValue('30')

    await page.getByTestId('template-save').click()
    await page.waitForURL(/\/station\/documents\/templates\/\d+/)
    await expect(page.getByText('Version 1')).toBeVisible()
}

/**
 * Document templates: a letter set up once in Ember, turned into a PDF for a member and filed with
 * them, by a manager from the member page and by the member themselves from their own documents.
 */
test.describe('Document templates', () => {

    test('a certificate is set up, generated for a member and through self service until the wait', async ({managerPage, memberPage}) => {
        const name = unique('Bescheinigung')
        await setUpCertificate(managerPage, name)

        await managerPage.getByRole('tab', {name: 'Vorschau'}).click()
        await managerPage.getByTestId('template-preview').click()
        await expect(managerPage.getByTestId('generated-preview')).toBeVisible()

        const member = await ownMember(managerPage, 'Zertifikat')
        await managerPage.goto(`/station/members/detail/${member.memberId}`)
        await managerPage.getByRole('tab', {name: 'Dokumente'}).first().click()
        await managerPage.getByTestId('document-generate-open').click()
        const dialog = managerPage.getByTestId('generate-document-modal')
        await dialog.getByTestId('template-choice-open').click()
        const picker = managerPage.getByTestId('template-picker')
        await picker.getByTestId('template-search').locator('input').fill(name)
        await picker.getByTestId('template-tile').filter({hasText: name}).getByTestId('template-tile-choose').click()
        await expect(dialog.getByTestId('generated-preview')).toBeVisible()
        await dialog.getByTestId('generate-file').click()
        await expect(managerPage.getByText('Dokument erstellt und abgelegt.')).toBeVisible()
        await expect(managerPage.getByText(name).first()).toBeVisible()

        await memberPage.goto('/station/documents/self-service')
        const offer = memberPage.getByTestId('self-service-offer').filter({hasText: name})
        await offer.getByTestId('self-service-generate').click()
        const created = memberPage.getByRole('dialog')
        await expect(created.getByTestId('file-view')).toBeVisible()
        await memberPage.keyboard.press('Escape')
        await expect(created).toBeHidden()
        await expect(offer.getByText(/Wieder möglich ab/)).toBeVisible()

        await offer.getByTestId('self-service-generate').click()
        await expect(memberPage.getByTestId('self-service-documents')
            .getByText(/kann wieder erstellt werden ab/)).toBeVisible()

        await memberPage.goto('/station/documents')
        await expect(memberPage.getByText(name).first()).toBeVisible()
    })

    test('a header kept as a variant reaches the template once the variant is changed', async ({managerPage}) => {
        const name = unique('Briefkopf')
        await managerPage.goto('/station/documents/templates')
        await managerPage.getByTestId('template-new').click()
        await managerPage.waitForURL(/\/station\/documents\/templates\/new/)
        await managerPage.getByTestId('template-name').fill(unique('Mit Briefkopf'))
        await managerPage.getByRole('tab', {name: 'Brief'}).click()

        const header = managerPage.getByTestId('letter-header')
        const bar = managerPage.getByTestId('letter-edge-bar-header')
        await header.getByTestId('letter-edge-open').click()
        await addRow(header, 1)
        await writeText(header, ['Kopf vorher'])
        await bar.getByTestId('letter-edge-done').click()
        await bar.getByTestId('letter-edge-keep').click()
        const naming = managerPage.getByRole('dialog')
        await naming.getByRole('textbox').fill(name)
        await naming.getByRole('button', {name: 'Speichern'}).click()
        await expect(bar.getByTestId('letter-edge-detach')).toBeVisible()
        await managerPage.getByTestId('template-save').click()
        await managerPage.waitForURL(/\/station\/documents\/templates\/\d+/)
        const templateUrl = managerPage.url()

        await managerPage.goto('/station/documents/letterheads')
        const card = managerPage.locator('article').filter({hasText: name})
        await expect(card.getByTestId('letter-edge-uses')).toHaveText(/^\s*1\s*$/)
        await card.getByRole('button', {name: 'Aktionen'}).click()
        await managerPage.getByRole('menu').getByText('Bearbeiten').click()
        const edit = managerPage.getByTestId('letter-edge-dialog')
        await addRow(edit, 1)
        await writeText(edit, ['Kopf nachher'])
        await edit.getByTestId('letter-edge-save').click()
        await managerPage.getByTestId('letter-edge-save-confirm').click()
        await expect(edit).toBeHidden()

        await managerPage.goto(templateUrl)
        await managerPage.getByRole('tab', {name: 'Brief'}).click()
        await expect(managerPage.getByTestId('letter-header')).toContainText('Kopf nachher')
        await expect(managerPage.getByText('Version 2')).toBeVisible()
    })

    /**
     * The page a station sets for new letter templates is the one a new template starts with. The story puts the
     * fixed defaults back at its end, since the stories share the seeded station. A story running at the same time
     * that creates a letter starts with these values for that moment; none of them looks at the page.
     */
    test('a new letter template starts with the page the station set for new templates', async ({managerPage}) => {
        const headers = await apiHeaders(managerPage)
        try {
            await managerPage.goto('/station/documents/page-defaults')
            const settings = managerPage.getByTestId('letter-page-defaults')
            await settings.getByTestId('page-marginLeftMm').fill('27')
            await settings.getByTestId('page-headerGapMm').fill('14')
            const [saved] = await Promise.all([
                managerPage.waitForResponse(response =>
                    response.url().endsWith('/letter-page-default') && response.request().method() === 'PUT'),
                managerPage.getByTestId('letter-page-defaults-save').click(),
            ])
            expect(saved.status(), await saved.text()).toBe(200)

            await managerPage.goto('/station/documents/templates')
            await managerPage.getByTestId('template-new').click()
            await managerPage.waitForURL(/\/station\/documents\/templates\/new/)
            await managerPage.getByRole('tab', {name: 'Brief'}).click()
            await expect(managerPage.getByTestId('page-marginLeftMm')).toHaveValue('27')
            await expect(managerPage.getByTestId('page-headerGapMm')).toHaveValue('14')
        } finally {
            await managerPage.request.put('/api/v1/letter-page-default', {
                headers,
                data: {
                    marginTopMm: 15, marginBottomMm: 12, marginLeftMm: 20, marginRightMm: 20, fontSizePt: 10,
                    bodyFont: null, headerFont: null, footerFont: null, headerGapMm: 8, footerGapMm: 8,
                },
            })
        }
    })

    test('a Word form becomes a template that asks for what the member data does not hold', async ({managerPage}) => {
        const name = unique('Änderungsmeldung')
        await managerPage.goto('/station/documents/templates')
        await managerPage.getByTestId('template-import-form-file').setInputFiles({
            name: `${name}.docx`,
            mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
            buffer: readFileSync(CHANGE_FORM),
        })
        const report = managerPage.getByTestId('form-import-report')
        await expect(report).toContainText('Aus den Daten des Mitglieds: Verein, Bearbeiter, Datum, Name, Vorname')
        await expect(report).toContainText('Beim Erstellen abgefragt: ist am, aus dem Verein ausgetreten')
        await report.getByTestId('form-import-open').click()
        await managerPage.waitForURL(/\/station\/documents\/templates\/\d+/)
        await managerPage.getByRole('tab', {name: 'Abfragen'}).click()
        await expect(managerPage.getByTestId('template-question-label').first()).toHaveValue('ist am')

        const member = await ownMember(managerPage, 'Formular')
        await managerPage.goto(`/station/members/detail/${member.memberId}`)
        await managerPage.getByRole('tab', {name: 'Dokumente'}).first().click()
        await managerPage.getByTestId('document-generate-open').click()
        const dialog = managerPage.getByTestId('generate-document-modal')
        await dialog.getByTestId('template-choice-open').click()
        const picker = managerPage.getByTestId('template-picker')
        await picker.getByTestId('template-search').locator('input').fill(name)
        await picker.getByTestId('template-tile').filter({hasText: name}).getByTestId('template-tile-choose').click()
        const answers = dialog.getByTestId('generation-answers')
        await answers.getByTestId('generation-answer-ist_am').fill(stationDayAhead(-60))
        await answers.getByTestId('generation-answer-aus_dem_verein_ausgetreten').locator('input').check()
        await answers.getByTestId('generation-answer-sonstiges').fill('Umzug')
        await expect(dialog.getByTestId('generated-preview')).toBeVisible()
        await dialog.getByTestId('generate-file').click()
        await expect(managerPage.getByText('Dokument erstellt und abgelegt.')).toBeVisible()
    })

    test('a form in a font the station lacks is compared with its replacement before it is converted', async ({managerPage}) => {
        const name = unique('Schriftprobe')
        await managerPage.goto('/station/documents/templates')
        await managerPage.getByTestId('template-import-form-file').setInputFiles({
            name: `${name}.docx`,
            mimeType: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
            buffer: readFileSync(CHANGE_FORM_FRUTIGER),
        })
        const choice = managerPage.getByTestId('form-font-choice')
        await expect(choice.getByTestId('form-preview-original').locator('canvas')).toBeVisible()
        await expect(choice.getByTestId('form-preview-replaced').locator('canvas')).toBeVisible()
        await choice.getByTestId('form-font-Frutiger 45 Light-size').fill('95')
        await choice.getByTestId('form-preview-refresh').click()
        await expect(choice.getByTestId('form-preview-refresh')).toBeEnabled()
        await choice.getByTestId('form-font-confirm').click()
        await expect(managerPage.getByTestId('form-import-report')).toContainText('Frutiger 45 Light durch Open Sans Light (95 %)')
    })
})

/** The neutral stand-in of a change notification the backend tests read too. */
const CHANGE_FORM = fileURLToPath(new URL('../../src/test/resources/generator/change-form.docx', import.meta.url))

/** The same form with its text set in a font no station has. */
const CHANGE_FORM_FRUTIGER =
    fileURLToPath(new URL('../../src/test/resources/generator/change-form-frutiger.docx', import.meta.url))
