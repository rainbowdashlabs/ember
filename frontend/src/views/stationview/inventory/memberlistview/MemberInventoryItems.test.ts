/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import {createI18n} from 'vue-i18n'
import type {InventoryItem} from '@/api/generated/schema'
import MemberInventoryItems from './MemberInventoryItems.vue'
import type {ItemLabelParts} from './itemLabel'

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})
const PARTS: ItemLabelParts = {showName: true, showInternalId: false, showSize: false, sizeMap: new Map()}

function cell(items: InventoryItem[], procuring?: boolean) {
    return mount(MemberInventoryItems, {props: {items, parts: PARTS, procuring}, global: {plugins: [i18n]}})
}

/** One member's pieces of one inventory, and whether a procurement brings them another. */
describe('MemberInventoryItems', () => {
    it('marks an open procurement, also where the member holds nothing yet', () => {
        const empty = cell([], true)
        expect(empty.find('[data-testid="member-procuring"]').text()).toBe('inventoryMembers.procuring')
        expect(empty.text()).not.toContain('–')

        const holding = cell([{id: 1, name: 'Helm'} as InventoryItem], true)
        expect(holding.text()).toContain('Helm')
        expect(holding.find('[data-testid="member-procuring"]').exists()).toBe(true)
    })

    it('shows no mark without an open procurement', () => {
        expect(cell([]).find('[data-testid="member-procuring"]').exists()).toBe(false)
        expect(cell([]).text()).toBe('–')
    })
})
