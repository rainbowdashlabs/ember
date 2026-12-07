/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {CellContentType, LetterEdgePart, type LetterEdgeResponse} from '@/api/generated/schema'
import type {LetterEdgeSource} from '@/api/letterEdges'
import type {RowEditData} from '@/components/content/blockeditor/EditorRow.vue'
import {toEditRows} from '@/util/blockSwitch'
import LetterEdgeBar from './LetterEdgeBar.vue'

const savedRow = {
    id: 11,
    containerId: 4,
    sortOrder: 0,
    columnLines: false,
    cells: [{id: 12, rowId: 11, sortOrder: 0, widthPercent: 100, contentType: CellContentType.MARKDOWN, content: 'Verband', config: {}}],
}

const variant: LetterEdgeResponse = {
    id: 5, part: LetterEdgePart.HEADER, name: 'Standard', rows: [savedRow], font: 'Hausschrift', outerMm: null,
    gapMm: null, isDefault: true,
    ofAssociation: false, uses: 1, updatedAt: '2026-12-06T10:00:00Z', libraryUid: 'uid',
}

const source: LetterEdgeSource = {list: vi.fn(), create: vi.fn(), update: vi.fn(), remove: vi.fn()}

interface State {
    edgeId: number | null
    rows: RowEditData[]
    font: string | null
    editing: boolean
}

const pictureRow = {
    ...savedRow,
    cells: [{...savedRow.cells[0]!, contentType: CellContentType.IMAGE, content: 'a'.repeat(64)}],
}

const ofAssociation: LetterEdgeResponse = {
    ...variant, id: 6, name: 'Verbandskopf', ofAssociation: true, rows: [pictureRow], libraryUid: 'home',
}

async function bar(state: State, edges: LetterEdgeResponse[] = [variant, ofAssociation]) {
    const view = await mountSuspended(LetterEdgeBar, {
        attachTo: document.body,
        props: {
            title: 'Kopfzeile',
            station: true,
            part: LetterEdgePart.HEADER,
            edges,
            source,
            edgesRoute: 'documents-letter-edges',
            edgeId: state.edgeId,
            rows: state.rows,
            font: state.font,
            editing: state.editing,
            'onUpdate:edgeId': (value: number | null | undefined) => { state.edgeId = value ?? null },
            'onUpdate:rows': (value: RowEditData[]) => { state.rows = value },
            'onUpdate:font': (value: string | null | undefined) => { state.font = value ?? null },
            'onUpdate:editing': (value: boolean) => { state.editing = value },
        },
    })
    return view
}

/** Opens the picker and picks one of its choices, which the dialog shows outside the bar. */
async function pick(view: Awaited<ReturnType<typeof bar>>, value: string) {
    await view.get('[data-testid="letter-edge-choice"]').trigger('click')
    await flushPromises()
    document.querySelector<HTMLElement>(`[data-testid="letter-edge-option-${value}"]`)?.click()
    await flushPromises()
}

