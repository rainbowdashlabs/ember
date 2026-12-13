/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {StationPermission, TemplateFinanceKind} from '@/api/generated/schema'
import LibraryLoadButton from './LibraryLoadButton.vue'

const granted = vi.hoisted(() => ({permissions: new Set<string>()}))
const loadLibraryEntry = vi.hoisted(() => vi.fn())

vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: (permission: string) => granted.permissions.has(permission)}),
}))

vi.mock('@/api/templateLibrary', async (original) => ({
    ...await original<typeof import('@/api/templateLibrary')>(),
    loadLibraryEntry,
}))

async function mount(kind: TemplateFinanceKind) {
    return mountSuspended(LibraryLoadButton, {props: {kind}})
}

/** The library's template of a kind is loaded from where it is missing, by whoever may load that kind. */
describe('LibraryLoadButton', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        loadLibraryEntry.mockResolvedValue({id: 4, name: 'Mietvertrag', archivedAt: null})
    })

    it('loads the rental agreement for an editor of templates', async () => {
        granted.permissions = new Set([StationPermission.DOCUMENT_TEMPLATE_EDIT])
        const button = await mount(TemplateFinanceKind.RENTAL_AGREEMENT)

        await button.find('[data-testid="library-load-kind"]').trigger('click')
        await flushPromises()

        expect(loadLibraryEntry).toHaveBeenCalledWith('rental-agreement')
        expect(button.emitted('loaded')?.[0]?.[0]).toMatchObject({id: 4})
    })

    it('offers an invoice only to whoever also sets up the finances', async () => {
        granted.permissions = new Set([StationPermission.DOCUMENT_TEMPLATE_EDIT])
        expect((await mount(TemplateFinanceKind.INVOICE)).find('[data-testid="library-load-kind"]').exists()).toBe(false)

        granted.permissions = new Set([StationPermission.DOCUMENT_TEMPLATE_EDIT, StationPermission.FINANCE_MANAGER])
        expect((await mount(TemplateFinanceKind.INVOICE)).find('[data-testid="library-load-kind"]').exists()).toBe(true)
    })
})
