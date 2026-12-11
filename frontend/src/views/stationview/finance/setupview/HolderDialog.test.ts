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
import {ExemptionKind, type FinanceHolder} from '@/api/generated/schema'
import {createFinanceHolder} from '@/test/mocks/factories'
import HolderDialog from './HolderDialog.vue'

const api = vi.hoisted(() => ({
    createHolder: vi.fn(async () => ({})),
    updateHolder: vi.fn(async () => ({})),
}))

vi.mock('@/api/finance', () => api)

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

async function dialog(holder: FinanceHolder | null) {
    const wrapper = mount(HolderDialog, {
        props: {modelValue: true, holder, onSaved: vi.fn()},
        global: {plugins: [i18n()], stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    await flushPromises()
    return wrapper
}

async function submit(wrapper: Awaited<ReturnType<typeof dialog>>) {
    await wrapper.get('[data-testid="finance-holder-submit"]').trigger('click')
    await flushPromises()
}

beforeEach(() => vi.clearAllMocks())

/** The assessment period of the exemption notice, two years next to the notice's date. */
describe('the assessment period of a holder', () => {
    it('opens with the holder\'s period and saves the years as entered', async () => {
        const wrapper = await dialog(createFinanceHolder({id: 3, name: 'Förderverein', exemptionPeriodFrom: 2021, exemptionPeriodTo: 2023}))
        const from = wrapper.get<HTMLInputElement>('[data-testid="finance-holder-period-from"] input, input[data-testid="finance-holder-period-from"]')
        const to = wrapper.get<HTMLInputElement>('[data-testid="finance-holder-period-to"] input, input[data-testid="finance-holder-period-to"]')

        expect(from.element.value).toBe('2021')
        expect(to.element.value).toBe('2023')
        await from.setValue('2022')
        await to.setValue('2024')
        await submit(wrapper)

        expect(api.updateHolder).toHaveBeenCalledWith(3, expect.objectContaining({exemptionPeriodFrom: 2022, exemptionPeriodTo: 2024}))
    })

    it('sends no period while both years are empty', async () => {
        const wrapper = await dialog(null)
        await wrapper.get('[data-testid="finance-holder-name"]').setValue('Jugendfeuerwehr')
        await submit(wrapper)

        expect(api.createHolder).toHaveBeenCalledWith(expect.objectContaining({exemptionPeriodFrom: null, exemptionPeriodTo: null}))
    })
})

/** The kind of notice comes before its date, and a finding under § 60a AO takes no assessment period. */
describe('the kind of notice of a holder', () => {
    it('offers the three kinds and hides the period for a finding under § 60a AO', async () => {
        const wrapper = await dialog(createFinanceHolder({id: 3, name: 'Förderverein', exemptionKind: ExemptionKind.EXEMPTION_NOTICE, exemptionNoticeDate: '2025-03-14'}))
        const kind = wrapper.get<HTMLSelectElement>('[data-testid="finance-holder-exemption-kind"]')

        expect(kind.findAll('option').map(option => option.text())).toEqual([
            'Kein Bescheid', 'Freistellungsbescheid', 'Anlage zum Körperschaftsteuerbescheid', 'Feststellungsbescheid nach § 60a AO',
        ])
        expect(wrapper.find('[data-testid="finance-holder-period-from"]').exists()).toBe(true)
        await kind.setValue(ExemptionKind.SEPARATE_FINDING_60A)

        expect(wrapper.find('[data-testid="finance-holder-period-from"]').exists()).toBe(false)
        await submit(wrapper)

        expect(api.updateHolder).toHaveBeenCalledWith(3, expect.objectContaining({
            exemptionKind: ExemptionKind.SEPARATE_FINDING_60A, exemptionPeriodFrom: null, exemptionPeriodTo: null,
        }))
    })
})

/** Whether a holder is liable to VAT, chosen as one of two, and the note a holder not liable needs for its invoices. */
describe('the VAT liability of a holder', () => {
    it('starts a new holder as not liable, and saves the choice of liable', async () => {
        const wrapper = await dialog(null)
        await wrapper.get('[data-testid="finance-holder-name"]').setValue('Förderverein')

        expect(wrapper.get('[data-testid="finance-holder-vat-not-liable"]').attributes('aria-pressed')).toBe('true')
        await wrapper.get('[data-testid="finance-holder-vat-liable"]').trigger('click')
        await submit(wrapper)

        expect(api.createHolder).toHaveBeenCalledWith(expect.objectContaining({name: 'Förderverein', vatLiable: true}))
    })

    it('keeps the choice of a holder and its note', async () => {
        const wrapper = await dialog(createFinanceHolder({id: 3, name: 'Jugend', vatLiable: false, vatNote: 'Gemäß § 19 UStG'}))
        await submit(wrapper)

        expect(api.updateHolder).toHaveBeenCalledWith(3, expect.objectContaining({vatLiable: false, vatNote: 'Gemäß § 19 UStG'}))
    })
})

/** The tax office takes the town alone, since the receipt prints "des Finanzamtes" before it; a stored value stays as entered. */
describe('the tax office of a holder', () => {
    it('hints at entering the town alone and saves a stored office unchanged', async () => {
        const wrapper = await dialog(createFinanceHolder({id: 3, name: 'Förderverein', taxOffice: 'Finanzamt Musterstadt'}))

        expect(wrapper.html()).toContain('nicht „Finanzamt Musterstadt“')
        expect(wrapper.get<HTMLInputElement>('[data-testid="finance-holder-tax-office"]').element.value).toBe('Finanzamt Musterstadt')
        await submit(wrapper)

        expect(api.updateHolder).toHaveBeenCalledWith(3, expect.objectContaining({taxOffice: 'Finanzamt Musterstadt'}))
    })
})
