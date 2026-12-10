/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import type {AgreementSettingsView, AgreementTemplateChoice} from '@/api/generated/schema'
import RentalAgreementSection from './RentalAgreementSection.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getRentalAgreementSettings: vi.fn(),
    saveRentalAgreementSettings: vi.fn(),
}))
vi.mock('@/api/lendingRental', () => api)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const signable: AgreementTemplateChoice = {id: 3, name: 'Mietvertrag', asksBorrowerToSign: true}
const unsignable: AgreementTemplateChoice = {id: 5, name: 'Ohne Zeile', asksBorrowerToSign: false}

function viewWith(templates: AgreementTemplateChoice[], templateId: number | null = null, signedBeforeHandout = false): AgreementSettingsView {
    return {templateId, signedBeforeHandout, templates}
}

async function section() {
    const wrapper = mount(RentalAgreementSection, {global: {plugins: [i18n]}})
    await flushPromises()
    return wrapper
}

/** The rental agreement template is chosen among the templates that ask the borrower to sign. */
describe('RentalAgreementSection', () => {
    beforeEach(() => {
        api.getRentalAgreementSettings.mockReset().mockResolvedValue(viewWith([signable, unsignable]))
        api.saveRentalAgreementSettings.mockReset().mockImplementation(async change => viewWith([signable, unsignable], change.templateId, change.signedBeforeHandout))
    })

    it('offers only the templates that ask the borrower to sign', async () => {
        const wrapper = await section()

        const options = wrapper.findAll('[data-testid="rental-agreement-template"] option')
        expect(options).toHaveLength(3)
        expect(options[1]!.attributes('disabled')).toBeUndefined()
        expect(options[2]!.attributes('disabled')).toBeDefined()
        expect(wrapper.find('[data-testid="rental-agreement-no-template"]').exists()).toBe(false)
    })

    it('points to the document templates while no template can be chosen', async () => {
        api.getRentalAgreementSettings.mockResolvedValue(viewWith([unsignable]))
        const wrapper = await section()

        expect(wrapper.find('[data-testid="rental-agreement-no-template"]').exists()).toBe(true)
    })

    it('saves the chosen template and the signature before handing out', async () => {
        const wrapper = await section()

        await wrapper.get('[data-testid="rental-agreement-template"]').setValue('3')
        await wrapper.get('[data-testid="rental-agreement-before-handout"] button').trigger('click')
        await wrapper.get('[data-testid="rental-agreement-save"]').trigger('click')
        await flushPromises()

        expect(api.saveRentalAgreementSettings).toHaveBeenCalledWith({templateId: 3, signedBeforeHandout: true})
    })

    it('drops the signature before handing out once no template is chosen', async () => {
        api.getRentalAgreementSettings.mockResolvedValue(viewWith([signable], 3, true))
        const wrapper = await section()

        const select = wrapper.get<HTMLSelectElement>('[data-testid="rental-agreement-template"]')
        select.element.selectedIndex = 0
        await select.trigger('change')
        await wrapper.get('[data-testid="rental-agreement-save"]').trigger('click')
        await flushPromises()

        expect(api.saveRentalAgreementSettings).toHaveBeenCalledWith({templateId: null, signedBeforeHandout: false})
    })
})
