/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount, shallowMount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import ErrorButton from '@/components/button/ErrorButton.vue'
import LinkButton from '@/components/button/LinkButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SecondaryButton from '@/components/button/SecondaryButton.vue'
import LendingShareModal from '@/components/lending/LendingShareModal.vue'
import BulkActions from './BulkActions.vue'
import DescriptionDrawer from './DescriptionDrawer.vue'
import ShareControl from './ShareControl.vue'
import TermsEditor from './TermsEditor.vue'
import LendingPeriodCard from './LendingPeriodCard.vue'
import type {OfferRow} from './offerRows'

const setShare = vi.fn()
const removeShare = vi.fn()
const setSharesInBulk = vi.fn()
vi.mock('@/api/lending', () => ({
    setShare: (...args: unknown[]) => setShare(...args),
    removeShare: (...args: unknown[]) => removeShare(...args),
    setSharesInBulk: (...args: unknown[]) => setSharesInBulk(...args),
    SHARE_LEVEL_OF: {inventory: 'INVENTORY', art: 'ART', item: 'ITEM'},
}))
const setTerms = vi.fn()
const removeTerms = vi.fn()
const setTermsInBulk = vi.fn()
const getLendingSettings = vi.fn()
const saveLendingSettings = vi.fn()
vi.mock('@/api/lendingTerms', () => ({
    setTerms: (...args: unknown[]) => setTerms(...args),
    removeTerms: (...args: unknown[]) => removeTerms(...args),
    setTermsInBulk: (...args: unknown[]) => setTermsInBulk(...args),
    getLendingSettings: (...args: unknown[]) => getLendingSettings(...args),
    saveLendingSettings: (...args: unknown[]) => saveLendingSettings(...args),
}))
const describeInventory = vi.fn()
const describeArt = vi.fn()
const describeItem = vi.fn()
vi.mock('@/api', () => ({
    inventory: {describeInventory: (...a: unknown[]) => describeInventory(...a), describeItem: (...a: unknown[]) => describeItem(...a)},
    inventoryArts: {describeArt: (...a: unknown[]) => describeArt(...a)},
    inventoryPictures: {pictureUrl: (key: string) => `/p/${key}`},
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})
const global = {plugins: [i18n], stubs: {LendingShareModal: true}}

function row(target: OfferRow['target'], id: number): OfferRow {
    return {key: `${target}:${id}`, target, id, inventoryId: 1, artId: null, name: 'Funk', detail: '', description: 'alt',
        pictureKey: null, share: null, visible: null, depth: target === 'inventory' ? 0 : 1}
}

/** The offer page's controls write the share rules and texts the way each level needs. */
describe('offer page controls', () => {
    beforeEach(() => {
        setShare.mockReset().mockResolvedValue({})
        removeShare.mockReset().mockResolvedValue(undefined)
        setSharesInBulk.mockReset().mockResolvedValue(undefined)
        setTerms.mockReset().mockResolvedValue(null)
        removeTerms.mockReset().mockResolvedValue(undefined)
        setTermsInBulk.mockReset().mockResolvedValue(undefined)
        describeInventory.mockReset().mockResolvedValue({})
        describeArt.mockReset().mockResolvedValue({})
        describeItem.mockReset().mockResolvedValue({})
    })

    it('offers to all, holds a kind back, takes a rule away, and picks partners in the dialog', async () => {
        const control = mount(ShareControl, {props: {target: 'art', targetId: 5, targetName: 'FuG', share: null}, global})
        const select = control.get('select')

        await select.setValue('all')
        await flushPromises()
        expect(setShare).toHaveBeenLastCalledWith('art', 5, {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}, 'PARTNERS')
        await select.setValue('withheld')
        await flushPromises()
        expect(setShare).toHaveBeenLastCalledWith('art', 5, {grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: []}, 'PARTNERS')
        await select.setValue('inherit')
        await flushPromises()
        expect(removeShare).toHaveBeenCalledWith('art', 5, 'PARTNERS')
        await select.setValue('some')
        expect(control.findComponent(LendingShareModal).props('modelValue')).toBe(true)
        expect((select.element as HTMLSelectElement).value).toBe('inherit')
        expect(control.emitted('changed')).toHaveLength(3)
    })

    it('shows the choice as text where it is only shown, and reopens the partners of a chosen-partners rule', async () => {
        const some = {grant: 'GRANT' as const, scope: 'SPECIFIC' as const, partnerIds: [1, 2], groups: []}
        const shown = mount(ShareControl, {props: {target: 'inventory', targetId: 1, targetName: 'Funk', share: some, readonly: true}, global})
        expect(shown.find('select').exists()).toBe(false)

        const control = mount(ShareControl, {props: {target: 'inventory', targetId: 1, targetName: 'Funk', share: some}, global})
        await control.findComponent(LinkButton).trigger('click')
        expect(control.findComponent(LendingShareModal).props('modelValue')).toBe(true)
    })

    it('withdraws a product by removing its rule and a piece by holding it back, in one call', async () => {
        const bulk = shallowMount(BulkActions, {
            props: {rows: [row('inventory', 1), row('item', 9)], partners: []},
            global: {...global, renderStubDefaultSlot: true},
        })

        await bulk.findComponent(ErrorButton).vm.$emit('click')
        await flushPromises()
        expect(setSharesInBulk).toHaveBeenCalledTimes(1)
        expect(setSharesInBulk).toHaveBeenLastCalledWith([
            {level: 'INVENTORY', id: 1, grant: null},
            {level: 'ITEM', id: 9, grant: 'WITHHOLD', scope: 'ALL_PARTNERS', partnerIds: []},
        ], 'PARTNERS')
        expect(bulk.emitted('done')).toHaveLength(1)

        await bulk.findComponent(PrimaryButton).vm.$emit('click')
        await flushPromises()
        expect(setSharesInBulk).toHaveBeenLastCalledWith([
            {level: 'INVENTORY', id: 1, grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
            {level: 'ITEM', id: 9, grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []},
        ], 'PARTNERS')
        expect(setShare).not.toHaveBeenCalled()
    })

    it('saves a text through the call of its level', async () => {
        for (const [target, call] of [['inventory', describeInventory], ['art', describeArt], ['item', describeItem]] as const) {
            const drawer = shallowMount(DescriptionDrawer, {props: {modelValue: true, row: row(target, 7)}, global: {...global, renderStubDefaultSlot: true}})
            await drawer.findAllComponents(PrimaryButton).at(-1)!.vm.$emit('click')
            await flushPromises()
            expect(call).toHaveBeenCalled()
            expect(drawer.emitted('changed')).toHaveLength(1)
        }
        expect(describeArt).toHaveBeenCalledWith(1, 7, 'alt')
    })

    it('offers the members everything but chosen partners, and writes the members\' rule', async () => {
        const control = mount(ShareControl, {props: {target: 'art', targetId: 5, targetName: 'FuG', share: null, audience: 'MEMBERS'}, global})
        const options = control.findAll('option').map(option => option.element.value)
        expect(options).toEqual(['inherit', 'all', 'withheld'])
        expect(control.findComponent(LendingShareModal).exists()).toBe(false)

        await control.get('select').setValue('all')
        await flushPromises()
        expect(setShare).toHaveBeenLastCalledWith('art', 5, {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}, 'MEMBERS')
    })

    it('edits a row\'s prices per unit in place, with its note, maximum and longest period, and removes them', async () => {
        const terms = {id: 3, stationId: 's1', audience: 'PUBLIC' as const, inventoryId: 1, artId: null, itemId: null,
            price: {dayCents: 5000, weekendCents: null, weekCents: null, rentalCents: null, note: 'Kaution 50 €'}, maxPerRequest: 4,
            longestDays: null, position: 0, depositCents: null}
        const editor = mount(TermsEditor, {props: {target: 'inventory', targetId: 1, targetName: 'Zelt', audience: 'PUBLIC', terms}, global})
        expect(editor.get('[data-testid="lending-terms-summary"]').text()).toContain('Kaution 50 €')

        await editor.get('[data-testid="lending-terms-edit"]').trigger('click')
        await editor.get('[data-testid="lending-terms-price-PER_WEEK"]').setValue('12.5')
        await editor.get('[data-testid="lending-terms-price-PER_DAY"]').setValue('')
        await editor.get('[data-testid="lending-terms-longest"]').setValue('21')
        await editor.get('[data-testid="lending-terms-deposit"]').setValue('20')
        await editor.get('[data-testid="lending-terms-save"]').trigger('click')
        await flushPromises()
        expect(setTerms).toHaveBeenCalledWith('inventory', 1, 'PUBLIC', {dayCents: null, weekendCents: null, weekCents: 1250,
            rentalCents: null, priceNote: 'Kaution 50 €', maxPerRequest: 4, longestDays: 21, depositCents: 2000})
        expect(editor.emitted('changed')).toHaveLength(1)

        await editor.get('[data-testid="lending-terms-edit"]').trigger('click')
        await editor.get('[data-testid="lending-terms-remove"]').trigger('click')
        await flushPromises()
        expect(removeTerms).toHaveBeenCalledWith('inventory', 1, 'PUBLIC')
    })

    it('gives the selected rows the prices typed and keeps every other price, note and maximum', async () => {
        const bulk = mount(BulkActions, {
            props: {rows: [row('inventory', 1), row('art', 5)], partners: []},
            global: {...global, stubs: {...global.stubs, Modal: {template: '<div><slot/></div>'}}},
        })
        expect(bulk.find('[data-testid="lending-offer-bulk-price"]').exists()).toBe(false)
        await bulk.get('[data-testid="lending-offer-bulk-level-MEMBERS"]').trigger('click')
        expect(bulk.findAllComponents(SecondaryButton).map(button => button.text())).not.toContain('lendingOffer.bulkSome')

        await bulk.get('[data-testid="lending-offer-bulk-price"]').trigger('click')
        expect(bulk.get('[data-testid="lending-offer-bulk-price-apply"]').attributes('disabled')).toBeDefined()
        expect(bulk.find('[data-testid="lending-terms-price-PER_RENTAL"]').exists()).toBe(false)
        await bulk.get('[data-testid="lending-terms-pricing-FLAT"]').trigger('click')
        await bulk.get('[data-testid="lending-terms-price-PER_RENTAL"]').setValue('10')
        await bulk.get('[data-testid="lending-offer-bulk-price-apply"]').trigger('click')
        await flushPromises()
        expect(setTermsInBulk).toHaveBeenCalledWith('MEMBERS', [
            {level: 'INVENTORY', id: 1, dayCents: null, weekendCents: null, weekCents: null, rentalCents: 1000, remove: false},
            {level: 'ART', id: 5, dayCents: null, weekendCents: null, weekCents: null, rentalCents: 1000, remove: false},
        ])
        expect(bulk.emitted('done')).toHaveLength(1)
    })

    it('shows the terms a row lends on from the row above while it has none of its own', () => {
        const inherited = {id: 4, stationId: 's1', audience: 'PUBLIC' as const, inventoryId: 1, artId: null, itemId: null,
            price: {dayCents: 5000, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null,
            longestDays: null, position: 0, depositCents: null}
        const editor = mount(TermsEditor, {props: {target: 'art', targetId: 5, targetName: 'Bänke', audience: 'PUBLIC', inherited}, global})

        expect(editor.get('[data-testid="lending-terms-summary"]').text()).toBe('lendingOffer.terms.inherited')
        expect(mount(TermsEditor, {props: {target: 'art', targetId: 5, targetName: 'Bänke', audience: 'PUBLIC'}, global})
            .get('[data-testid="lending-terms-summary"]').text()).toBe('lendingOffer.terms.none')
    })

    it('reads the station\'s longest period and saves a changed one', async () => {
        getLendingSettings.mockReset().mockResolvedValue({longestDays: 14, memberDepositCapCents: null})
        saveLendingSettings.mockReset().mockResolvedValue({longestDays: 21, memberDepositCapCents: 8000})
        const card = mount(LendingPeriodCard, {global})
        await flushPromises()

        const save = card.get('[data-testid="lending-period-save"]')
        expect(save.attributes('disabled')).toBeDefined()
        await card.get('[data-testid="lending-period-days"]').setValue('21')
        await card.get('[data-testid="lending-member-deposit-cap"]').setValue('80')
        await card.get('[data-testid="lending-period-save"]').trigger('click')
        await flushPromises()
        expect(saveLendingSettings).toHaveBeenCalledWith({longestDays: 21, memberDepositCapCents: 8000})
        expect(card.get('[data-testid="lending-period-save"]').attributes('disabled')).toBeDefined()
    })
})
