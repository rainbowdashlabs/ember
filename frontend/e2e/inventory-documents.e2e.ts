/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {test, expect, apiHeaders, type Page} from './fixtures/auth'
import {must} from './fixtures/must'

/** A file the demo seeder puts in the main station's library, which is what the kind's document is picked from. */
const SEEDED_FILE = 'fahrzeug.png'

/** One inventory as the summary endpoint lists it. */
interface Summary {
    id: number
    name: string
}

/** The seeded collection, which holds kinds and pieces of those kinds. */
async function theSeededCollection(page: Page): Promise<Summary> {
    const headers = await apiHeaders(page)
    const all: Summary[] = await page.request.get('/api/v1/inventories/summary', {headers}).then(r => r.json())
    return must(all.find(entry => entry.name === 'Gemeindematerial'), 'the demo data holds the mixed inventory')
}

/** A kind of the inventory together with one piece of it, read the way the inventory pages read them. */
async function aKindWithAPiece(page: Page, inventoryId: number): Promise<{kindId: number; pieceId: number}> {
    const headers = await apiHeaders(page)
    const kinds: {id: number}[] = await page.request.get(`/api/v1/inventories/${inventoryId}/arts`, {headers})
        .then(r => r.json())
    const items: {id: number; artId: number | null}[] = await page.request
        .get(`/api/v1/inventories/${inventoryId}/items`, {headers}).then(r => r.json())
    const piece = must(items.find(item => kinds.some(kind => kind.id === item.artId)), 'a piece that has a kind')
    return {kindId: must(piece.artId, 'the kind of that piece'), pieceId: piece.id}
}

test.describe('Inventory documents', () => {
    /**
     * A document hung on a kind on the edit page is found on the page of every piece of that kind.
     *
     * <p>The walk is the one an editor takes: the kind's menu opens its documents, a file is picked out of the
     * library, and the piece page lists it among the documents it takes from its kind, marked as such. The
     * document this story made is taken off again by its own id, since the stories share the seeded inventory.
     */
    test('a document of a kind shows on its pieces', async ({managerPage: page}) => {
        const collection = await theSeededCollection(page)
        const {kindId, pieceId} = await aKindWithAPiece(page, collection.id)

        await page.goto(`/station/inventory/edit/${collection.id}`)
        await page.getByTestId(`art-menu-${kindId}-trigger`).click()
        await page.getByTestId(`art-documents-${kindId}`).click()
        const dialog = page.getByTestId('art-documents-dialog')
        await expect(dialog).toBeVisible()

        const [attached] = await Promise.all([
            page.waitForResponse(response =>
                response.url().endsWith(`/arts/${kindId}/attachments`) && response.request().method() === 'POST'),
            dialog.getByRole('button', {name: 'Datei anhängen'}).click()
                .then(() => page.getByTestId('media-file').filter({hasText: SEEDED_FILE}).first().click()),
        ])
        expect(attached.status(), await attached.text()).toBe(201)
        const documentId = (await attached.json()).id as number

        try {
            await page.goto(`/station/inventory/item/${pieceId}`)
            const row = page.locator(`[data-testid="attachment-row"][data-attachment="${documentId}"]`)
            await expect(row).toBeVisible()
            await expect(row.getByTestId('attachment-source-badge')).toHaveText('Art')
        } finally {
            const headers = await apiHeaders(page)
            await page.request.delete(
                `/api/v1/inventories/${collection.id}/arts/${kindId}/attachments/${documentId}`, {headers})
        }
    })
})
