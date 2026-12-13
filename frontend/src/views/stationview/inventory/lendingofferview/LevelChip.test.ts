/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it, vi} from 'vitest'
import type {LendingTerms} from '@/api/generated/schema'
import LevelChip from './LevelChip.vue'

const setShare = vi.hoisted(() => vi.fn())
vi.mock('@/api/lending', () => ({removeShare: vi.fn(), setShare}))
vi.mock('@/api/lendingTerms', () => ({setTerms: vi.fn(), removeTerms: vi.fn()}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})
const global = {plugins: [i18n], stubs: {AppIcon: true, 'font-awesome-icon': true, Modal: {template: '<div><slot/></div>'}}}

function terms(dayCents: number): LendingTerms {
    return {id: 1, stationId: 's1', audience: 'MEMBERS', inventoryId: 1, artId: null, itemId: null,
        price: {dayCents, weekendCents: null, weekCents: null, rentalCents: null, note: null}, maxPerRequest: null, longestDays: null, position: 0, depositCents: null}
}

/** A level's chip on a row of the offer page: the choice it stands for, and for members and the public the price. */
describe('LevelChip', () => {
    it('marks an offered row green and a kind that follows its product as inherited', () => {
        const offered = mount(LevelChip, {global, props: {audience: 'PARTNERS', target: 'inventory', targetId: 1, targetName: 'Bänke',
            share: {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: [], groups: []}}})
        const trigger = offered.get('[data-testid="lending-offer-level-PARTNERS-trigger"]')
        expect(trigger.attributes('data-choice')).toBe('all')
        expect(trigger.classes()).toContain('text-success')
        expect(offered.find('[data-testid="lending-offer-price-PARTNERS"]').exists()).toBe(false)

        const following = mount(LevelChip, {global, props: {audience: 'MEMBERS', target: 'art', targetId: 5, targetName: 'Bank', share: null}})
        expect(following.get('[data-testid="lending-offer-level-MEMBERS-trigger"]').attributes('data-choice')).toBe('inherit')
    })

    it('shows the own price, and the price of the row above in italics where it has none', () => {
        const own = mount(LevelChip, {global, props: {audience: 'MEMBERS', target: 'inventory', targetId: 1, targetName: 'Bänke',
            share: null, terms: terms(500)}})
        expect(own.get('[data-testid="lending-offer-price-MEMBERS"]').classes()).not.toContain('italic')

        const above = mount(LevelChip, {global, props: {audience: 'PUBLIC', target: 'art', targetId: 5, targetName: 'Bank',
            share: null, inherited: terms(800)}})
        expect(above.get('[data-testid="lending-offer-price-PUBLIC"]').classes()).toContain('italic')
    })

    it('offers to add a price where the members or the public have none, and opens the price fields right away', async () => {
        const bare = mount(LevelChip, {global, props: {audience: 'MEMBERS', target: 'inventory', targetId: 1, targetName: 'Bänke', share: null}})
        await bare.get('[data-testid="lending-offer-add-price-MEMBERS"]').trigger('click')
        await flushPromises()
        expect(bare.find('[data-testid="lending-terms-fields"]').exists()).toBe(true)

        const partners = mount(LevelChip, {global, props: {audience: 'PARTNERS', target: 'inventory', targetId: 1, targetName: 'Bänke', share: null}})
        expect(partners.find('[data-testid="lending-offer-add-price-PARTNERS"]').exists()).toBe(false)
    })

    it('opens nothing where the row is only shown', () => {
        const shown = mount(LevelChip, {global, props: {audience: 'PUBLIC', target: 'inventory', targetId: 1, targetName: 'Bänke',
            share: null, readonly: true}})
        expect(shown.find('[data-testid="lending-offer-level-PUBLIC-trigger"]').exists()).toBe(false)
        expect(shown.find('[data-testid="lending-offer-chip-PUBLIC"]').exists()).toBe(true)
    })

    it('lists the level\'s choices with a tick at the one that holds and sets another with one click', async () => {
        setShare.mockResolvedValue(undefined)
        const chip = mount(LevelChip, {global: {...global, stubs: {...global.stubs, LendingShareModal: true}},
            props: {audience: 'MEMBERS', target: 'art', targetId: 5, targetName: 'Bank', share: null}})

        expect(chip.get('[data-testid="lending-offer-share-inherit"]').attributes('aria-pressed')).toBe('true')
        expect(chip.find('[data-testid="lending-offer-share-some"]').exists()).toBe(false)
        await chip.get('[data-testid="lending-offer-share-all"]').trigger('click')
        await flushPromises()

        expect(setShare).toHaveBeenCalledWith('art', 5, {grant: 'GRANT', scope: 'ALL_PARTNERS', partnerIds: []}, 'MEMBERS')
        expect(chip.emitted('changed')).toHaveLength(1)
    })
})