/** The bar above the header picks what the part prints: its own rows, a shared variant, or nothing. */
describe('LetterEdgeBar', () => {
    it('prints a picked variant with its rows and its font', async () => {
        const state: State = {edgeId: null, rows: [], font: null, editing: false}
        const view = await bar(state)

        await pick(view, '5')

        expect(state.edgeId).toBe(5)
        expect(state.rows).toHaveLength(1)
        expect(state.font).toBe('Hausschrift')
    })

    it('keeps what a variant printed as the letter\'s own when it is let go', async () => {
        const state: State = {edgeId: 5, rows: toEditRows([savedRow]), font: 'Hausschrift', editing: false}
        const view = await bar(state)

        await view.get('[data-testid="letter-edge-detach"]').trigger('click')

        expect(state.edgeId).toBeNull()
        expect(state.rows).toHaveLength(1)
    })

    it('prints nothing once nothing is picked', async () => {
        const state: State = {edgeId: 5, rows: toEditRows([savedRow]), font: null, editing: false}
        const view = await bar(state)

        await pick(view, 'none')

        expect(state.edgeId).toBeNull()
        expect(state.rows).toEqual([])
    })

    it('keeps an own header as a new variant the letter then prints', async () => {
        vi.mocked(source.create).mockResolvedValue({...variant, id: 9, name: 'Neu', isDefault: false})
        const state: State = {edgeId: null, rows: toEditRows([savedRow]), font: 'Hausschrift', editing: false}
        const view = await bar(state)

        await view.get('[data-testid="letter-edge-keep"]').trigger('click')
        await flushPromises()
        const confirm = [...document.querySelectorAll<HTMLElement>('button')].find(button => button.textContent?.includes('Speichern'))
        confirm?.click()
        await flushPromises()

        expect(source.create).toHaveBeenCalledWith(expect.objectContaining({
            part: LetterEdgePart.HEADER, name: 'Kopfzeile', font: 'Hausschrift', isDefault: false,
        }))
        const sent = vi.mocked(source.create).mock.calls[0]![0]
        expect(sent.rows?.[0]?.cells?.[0]?.content).toBe('Verband')
        expect(sent.rows?.[0]).not.toHaveProperty('containerId')
        expect(state.edgeId).toBe(9)
        expect(view.emitted('created')?.[0]?.[0]).toMatchObject({id: 9})
    })

    it('brings back the own header and font after a variant was only tried', async () => {
        const own = toEditRows([{...savedRow, cells: [{...savedRow.cells[0]!, content: 'Eigener Kopf'}]}])
        const state: State = {edgeId: null, rows: own, font: 'Eigene Schrift', editing: false}
        const view = await bar(state)

        await pick(view, '5')
        await view.setProps({edgeId: state.edgeId, rows: state.rows, font: state.font})
        await pick(view, 'own')

        expect(state.edgeId).toBeNull()
        expect(state.rows).toEqual(own)
        expect(state.font).toBe('Eigene Schrift')
    })

    it('opens the editor for an own header picked while there is none, and closes it for a variant', async () => {
        const state: State = {edgeId: null, rows: [], font: null, editing: false}
        const view = await bar(state)

        await pick(view, 'own')
        expect(state.editing).toBe(true)

        await view.setProps({editing: state.editing})
        await pick(view, '5')
        expect(state.editing).toBe(false)
    })

    it('does not let go of an association\'s variant that shows pictures of its library', async () => {
        const state: State = {edgeId: 6, rows: toEditRows([pictureRow]), font: null, editing: false}
        const view = await bar(state)

        expect(view.find('[data-testid="letter-edge-detach"]').exists()).toBe(false)
        expect(view.find('[data-testid="letter-edge-kept-pictures"]').exists()).toBe(true)
        await view.get('[data-testid="letter-edge-choice"]').trigger('click')
        await flushPromises()
        expect(document.querySelector('[data-testid="letter-edge-option-own"]')?.hasAttribute('disabled')).toBe(true)
        expect(view.find('[data-testid="letter-edge-variant-page"]').exists()).toBe(false)
    })

    it('leads to its own variant on the variant page, opened for it', async () => {
        const state: State = {edgeId: 5, rows: toEditRows([savedRow]), font: null, editing: false}
        const view = await bar(state)

        expect(view.get('[data-testid="letter-edge-variant-page"]').attributes('href')).toContain('edit=5')
    })

    it('still shows and lets go of a variant missing from the list', async () => {
        const state: State = {edgeId: 42, rows: toEditRows([savedRow]), font: null, editing: false}
        const view = await bar(state, [])

        expect(view.get('[data-testid="letter-edge-choice"]').text()).toBe('Variante')
        await view.get('[data-testid="letter-edge-detach"]').trigger('click')
        expect(state.edgeId).toBeNull()
        expect(state.rows).toHaveLength(1)
    })
})
