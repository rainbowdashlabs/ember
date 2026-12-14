/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders} from './fixtures/auth'
import {unique} from './fixtures/unique'

test.describe.serial('Built-in pages in the page list', () => {
    /**
     * The calendar is one of the pages Ember builds itself, and it stands in the page list among the organisation's own pages.
     * A manager gives it a name of its own and the public sidebar shows that name; the eye takes it off the public
     * site and puts it back. The story leaves the calendar as it found it, since other stories read it.
     */
    test('a built-in page is renamed and hidden from the page list', async ({managerPage: page, page: visitor}) => {
        const name = unique('Termine')
        const row = page.getByTestId('public-section-row-CALENDAR')
        const eye = page.getByTestId('public-section-shown-CALENDAR')
        const rename = async (title: string) => {
            await row.getByRole('button', {name: 'Aktionen zur Seite'}).click()
            await page.getByRole('button', {name: 'Umbenennen'}).click()
            const dialog = page.getByTestId('rename-public-section')
            await dialog.getByRole('textbox').fill(title)
            await dialog.getByRole('button', {name: 'Speichern'}).click()
        }

        await page.goto('/org/pages')
        await expect(row).toBeVisible()
        try {
            await rename(name)
            await expect(row.getByText(name)).toBeVisible()

            await visitor.goto('/public/org/jugendfeuerwehr-musterstadt')
            await expect(visitor.getByRole('link', {name})).toBeVisible()

            await eye.click()
            await expect(row.getByText('Ausgeblendet')).toBeVisible()
            await visitor.reload()
            await expect(visitor.getByText('Jugendfeuerwehr Musterstadt').first()).toBeVisible()
            await expect(visitor.getByRole('link', {name})).toHaveCount(0)
        } finally {
            await page.reload()
            await expect(row.getByText(/Veröffentlicht|Ausgeblendet/)).toBeVisible()
            if (await row.getByText('Ausgeblendet').count() > 0) await eye.click()
            await expect(row.getByText('Veröffentlicht', {exact: true})).toBeVisible()
            await rename('')
            await expect(row.getByText('Kalender')).toBeVisible()
        }
    })

    /**
     * Pages and built-in pages share one order, and the public sidebar follows it. The story puts the calendar at
     * the top through the same request the page list sends after a drag, sees the list and the public sidebar
     * agree, and puts the order back the way it found it. The order it reads back follows the page list's own rule:
     * by place, a page before a built-in page where two share one.
     */
    test('the public sidebar follows the order of the page list', async ({managerPage: page, page: visitor}) => {
        await page.goto('/org/pages')
        const headers = await apiHeaders(page)
        const listed = await (await page.request.get('/api/v1/pages', {headers})).json() as
            {pages: Array<{id: number, parentId: number | null, sortOrder: number}>}
        const sections = await (await page.request.get('/api/v1/pages/site/sections', {headers})).json() as
            Array<{section: string, sortOrder: number}>
        const original: Array<{pageId?: number, section?: string}> = [
            ...listed.pages.filter(entry => entry.parentId == null)
                .map(entry => ({order: entry.sortOrder, tie: entry.id, entry: {pageId: entry.id}})),
            ...sections.map(entry => ({order: entry.sortOrder, tie: Number.MAX_SAFE_INTEGER, entry: {section: entry.section}})),
        ].sort((a, b) => a.order - b.order || a.tie - b.tie).map(item => item.entry)
        const calendarFirst = [{section: 'CALENDAR'}, ...original.filter(entry => entry.section !== 'CALENDAR')]

        try {
            const moved = await page.request.put('/api/v1/pages/site/order', {headers, data: {entries: calendarFirst}})
            expect(moved.ok()).toBeTruthy()

            await page.reload()
            await expect(page.locator('[data-testid="page-row"], [data-testid^="public-section-row-"]').first())
                .toHaveAttribute('data-testid', 'public-section-row-CALENDAR')

            await visitor.goto('/public/org/jugendfeuerwehr-musterstadt')
            const calendar = visitor.getByRole('link', {name: 'Kalender', exact: true})
            const blog = visitor.getByRole('link', {name: 'Blog', exact: true})
            await expect(calendar).toBeVisible()
            await expect(blog).toBeVisible()
            expect((await calendar.boundingBox())!.y).toBeLessThan((await blog.boundingBox())!.y)
        } finally {
            const restored = await page.request.put('/api/v1/pages/site/order', {headers, data: {entries: original}})
            expect(restored.ok()).toBeTruthy()
        }
    })
})

test.describe('Pages', () => {
    /**
     * A page starts as a draft, which is the whole reason the list distinguishes the two: nothing
     * a manager writes is public until they say so. The story writes one and then publishes it, through
     * the visibility chooser that now holds that decision, and reloads, because a badge that
     * changes only in the open page has published nothing.
     */
    test('a page is created as a draft and published', async ({managerPage: page}) => {
        const title = unique('Seite')

        await page.goto('/org/pages')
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
        await page.goto('/org/pages')

        await expect(page.getByTestId('app-shell')).toBeVisible()
        expect(page.url()).toContain('/org/pages')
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
        await page.goto('/public/org/jugendfeuerwehr-musterstadt/page/komponenten-schaukasten')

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
        await page.goto('/org/media')

        await expect(page.getByTestId('app-shell')).toBeVisible()
    })
})
