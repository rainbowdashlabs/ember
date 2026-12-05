/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {TemplateFinanceKind} from '@/api/generated/schema'
import FinanceKindPanel from './FinanceKindPanel.vue'
import {emptyDraft} from './templateDraft'

const permissions = vi.hoisted(() => ({manages: true}))

vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({
        hasPermission: () => permissions.manages,
        isModuleEnabled: () => true,
    }),
}))

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

/** The finance kind of a template: chosen by whoever sets up the finances, and switching self service and appointments off. */
describe('FinanceKindPanel', () => {
    it('switches self service and appointments off when a finance kind is chosen', async () => {
        permissions.manages = true
        const draft = {...emptyDraft(), selfService: true, forAppointments: true}
        const wrapper = mount(FinanceKindPanel, {
            props: {modelValue: draft, 'onUpdate:modelValue': () => undefined},
            global: {plugins: [i18n()]},
        })

        await wrapper.get('[data-testid="template-finance-kind"]').setValue(TemplateFinanceKind.INVOICE)

        expect(draft.financeKind).toBe(TemplateFinanceKind.INVOICE)
        expect(draft.selfService).toBe(false)
        expect(draft.forAppointments).toBe(false)
    })

    it('hides the choice from others unless the template already draws a finance document, which they see as it is', () => {
        permissions.manages = false
        const plain = mount(FinanceKindPanel, {props: {modelValue: emptyDraft()}, global: {plugins: [i18n()]}})
        const finance = mount(FinanceKindPanel, {
            props: {modelValue: {...emptyDraft(), financeKind: TemplateFinanceKind.DONATION_RECEIPT}},
            global: {plugins: [i18n()]},
        })

        expect(plain.find('[data-testid="template-finance"]').exists()).toBe(false)
        expect(finance.get('[data-testid="template-finance-kind"]').attributes('disabled')).toBeDefined()
    })
})
