/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import {DocumentTemplateKind, TemplateFinanceKind, type DocumentTemplateSummary} from '@/api/generated/schema'
import TemplateBadges from './TemplateBadges.vue'

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

function template(financeKind: TemplateFinanceKind): DocumentTemplateSummary {
    return {
        id: 1, name: 'Vorlage', kind: DocumentTemplateKind.LETTER, legal: false, forAppointments: false, selfService: false,
        ofAssociation: false, version: 1, createdAt: '2026-10-01T09:00:00Z', updatedAt: '2026-10-01T09:00:00Z', lastUsedAt: null,
        archivedAt: null, financeKind,
    }
}

function badges(financeKind: TemplateFinanceKind) {
    return mount(TemplateBadges, {props: {template: template(financeKind)}, global: {plugins: [i18n()]}})
}

/** The badges of a template in the list: what it is, and which finance document it draws. */
describe('TemplateBadges', () => {
    it('marks every finance template with the kind of document it draws', () => {
        expect(badges(TemplateFinanceKind.INVOICE).get('[data-testid="template-finance-badge"]').text()).toBe('Rechnung')
        expect(badges(TemplateFinanceKind.DONATION_RECEIPT).get('[data-testid="template-finance-badge"]').text()).toBe('Zuwendungsbestätigung')
        expect(badges(TemplateFinanceKind.COLLECTIVE_RECEIPT).get('[data-testid="template-finance-badge"]').text()).toBe('Sammelbestätigung')
    })

    it('leaves the badge out on a template for members', () => {
        expect(badges(TemplateFinanceKind.NONE).find('[data-testid="template-finance-badge"]').exists()).toBe(false)
    })
})
