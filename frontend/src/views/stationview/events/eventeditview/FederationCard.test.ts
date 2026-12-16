/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import FederationCard from './FederationCard.vue'
import type {PartnerResponse} from '@/api/generated/schema'

vi.mock('@/api', () => ({
    federationGroups: {
        overview: vi.fn().mockResolvedValue({groups: [], waiting: []}),
        detail: vi.fn().mockResolvedValue({members: []}),
    },
}))

function partner(id: number, name: string, groupUids: string[]): PartnerResponse {
    return {
        partner: {id, status: 'ACTIVE'},
        partnerStationName: name,
        groups: groupUids.map(uid => ({uid, name: uid})),
    } as unknown as PartnerResponse
}

function card(compact: boolean) {
    return mount(FederationCard, {
        props: {partners: [], canFederate: true, shared: false, scope: 'ALL_PARTNERS', partnerIds: [], places: {}, compact},
        global: {stubs: {'font-awesome-icon': true}},
    })
}

/**
 * At the end of the appointment form the switch names what it does, so sharing needs no heading of its
 * own and keeps its explanation behind an icon.
 */
describe('FederationCard', () => {
    it('shows only the switch and a hint icon in compact form', () => {
        const wrapper = card(true)

        expect(wrapper.find('[data-testid="hint-icon"]').exists()).toBe(true)
        expect(wrapper.find('h3, h2').exists()).toBe(false)
        expect(wrapper.findAll('p').some(paragraph => paragraph.text().includes('Partnerorganisationen'))).toBe(false)
    })

    it('keeps heading and explanation elsewhere', () => {
        const full = card(false)
        expect(full.find('[data-testid="hint-icon"]').exists()).toBe(false)
        expect(full.find('h3').exists()).toBe(true)
    })

    /** The hint belongs to the switch, so it stands beside the switch's label, not at the far end of the card. */
    it('puts the hint icon beside the label of the switch', () => {
        const toggle = card(true).get('[data-testid="federation-share-toggle"]')

        const label = toggle.get('span')
        expect(label.text()).toContain('Mit Partnerorganisationen teilen')
        expect(label.find('[data-testid="hint-icon"]').exists()).toBe(true)
        expect(toggle.find('[role="switch"], button[aria-labelledby]').exists()).toBe(true)
    })

    /** A partner a picked federation group holds is shared with as well, so its places can be arranged. */
    it('arranges places for the partners a picked group holds', () => {
        const wrapper = mount(FederationCard, {
            props: {
                partners: [partner(1, 'FF Nordstadt', ['g-north']), partner(2, 'FF Südstadt', []), partner(3, 'FF Weststadt', [])],
                canFederate: true, shared: true, scope: 'SPECIFIC', partnerIds: [3], groupUids: ['g-north'], places: {},
            },
            global: {stubs: {'font-awesome-icon': true, PartnerPlacesRow: {props: ['partnerName'], template: '<div class="places">{{ partnerName }}</div>'}}},
        })

        expect(wrapper.findAll('.places').map(row => row.text())).toEqual(['FF Nordstadt', 'FF Weststadt'])
    })
})
