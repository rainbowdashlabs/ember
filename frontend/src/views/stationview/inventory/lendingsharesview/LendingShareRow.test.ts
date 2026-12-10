/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import type {ShareDetail} from '@/api/generated/schema'
import {createI18n} from 'vue-i18n'
import LendingShareRow from './LendingShareRow.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {
    lendingShare: {scopeValues: {ALL_PARTNERS: 'Alle Partnerwachen'}},
    lendingOffer: {choiceAll: {MEMBERS: 'Den Mitgliedern', PUBLIC: 'Öffentlich'}},
}, en: {}}})

function detail(over: Partial<ShareDetail>): ShareDetail {
    return {
        share: {id: 1, inventoryId: 2, artId: null, itemId: null, shareScope: 'ALL_PARTNERS'},
        inventoryName: 'Zelte',
        partners: [],
        pictureKey: null,
        icon: null,
        color: null,
        homogeneous: true,
        ...over,
    } as unknown as ShareDetail
}

/** A row of the shares overview is shown with the photo of what it offers, or its icon. */
describe('LendingShareRow', () => {
    it('shows the photo of the offered thing by its key', () => {
        const wrapper = mount(LendingShareRow, {
            props: {detail: detail({pictureKey: 'abc'}), label: 'Zelte'},
            global: {stubs: {AuthImage: {props: ['src'], template: '<img :src="src">'}, EditButton: true}},
        })

        expect(wrapper.find('img').attributes('src')).toContain('/inventory-pictures/abc')
    })

    it('draws the icon where there is no photo', () => {
        const wrapper = mount(LendingShareRow, {
            props: {detail: detail({icon: 'tent'}), label: 'Zelte'},
            global: {stubs: {GearGlyph: true, EditButton: true}},
        })

        expect(wrapper.findComponent({name: 'GearGlyph'}).props('glyph').icon).toBe('tent')
    })

    it('draws a drawer of different things without an icon as a box', () => {
        const wrapper = mount(LendingShareRow, {
            props: {detail: detail({homogeneous: false}), label: 'Zelte'},
            global: {stubs: {GearGlyph: true, EditButton: true}},
        })

        expect(wrapper.findComponent({name: 'GearGlyph'}).props('glyph').icon).toBe('box')
    })

    it('reads a rule for everybody by its level', () => {
        const at = (audience?: 'PARTNERS' | 'MEMBERS' | 'PUBLIC') => mount(LendingShareRow, {
            props: {detail: detail({}), label: 'Zelte', audience},
            global: {plugins: [i18n], stubs: {GearGlyph: true, EditButton: true}},
        }).text()

        expect(at()).toContain('Alle Partnerwachen')
        expect(at('MEMBERS')).toContain('Den Mitgliedern')
        expect(at('PUBLIC')).toContain('Öffentlich')
        expect(at('PUBLIC')).not.toContain('Partnerwachen')
    })
})
