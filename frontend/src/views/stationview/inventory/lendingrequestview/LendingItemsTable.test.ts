/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {LendingRequestDetail} from '@/api/generated/schema'
import LendingItemsTable from './LendingItemsTable.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function line(id: number, name: string, inventoryName: string | null) {
    return {
        item: {id, requestId: 5, inventoryId: 2, itemId: null, artId: null, quantity: 6, needId: null, label: name},
        name,
        inventoryName,
    }
}

/** The lines of a request go by what they lend, with the inventory beside them where they lend from within it. */
describe('LendingItemsTable', () => {
    it('shows each line by its kind with its inventory as context, and a whole inventory alone', () => {
        const detail = {items: [line(1, 'Bierbank', 'Bierzeltgarnituren'), line(2, 'Zelte', null)]} as unknown as LendingRequestDetail
        const rows = mount(LendingItemsTable, {props: {detail}, global: {plugins: [i18n]}}).findAll('tbody tr')

        expect(rows[0]!.text()).toContain('Bierbank')
        expect(rows[0]!.get('[data-testid="lending-item-inventory"]').text()).toContain('Bierzeltgarnituren')
        expect(rows[1]!.text()).toContain('Zelte')
        expect(rows[1]!.find('[data-testid="lending-item-inventory"]').exists()).toBe(false)
    })
})
