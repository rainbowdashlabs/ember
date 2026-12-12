/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {CellContentType, TemplateFinanceKind, type FinanceTemplateInUse} from '@/api/generated/schema'
import GeneralPanel from './GeneralPanel.vue'
import {emptyDraft, type TemplateDraft} from './templateDraft'

const permissions = vi.hoisted(() => ({manages: true, lending: true}))

vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({
        hasPermission: () => permissions.manages,
        isModuleEnabled: (module: string) => module !== 'INVENTORY_LENDING' || permissions.lending,
    }),
}))

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

const INVOICE_TEMPLATE: FinanceTemplateInUse = {kind: TemplateFinanceKind.INVOICE, templateId: 12, name: 'Rechnung Förderverein'}

const MEMBER_SETTINGS = ['template-for-appointments', 'template-legal', 'template-keep-on-archive', 'template-hidden']

function panel(draft: TemplateDraft, taken: FinanceTemplateInUse[] = [], offersFinanceKind = true) {
    return mount(GeneralPanel, {
        props: {
            modelValue: draft, documentTags: [], placeholders: [], offersFinanceKind, takenKinds: taken,
            editRoute: 'documents-template-edit',
        },
        global: {
            plugins: [i18n()],
            stubs: {
                PlaceholderTextInput: true,
                TagPicker: true,
                NuxtLink: {props: ['to'], template: '<a :data-to="`${to.name}/${to.params.id}`"><slot/></a>'},
            },
        },
    })
}

function signatureRow() {
    return {id: 1, sortOrder: 0, cells: [{id: 1, sortOrder: 0, widthPercent: 100, contentType: CellContentType.SIGNATURE, content: '', config: {}}]}
}

beforeEach(() => {
    permissions.manages = true
    permissions.lending = true
})

/** The general settings of a template, with what it is for as the first choice. */
describe('GeneralPanel', () => {
    it('offers the kind of template first, and choosing a finance kind switches off self service, appointments and signing', async () => {
        const draft = {...emptyDraft(), selfService: true, forAppointments: true, signing: {retentionMonths: 48, copyAttached: true}}
        const wrapper = panel(draft)

        expect(wrapper.find('[data-testid="template-finance-kind-input-NONE"]').exists()).toBe(true)
        await wrapper.get('[data-testid="template-finance-kind-input-DONATION_RECEIPT"]').setValue()

        expect(draft.financeKind).toBe(TemplateFinanceKind.DONATION_RECEIPT)
        expect(draft.selfService).toBe(false)
        expect(draft.forAppointments).toBe(false)
        expect(draft.signing).toBeNull()
    })

    it('offers rental agreements beside the finance kinds, and choosing one switches off self service and appointments but keeps signing', async () => {
        const signing = {retentionMonths: 48, copyAttached: true}
        const draft = {...emptyDraft(), selfService: true, forAppointments: true, signing}
        const wrapper = panel(draft)

        await wrapper.get('[data-testid="template-finance-kind-input-RENTAL_AGREEMENT"]').setValue()

        expect(draft.financeKind).toBe(TemplateFinanceKind.RENTAL_AGREEMENT)
        expect(draft.selfService).toBe(false)
        expect(draft.forAppointments).toBe(false)
        expect(draft.signing).toEqual(signing)
    })

    it('shows a kind another template holds as taken, with its name and a link to it', () => {
        const wrapper = panel(emptyDraft(), [INVOICE_TEMPLATE])

        expect(wrapper.get('[data-testid="template-finance-kind-input-INVOICE"]').attributes('disabled')).toBeDefined()
        expect(wrapper.get('[data-testid="template-finance-kind-input-COLLECTIVE_RECEIPT"]').attributes('disabled')).toBeUndefined()
        const taken = wrapper.get('[data-testid="template-finance-kind-taken-INVOICE"]')
        expect(taken.text()).toContain('Rechnung Förderverein')
        expect(taken.get('a').attributes('data-to')).toBe('documents-template-edit/12')
    })

    it('shows the settings of member documents for a template for members and hides them for a finance template', () => {
        const forMembers = panel(emptyDraft())
        const finance = panel({...emptyDraft(), financeKind: TemplateFinanceKind.INVOICE})

        for (const setting of MEMBER_SETTINGS) {
            expect(forMembers.find(`[data-testid="${setting}"]`).exists()).toBe(true)
            expect(finance.find(`[data-testid="${setting}"]`).exists()).toBe(false)
        }
    })

    it('points out signature lines on a finance template before it is saved', async () => {
        const wrapper = panel({...emptyDraft(), body: [signatureRow()]})

        expect(wrapper.find('[data-testid="template-finance-signs"]').exists()).toBe(false)
        await wrapper.get('[data-testid="template-finance-kind-input-INVOICE"]').setValue()

        expect(wrapper.find('[data-testid="template-finance-signs"]').exists()).toBe(true)
    })

    it('offers others only the rental agreement beside documents for members, where the station lends gear', () => {
        permissions.manages = false
        const wrapper = panel(emptyDraft())

        expect(wrapper.get('[data-testid="template-finance-kind-input-RENTAL_AGREEMENT"]').attributes('disabled')).toBeUndefined()
        expect(wrapper.get('[data-testid="template-finance-kind-input-NONE"]').attributes('disabled')).toBeUndefined()
        expect(wrapper.get('[data-testid="template-finance-kind-input-INVOICE"]').attributes('disabled')).toBeDefined()
    })

    it('hides the choice from others unless the template already draws a finance document, which they see as it is', () => {
        permissions.manages = false
        permissions.lending = false
        const plain = panel(emptyDraft())
        const finance = panel({...emptyDraft(), financeKind: TemplateFinanceKind.DONATION_RECEIPT})

        expect(plain.find('[data-testid="template-finance"]').exists()).toBe(false)
        expect(finance.get('[data-testid="template-finance-kind-input-DONATION_RECEIPT"]').attributes('disabled')).toBeDefined()
    })

    it('offers no finance kind where the owner keeps no finances', () => {
        expect(panel(emptyDraft(), [], false).find('[data-testid="template-finance"]').exists()).toBe(false)
    })
})
