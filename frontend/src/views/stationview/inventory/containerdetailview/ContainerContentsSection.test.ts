/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import ContainerContentsSection from './ContainerContentsSection.vue'
import GearGlyph from '@/components/inventory/GearGlyph.vue'
import type {ContainerContents} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

const contents = {
    children: [],
    items: [
        {id: 1, name: 'Zelt 1', containerId: 3},
        {id: 2, name: 'Kabel', containerId: 3},
    ],
    glyphs: [
        {itemId: 1, artIcon: 'tent', artColor: '#ff0000', inventoryIcon: 'box', inventoryColor: null, homogeneous: false},
        {itemId: 2, artIcon: null, artColor: null, inventoryIcon: 'plug', inventoryColor: null, homogeneous: false},
    ],
} as unknown as ContainerContents

function mounted(recursive: boolean) {
    return mount(ContainerContentsSection, {
        props: {contents, rootContainerId: 3, kindById: new Map(), recursive},
        global: {stubs: {RowLink: {template: '<div><slot/></div>'}, AppIcon: true}},
    })
}

/** The pieces in a box are drawn with their kind's symbol, else their inventory's. */
describe('ContainerContentsSection', () => {
    it('draws each piece with its kind or inventory symbol', () => {
        const glyphs = mounted(false).findAllComponents(GearGlyph).map(glyph => glyph.props('glyph').icon)

        expect(glyphs).toEqual(['tent', 'plug'])
    })

    it('draws them the same in the tree of the whole subtree', () => {
        const glyphs = mounted(true).findAllComponents(GearGlyph).map(glyph => glyph.props('glyph').icon)

        expect(glyphs.sort()).toEqual(['plug', 'tent'])
    })
})
