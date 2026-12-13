/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {TemplateFinanceKind, type LibraryEntry} from '@/api/generated/schema'
import TemplateLibraryModal from './TemplateLibraryModal.vue'

const api = vi.hoisted(() => ({
    libraryEntries: vi.fn(),
    previewLibraryEntry: vi.fn(),
    loadLibraryEntry: vi.fn(),
}))

vi.mock('@/api/templateLibrary', () => api)

const AGREEMENT: LibraryEntry = {
    key: 'rental-agreement',
    name: 'Mietvertrag',
    financeKind: TemplateFinanceKind.RENTAL_AGREEMENT,
    mayLoad: true,
    kindInUse: false,
}

const INVOICE: LibraryEntry = {
    key: 'invoice',
    name: 'Rechnung',
    financeKind: TemplateFinanceKind.INVOICE,
    mayLoad: false,
    kindInUse: true,
}

const RECEIPT: LibraryEntry = {
    key: 'donation-receipt',
    name: 'Zuwendungsbestätigung',
    financeKind: TemplateFinanceKind.DONATION_RECEIPT,
    mayLoad: true,
    kindInUse: true,
}

const DRAWN = {pdfBase64: 'JVBERi0=', missing: [], unprintable: []}

async function open() {
    const modal = await mountSuspended(TemplateLibraryModal, {
        props: {modelValue: true},
        global: {stubs: {Modal: {template: '<div><slot/></div>'}, GeneratedPreview: true}},
    })
    await flushPromises()
    return modal
}

/**
 * The library lists its entries, draws the chosen one with sample data and loads it as a copy; an entry the
 * reader may not load is shown but its load button stays off.
 */
describe('TemplateLibraryModal', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.libraryEntries.mockResolvedValue([AGREEMENT, INVOICE, RECEIPT])
        api.previewLibraryEntry.mockResolvedValue(DRAWN)
        api.loadLibraryEntry.mockResolvedValue({id: 9, name: 'Mietvertrag'})
    })

    it('draws the chosen entry and loads it', async () => {
        const modal = await open()
        const entries = modal.findAll('[data-testid="template-library-entry"]')
        expect(entries).toHaveLength(3)

        await entries[0]!.trigger('click')
        await flushPromises()
        expect(api.previewLibraryEntry).toHaveBeenCalledWith('rental-agreement')
        expect(modal.findComponent({name: 'GeneratedPreview'}).exists()).toBe(true)

        await modal.find('[data-testid="template-library-load"]').trigger('click')
        await flushPromises()
        expect(api.loadLibraryEntry).toHaveBeenCalledWith('rental-agreement')
        expect(modal.emitted('loaded')?.[0]).toEqual([{id: 9, name: 'Mietvertrag'}])
        expect(modal.emitted('update:modelValue')?.[0]).toEqual([false])
    })

    it('keeps an entry the reader may not load from being loaded', async () => {
        const modal = await open()
        await modal.findAll('[data-testid="template-library-entry"]')[1]!.trigger('click')
        await flushPromises()

        expect(modal.find('[data-testid="template-library-finance-only"]').exists()).toBe(true)
        expect(modal.find('[data-testid="template-library-load"]').attributes('disabled')).toBeDefined()
    })

    it('points out that an entry of a kind in use is loaded archived', async () => {
        const modal = await open()
        await modal.findAll('[data-testid="template-library-entry"]')[2]!.trigger('click')
        await flushPromises()

        expect(modal.find('[data-testid="template-library-kind-in-use"]').exists()).toBe(true)
        expect(modal.find('[data-testid="template-library-load"]').attributes('disabled')).toBeUndefined()
    })

    it('draws an entry chosen while another is still drawn, and each entry once', async () => {
        let release: (value: typeof DRAWN) => void = () => {}
        api.previewLibraryEntry.mockImplementationOnce(() => new Promise(resolve => { release = resolve }))
        const modal = await open()
        const entries = modal.findAll('[data-testid="template-library-entry"]')

        await entries[1]!.trigger('click')
        await entries[0]!.trigger('click')
        expect(entries[0]!.attributes('aria-pressed')).toBe('true')
        release(DRAWN)
        await flushPromises()

        expect(api.previewLibraryEntry).toHaveBeenNthCalledWith(1, 'invoice')
        expect(api.previewLibraryEntry).toHaveBeenNthCalledWith(2, 'rental-agreement')
        expect(modal.findComponent({name: 'GeneratedPreview'}).exists()).toBe(true)

        await entries[1]!.trigger('click')
        await flushPromises()
        expect(api.previewLibraryEntry).toHaveBeenCalledTimes(2)
    })
})
