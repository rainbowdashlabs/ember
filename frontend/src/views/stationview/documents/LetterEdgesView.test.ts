/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {CellContentType, DocumentLanguage, LetterEdgePart, type LetterEdgeResponse} from '@/api/generated/schema'
import type {LetterEdgeSource} from '@/api/letterEdges'
import LetterEdgesView from './LetterEdgesView.vue'
import {STATION_TEMPLATE_SCREENS, type TemplateScreens} from './templateScreens'

vi.mock('@/components/documents/generation', () => ({
    audienceLists: () => Promise.resolve({groups: [], tags: []}),
}))

function edge(id: number, part: LetterEdgePart, changes: Partial<LetterEdgeResponse> = {}): LetterEdgeResponse {
    return {
        id,
        part,
        name: `Variante ${id}`,
        rows: [],
        font: null,
        outerMm: null,
        gapMm: null,
        isDefault: false,
        ofAssociation: false,
        uses: 0,
        updatedAt: '2026-12-06T10:00:00Z',
        libraryUid: 'station-uid',
        ...changes,
    }
}

const list = vi.fn<LetterEdgeSource['list']>()
const update = vi.fn<LetterEdgeSource['update']>()
const create = vi.fn<LetterEdgeSource['create']>()
const remove = vi.fn<LetterEdgeSource['remove']>()

const savedRow = {
    id: 11,
    containerId: 4,
    sortOrder: 0,
    columnLines: false,
    cells: [{id: 12, rowId: 11, sortOrder: 0, widthPercent: 100, contentType: CellContentType.MARKDOWN, content: 'Feuerwehr', config: {}}],
}

const screens: TemplateScreens = {
    ...STATION_TEMPLATE_SCREENS,
    source: {
        ...STATION_TEMPLATE_SCREENS.source,
        catalogue: () => Promise.resolve({
            placeholders: [], dateFormats: [], dateTokens: [], letterParts: [], language: DocumentLanguage.DE, purposes: [],
        }),
    },
    fonts: {...STATION_TEMPLATE_SCREENS.fonts, list: () => Promise.reject(new Error('no fonts'))},
    edges: {list, update, create, remove},
}

/** The page lists headers and footers apart, marks the standard one and leaves the association's alone. */
describe('LetterEdgesView', () => {
    beforeEach(() => {
        list.mockReset()
        update.mockReset()
        create.mockReset()
        remove.mockReset()
    })

    async function mounted(edges: LetterEdgeResponse[]) {
        list.mockResolvedValue(edges)
        const view = await mountSuspended(LetterEdgesView, {props: {screens}, attachTo: document.body})
        await flushPromises()
        return view
    }

    async function choose(id: number, entry: string) {
        const trigger = document.querySelector<HTMLElement>(`[data-testid="letter-edge-menu-${id}-trigger"]`)
        trigger?.click()
        await flushPromises()
        const item = [...document.querySelectorAll<HTMLElement>('[role="menu"] button, [role="menu"] a')]
            .find(button => button.textContent?.includes(entry))
        item?.click()
        await flushPromises()
    }

    it('sends the rows of a variant made standard in the shape a request takes', async () => {
        const view = await mounted([edge(1, LetterEdgePart.HEADER, {rows: [savedRow]})])
        update.mockResolvedValue(edge(1, LetterEdgePart.HEADER, {isDefault: true}))

        await choose(1, 'Als Standard setzen')

        const [id, request] = update.mock.calls[0]!
        expect(id).toBe(1)
        expect(request.isDefault).toBe(true)
        const [row] = request.rows ?? []
        expect(row).not.toHaveProperty('containerId')
        expect(row?.cells?.[0]).not.toHaveProperty('rowId')
        expect(row?.cells?.[0]?.content).toBe('Feuerwehr')
        view.unmount()
    })

    it('names a copy after the variant, counted on where the name is taken', async () => {
        const view = await mounted([
            edge(1, LetterEdgePart.FOOTER, {name: 'Fuß', isDefault: true}),
            edge(2, LetterEdgePart.FOOTER, {name: 'Kopie von Fuß'}),
        ])
        create.mockResolvedValue(edge(3, LetterEdgePart.FOOTER))

        await choose(1, 'Kopieren')

        expect(create.mock.calls[0]![0]).toMatchObject({name: 'Kopie 2 von Fuß', isDefault: false, part: LetterEdgePart.FOOTER})
        view.unmount()
    })

    it('deletes a variant once the question is answered', async () => {
        const view = await mounted([edge(1, LetterEdgePart.HEADER)])
        remove.mockResolvedValue()

        await choose(1, 'Löschen')
        expect(remove).not.toHaveBeenCalled()
        document.querySelector<HTMLElement>('[data-testid="letter-edge-delete-confirm"]')?.click()
        await flushPromises()

        expect(remove).toHaveBeenCalledWith(1)
        view.unmount()
    })

    it('asks before saving a change that templates in use take', async () => {
        const view = await mounted([edge(1, LetterEdgePart.HEADER, {uses: 2})])
        update.mockResolvedValue(edge(1, LetterEdgePart.HEADER, {uses: 2}))

        await choose(1, 'Bearbeiten')
        expect(document.querySelector('[data-testid="letter-edge-reach"]')?.textContent).toContain('(2)')
        document.querySelector<HTMLElement>('[data-testid="letter-edge-save"]')?.click()
        await flushPromises()
        expect(update).not.toHaveBeenCalled()

        document.querySelector<HTMLElement>('[data-testid="letter-edge-save-confirm"]')?.click()
        await flushPromises()
        expect(update).toHaveBeenCalledOnce()
        view.unmount()
    })

    it('lists headers and footers apart, the standard one starred and the association\'s without a menu', async () => {
        const view = await mounted([
            edge(1, LetterEdgePart.HEADER, {isDefault: true, uses: 3}),
            edge(2, LetterEdgePart.HEADER, {ofAssociation: true}),
            edge(3, LetterEdgePart.FOOTER),
        ])

        const headers = view.get('[data-testid="letter-edges-header"]')
        expect(headers.find('[data-testid="letter-edge-1"]').exists()).toBe(true)
        expect(headers.find('[data-testid="letter-edge-1"] [data-testid="letter-edge-default"]').exists()).toBe(true)
        expect(headers.get('[data-testid="letter-edge-1"] [data-testid="letter-edge-uses"]').text()).toContain('3')
        expect(headers.find('[data-testid="letter-edge-menu-1-trigger"]').exists()).toBe(true)
        expect(headers.find('[data-testid="letter-edge-menu-2-trigger"]').exists()).toBe(false)
        expect(headers.get('[data-testid="letter-edge-2"]').text()).toContain('Verband')
        expect(view.get('[data-testid="letter-edges-footer"]').find('[data-testid="letter-edge-3"]').exists()).toBe(true)
        view.unmount()
    })
})
