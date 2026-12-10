/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect} from './fixtures/auth'
import {unique} from './fixtures/unique'

test.describe('Pages', () => {
    /**
     * A page starts as a draft, which is the whole reason the list distinguishes the two: nothing
     * a manager writes is public until they say so. The story writes one and then publishes it, through
     * the visibility chooser that now holds that decision, and reloads, because a badge that
     * changes only in the open page has published nothing.
     */
    test('a page is created as a draft and published', async ({managerPage: page}) => {
        const title = unique('Seite')

        await page.goto('/station/pages')
        await page.getByRole('button', {name: 'Seite erstellen'}).click()

        await page.getByRole('textbox').first().fill(title)
        await page.getByRole('button', {name: /Speichern|Erstellen|Anlegen/}).last().click()

        const row = page.getByTestId('page-row').filter({hasText: title})
        await expect(row.getByText('Entwurf')).toBeVisible()

        await row.getByRole('button', {name: 'Aktionen zur Seite'}).click()
        await page.getByRole('button', {name: 'Sichtbarkeit ändern'}).click()
        const visibility = page.getByTestId('modal')
        await visibility.getByText('Alle', {exact: true}).click()
        await visibility.getByRole('button', {name: 'Speichern'}).click()
        await expect(row.getByText('Veröffentlicht', {exact: true})).toBeVisible()

        await page.reload()
        await expect(row.getByText('Veröffentlicht', {exact: true})).toBeVisible()
    })

    test('the public pages of the station are reachable', async ({managerPage: page}) => {
        await page.goto('/station/pages')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        expect(page.url()).toContain('/station/pages')
    })

    /**
     * A public page can carry a poll, and a stranger can answer it. The story answers as nobody at
     * all - no session, the way a visitor arrives - and the page thanks them for it, which is what
     * shows the answer was taken.
     *
     * Under a full suite the page's question about the station sometimes comes back short and it offers
     * another go, which the story presses as a reader would. A poll's choices are rows to click, and
     * answering as a stranger also means agreeing to what is done with the answer.
     */
    test('a poll on a public page takes an answer from a stranger', async ({page}) => {
        await page.goto('/public/station/jugendfeuerwehr-musterstadt/page/komponenten-schaukasten')

        const retry = page.getByRole('button', {name: 'Erneut versuchen'})
        if (await retry.count() > 0) await retry.click()

        const submit = page.getByRole('button', {name: 'Absenden'}).first()
        await expect(submit).toBeVisible()

        await page.getByText('Filmabend').first().click()
        await page.getByRole('checkbox').first().check()
        await submit.click()

        await expect(page.getByText(/Deine Antwort wurde übermittelt|bereits ausgefüllt/)).toBeVisible()
    })

    /**
     * The files a page draws on no longer live under the pages: they are the station's media, and
     * the story follows them to their own address. What a page does with them is asserted where
     * the library is tested, in `media.e2e.ts`.
     */
    test('the files behind the public pages are reachable', async ({managerPage: page}) => {
        await page.goto('/station/media')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })
})
