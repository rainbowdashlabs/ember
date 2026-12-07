/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {mountFinancePage} from '@/test/finance'
import {FinanceDocumentKind, TemplateFinanceKind, type FinanceTemplateInUse} from '@/api/generated/schema'
import IssueDocumentDialog from './IssueDocumentDialog.vue'

const templates = vi.hoisted(() => ({financeTemplatesInUse: vi.fn(async (): Promise<FinanceTemplateInUse[]> => [])}))
vi.mock('@/api/documentTemplates', () => templates)

const permissions = vi.hoisted(() => ({writesTemplates: true}))
vi.mock('@/composables/usePermissions', () => ({
    usePermissions: () => ({hasPermission: () => permissions.writesTemplates, isModuleEnabled: () => true}),
}))

async function dialog(kind: FinanceDocumentKind = FinanceDocumentKind.INVOICE) {
    return mountFinancePage(IssueDocumentDialog, {
        props: {modelValue: true, kind, title: 'Rechnung ausstellen', summary: 'Paul Becker: 60,00 €', today: '2026-12-07', issue: vi.fn(), onIssued: vi.fn()},
    })
}

beforeEach(() => {
    vi.clearAllMocks()
    permissions.writesTemplates = true
})

/** The template a finance document is drawn from, shown in the dialog that issues it, with no picking. */
describe('the template of an issued document', () => {
    it('shows the template in use for the kind', async () => {
        templates.financeTemplatesInUse.mockResolvedValue([{kind: TemplateFinanceKind.INVOICE, templateId: 3, name: 'Rechnung Förderverein'}])
        const wrapper = await dialog()

        expect(wrapper.get('[data-testid="finance-document-template"]').text()).toContain('Rechnung Förderverein')
        expect(wrapper.get('[data-testid="finance-document-issue"]').attributes('disabled')).toBeUndefined()
    })

    it('shows up front that the kind has no template, with a link to the templates, and holds the issuing back', async () => {
        templates.financeTemplatesInUse.mockResolvedValue([{kind: TemplateFinanceKind.INVOICE, templateId: 3, name: 'Rechnung Förderverein'}])
        const wrapper = await dialog(FinanceDocumentKind.DONATION_RECEIPT)

        const hint = wrapper.get('[data-testid="finance-document-no-template"]')
        expect(hint.text()).toContain('Für Zuwendungsbestätigungen ist noch keine Vorlage in Gebrauch')
        expect(hint.get('a').attributes('href')).toBe('/station/documents/templates')
        expect(wrapper.get('[data-testid="finance-document-issue"]').attributes('disabled')).toBeDefined()
    })

    it('reads nothing for somebody who does not write templates, and leaves the issuing to the server', async () => {
        permissions.writesTemplates = false
        const wrapper = await dialog()

        expect(templates.financeTemplatesInUse).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="finance-document-no-template"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="finance-document-issue"]').attributes('disabled')).toBeUndefined()
    })
})
