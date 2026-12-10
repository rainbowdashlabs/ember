/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {BudgetVisibility, FieldType, type FinanceSettingsResponse} from '@/api/generated/schema'
import BudgetSettingsPanel from './BudgetSettingsPanel.vue'

const SETTINGS: FinanceSettingsResponse = {
    yearStartMonth: 1, currentYear: 2026, currentStart: '2026-01-01', currentEnd: '2027-01-01', budgetVisibility: BudgetVisibility.ACCOUNT_READERS, addressFieldIds: [],
}

const api = vi.hoisted(() => ({
    getFinanceSettings: vi.fn(),
    saveFinanceSettings: vi.fn(),
}))

vi.mock('@/api/finance', () => api)
const profileFields = vi.hoisted(() => ({listFields: vi.fn()}))
vi.mock('@/api/profileFields', () => profileFields)

const STREET = {id: 11, name: 'Straße', fieldType: FieldType.TEXT}
const CITY = {id: 12, name: 'Ort', fieldType: FieldType.TEXT}
const BIRTHDAY = {id: 13, name: 'Geburtstag', fieldType: FieldType.BIRTH_DATE}
const STAFF_NUMBER = {id: 14, name: 'Personalnummer', fieldType: FieldType.TEXT, readonly: true}

async function panel() {
    const view = await mountSuspended(BudgetSettingsPanel)
    await flushPromises()
    return view
}

/** How the station keeps its budgets, in the setup; the plan itself is kept on its own page. */
describe('BudgetSettingsPanel', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        api.getFinanceSettings.mockResolvedValue(SETTINGS)
        profileFields.listFields.mockResolvedValue([STREET, CITY, BIRTHDAY, STAFF_NUMBER])
    })

    it('saves who sees the budgets, pointing out that the public block comes later', async () => {
        api.saveFinanceSettings.mockResolvedValue({...SETTINGS, budgetVisibility: BudgetVisibility.PUBLIC})
        const view = await mountSuspended(BudgetSettingsPanel)
        await flushPromises()
        await view.get('[data-testid="finance-budget-visibility"]').setValue(BudgetVisibility.PUBLIC)

        expect(view.find('[data-testid="finance-budget-public-hint"]').exists()).toBe(true)
        await view.get('[data-testid="finance-settings-save"]').trigger('click')
        await flushPromises()

        expect(api.saveFinanceSettings).toHaveBeenCalledWith({yearStartMonth: 1, budgetVisibility: BudgetVisibility.PUBLIC, addressFieldIds: []})
    })

    it('leads to the budget plan, where the budgets are kept', async () => {
        const view = await mountSuspended(BudgetSettingsPanel)
        await flushPromises()

        expect(view.get('[data-testid="finance-setup-to-budgets"]').attributes('href')).toBe('/station/finance/budgets')
        expect(view.find('[data-testid="finance-budget-create"]').exists()).toBe(false)
    })

    it('picks the address fields among the text fields the members fill in, in the order of the lines, and saves them', async () => {
        api.saveFinanceSettings.mockImplementation(async request => ({...SETTINGS, ...request}))
        const view = await panel()
        const add = view.get('[data-testid="finance-address-field-add"]')

        expect(add.findAll('option').map(option => option.text())).toEqual(['Profilfeld hinzufügen', 'Straße', 'Ort'])
        await add.setValue(String(STREET.id))
        await view.get('[data-testid="finance-address-field-add"]').setValue(String(CITY.id))
        expect(view.get('[data-testid="finance-address-fields"]').text()).toMatch(/Straße.*Ort/s)

        await view.findAll('[data-testid="move-up"]')[1]!.trigger('click')
        expect(view.get('[data-testid="finance-address-fields"]').text()).toMatch(/Ort.*Straße/s)
        await view.get('[data-testid="finance-settings-save"]').trigger('click')
        await flushPromises()

        expect(api.saveFinanceSettings).toHaveBeenCalledWith({yearStartMonth: 1, budgetVisibility: BudgetVisibility.ACCOUNT_READERS, addressFieldIds: [CITY.id, STREET.id]})
    })

    it('takes a field out of the address again, and offers it back', async () => {
        api.getFinanceSettings.mockResolvedValue({...SETTINGS, addressFieldIds: [STREET.id, CITY.id]})
        const view = await panel()

        expect(view.find('[data-testid="finance-address-field-add"]').exists()).toBe(false)
        await view.findAll('[data-testid="finance-address-field-remove"]')[0]!.trigger('click')

        expect(view.findAll('[data-testid="finance-address-field-remove"]')).toHaveLength(1)
        expect(view.get('[data-testid="finance-address-field-add"]').text()).toContain('Straße')
        expect(view.get('[data-testid="finance-settings-save"]').attributes('disabled')).toBeUndefined()
    })

    it('marks a picked field that is no longer offered, so it can be taken out', async () => {
        api.getFinanceSettings.mockResolvedValue({...SETTINGS, addressFieldIds: [STREET.id, STAFF_NUMBER.id]})
        const view = await panel()

        expect(view.findAll('[data-testid="finance-address-field-gone"]')).toHaveLength(1)
        await view.findAll('[data-testid="finance-address-field-remove"]')[1]!.trigger('click')

        expect(view.find('[data-testid="finance-address-field-gone"]').exists()).toBe(false)
    })

    it('points out that the station has no text field to read an address from', async () => {
        profileFields.listFields.mockResolvedValue([BIRTHDAY])
        const view = await panel()

        expect(view.find('[data-testid="finance-address-fields-none"]').exists()).toBe(true)
        expect(view.find('[data-testid="finance-address-field-add"]').exists()).toBe(false)
    })
})
