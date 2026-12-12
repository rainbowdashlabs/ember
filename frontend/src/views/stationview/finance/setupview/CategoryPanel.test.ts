/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import {CategoryDirection, ReceiptKind, type FinanceCategory} from '@/api/generated/schema'
import {createFinanceCategory} from '@/test/mocks/factories'
import {menuEntry} from '@/test/actionsMenu'
import CategoryPanel from './CategoryPanel.vue'
import CategoryDialog from './CategoryDialog.vue'

const api = vi.hoisted(() => ({
    createCategory: vi.fn(async () => ({})),
    updateCategory: vi.fn(async () => ({})),
    removeCategory: vi.fn(async () => {}),
    setCategoryArchived: vi.fn(async () => ({})),
}))

vi.mock('@/api/finance', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})
const stubs = {Modal: {template: '<div><slot/></div>'}}

const DUES = createFinanceCategory({id: 1, name: 'Beiträge', direction: CategoryDirection.INCOME})
const YOUTH = createFinanceCategory({id: 2, name: 'Jugend', parentId: 1, direction: CategoryDirection.INCOME})
const GEAR = createFinanceCategory({id: 3, name: 'Ausrüstung'})
const CATEGORIES = [GEAR, YOUTH, DUES]

beforeEach(() => vi.clearAllMocks())

describe('the category list', () => {
    function panel(onChanged = vi.fn()) {
        return mount(CategoryPanel, {props: {categories: CATEGORIES, onChanged}, global: {plugins: [i18n()], stubs}})
    }

    it('shows each category below its parent, with its direction', () => {
        const rows = panel().findAll('[data-testid^="finance-category-"][class*="flex"]')
            .filter(row => /^finance-category-\d+$/.test(row.attributes('data-testid') ?? ''))

        expect(rows.map(row => row.attributes('data-testid'))).toEqual(['finance-category-3', 'finance-category-1', 'finance-category-2'])
        expect(rows[2]!.classes()).toContain('ml-6')
        expect(rows[1]!.text()).toContain('Einnahmen')
    })

    it('archives a category and reloads', async () => {
        const onChanged = vi.fn()
        await (await menuEntry(panel(onChanged), 'finance-category-menu-3', 'finance-category-archive-3')).trigger('click')
        await flushPromises()

        expect(api.setCategoryArchived).toHaveBeenCalledWith(3, true)
        expect(onChanged).toHaveBeenCalled()
    })

    it('shows why a category with others below it was not deleted', async () => {
        api.removeCategory.mockRejectedValueOnce({response: {status: 409, data: {code: 'FI-016'}}})
        const wrapper = panel()

        await (await menuEntry(wrapper, 'finance-category-menu-1', 'finance-category-remove-1')).trigger('click')
        await wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()

        expect(api.removeCategory).toHaveBeenCalledWith(1)
        expect(wrapper.text()).toContain('Unter dieser Kategorie stehen noch andere, sie wurde nicht entfernt')
    })
})

describe('the category dialog', () => {
    function dialog(category: FinanceCategory | null) {
        const onSaved = vi.fn()
        const wrapper = mount(CategoryDialog, {props: {modelValue: true, category, categories: CATEGORIES, onSaved}, global: {plugins: [i18n()], stubs}})
        return {wrapper, onSaved}
    }

    function parentOptions(wrapper: ReturnType<typeof dialog>['wrapper']) {
        return wrapper.get('[data-testid="finance-category-parent"]').findAll('option').map(option => option.text())
    }

    it('offers only top-level categories as a parent, never the category itself', () => {
        expect(parentOptions(dialog(GEAR).wrapper)).toEqual(['Keine, steht oben', 'Beiträge'])
    })

    it('keeps a category with others below it at the top', () => {
        expect(dialog(DUES).wrapper.get('[data-testid="finance-category-parent"]').attributes('disabled')).toBeDefined()
    })

    it('keeps a parent archived since, marked as such, and saves the category unchanged below it', async () => {
        const archivedDues = {...DUES, archived: true}
        const onSaved = vi.fn()
        const wrapper = mount(CategoryDialog, {
            props: {modelValue: true, category: YOUTH, categories: [archivedDues, YOUTH, GEAR], onSaved},
            global: {plugins: [i18n()], stubs},
        })

        const select = wrapper.get<HTMLSelectElement>('[data-testid="finance-category-parent"]')
        expect(select.findAll('option').map(option => option.text())).toEqual(['Keine, steht oben', 'Beiträge (archiviert)', 'Ausrüstung'])
        expect(select.element.value).toBe('1')
        await wrapper.get('[data-testid="finance-category-submit"]').trigger('click')
        await flushPromises()

        expect(api.updateCategory).toHaveBeenCalledWith(2, {name: 'Jugend', direction: CategoryDirection.INCOME, parentId: 1, donation: false, receiptKind: ReceiptKind.DONATION})
    })

    it('adds a category below the chosen parent', async () => {
        const {wrapper, onSaved} = dialog(null)
        await wrapper.get('[data-testid="finance-category-name"]').setValue(' Stiefel ')
        await wrapper.get('[data-testid="finance-category-parent"]').setValue('3')
        await wrapper.get('[data-testid="finance-category-submit"]').trigger('click')
        await flushPromises()

        expect(api.createCategory).toHaveBeenCalledWith({name: 'Stiefel', direction: CategoryDirection.EXPENSE, parentId: 3, donation: false, receiptKind: ReceiptKind.DONATION})
        expect(onSaved).toHaveBeenCalled()
    })

    it('offers the donation switch for income only and sends it', async () => {
        const {wrapper} = dialog(null)
        expect(wrapper.find('[data-testid="finance-category-donation"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-category-name"]').setValue('Spenden')
        await wrapper.get('[data-testid="finance-category-direction"]').setValue(CategoryDirection.INCOME)
        await wrapper.get('[data-testid="finance-category-donation"]').findComponent({name: 'ToggleInput'}).vm.$emit('update:modelValue', true)
        await wrapper.get('[data-testid="finance-category-submit"]').trigger('click')
        await flushPromises()

        expect(api.createCategory).toHaveBeenCalledWith({name: 'Spenden', direction: CategoryDirection.INCOME, parentId: null, donation: true, receiptKind: ReceiptKind.DONATION})
    })

    it('asks what a receipt confirms once the category takes donations, and sends a membership fee', async () => {
        const {wrapper} = dialog(null)
        await wrapper.get('[data-testid="finance-category-name"]').setValue('Beiträge Förderverein')
        await wrapper.get('[data-testid="finance-category-direction"]').setValue(CategoryDirection.INCOME)
        expect(wrapper.find('[data-testid="finance-category-receipt-kind"]').exists()).toBe(false)
        await wrapper.get('[data-testid="finance-category-donation"]').findComponent({name: 'ToggleInput'}).vm.$emit('update:modelValue', true)
        await wrapper.get('[data-testid="finance-category-receipt-kind"] button[role="switch"]').trigger('click')
        await wrapper.get('[data-testid="finance-category-submit"]').trigger('click')
        await flushPromises()

        expect(api.createCategory).toHaveBeenCalledWith(expect.objectContaining({donation: true, receiptKind: ReceiptKind.MEMBERSHIP_FEE}))
    })
})
