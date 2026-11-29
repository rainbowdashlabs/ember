/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import {wholeCover} from '@/components/inventory/blockCover'
import BlockFormBody from './BlockFormBody.vue'
import type {BlockEntry} from './types'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function entry(extra: Partial<BlockEntry> = {}): BlockEntry {
    return {inventoryId: 1, inventoryName: 'Spiele', cover: wholeCover(), kinds: [], pieces: [], loadingItems: false, ...extra}
}

function form(entries: BlockEntry[]) {
    return shallowMount(BlockFormBody, {
        props: {entries, availableInventories: [], saving: false, blockFrom: '2030-06-01', blockTo: '2030-06-02', reason: '', addInventoryId: ''},
        global: {plugins: [i18n], renderStubDefaultSlot: true},
    })
}

/** The block is saved only once every inventory shows what of it is held back. */
describe('BlockFormBody', () => {
    it('keeps save closed while a cover is not complete', () => {
        const save = (entries: BlockEntry[]) => form(entries).findComponent(PrimaryButton).attributes('disabled') === 'true'
        expect(save([entry()])).toBe(false)
        expect(save([entry(), entry({inventoryId: 2, cover: {mode: 'PIECES', artId: null, quantity: 1, itemIds: []}})])).toBe(true)
        expect(save([entry({cover: {mode: 'COUNT', artId: null, quantity: 0, itemIds: []}})])).toBe(true)
    })
})
