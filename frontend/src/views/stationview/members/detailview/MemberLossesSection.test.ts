/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import MemberLossesSection from './MemberLossesSection.vue'

const memberLosses = vi.fn()
vi.mock('@/api', () => ({inventory: {memberLosses: (id: number) => memberLosses(id)}}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

/** A member's replaced losses show on their gear, once there are any. */
describe('MemberLossesSection', () => {
    it('lists what the member lost or damaged and got replaced, with its note', async () => {
        memberLosses.mockResolvedValue([
            {id: 1, stationId: 3, inventoryId: 5, inventoryName: 'Jacken', memberId: 21, memberName: 'Rita', itemName: 'Jacke',
                internalId: 'J-1', sizeLabel: '52', lostAt: '2026-05-01T08:00:00Z', damagedAt: null,
                note: 'Beim Zeltlager liegen gelassen', replacedAt: '2026-05-09T08:00:00Z', procurementId: 4},
        ])
        const section = mount(MemberLossesSection, {props: {memberId: 21}, global: {plugins: [i18n]}})
        await flushPromises()

        expect(memberLosses).toHaveBeenCalledWith(21)
        expect(section.findAll('[data-testid="member-loss"]')).toHaveLength(1)
        expect(section.text()).toContain('Jacke (J-1)')
        expect(section.text()).toContain('Beim Zeltlager liegen gelassen')
    })

    it('shows nothing while the member has lost nothing', async () => {
        memberLosses.mockResolvedValue([])
        const section = mount(MemberLossesSection, {props: {memberId: 21}, global: {plugins: [i18n]}})
        await flushPromises()

        expect(section.find('[data-testid="member-losses"]').exists()).toBe(false)
    })
})
