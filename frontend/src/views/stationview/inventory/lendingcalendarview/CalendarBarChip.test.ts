/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount, RouterLinkStub} from '@vue/test-utils'
import CalendarBarChip from './CalendarBarChip.vue'
import type {CalendarBar} from '@/api/generated/schema'

vi.mock('@/composables/useContrastingText', async () => {
    const {ref} = await import('vue')
    return {useContrastingText: () => ref('#000000')}
})
vi.mock('vue-router', () => ({RouterLink: RouterLinkStub}))

const bar = {partner: 'Wache Nord', quantity: 2, status: 'LENT', overdue: false} as unknown as CalendarBar

/** A bar that opens its request keeps the text colour worked out for its background. */
describe('CalendarBarChip', () => {
    it('draws its link in the colour of the bar, not as a link', () => {
        const chip = mount(CalendarBarChip, {props: {bar, label: 'Wache Nord', to: '/x'}})

        const link = chip.findComponent(RouterLinkStub)
        expect(link.classes()).toContain('row-link')
        expect(link.classes()).toContain('text-inherit')
        expect(chip.attributes('style')).toContain('color: #000000')
    })
})
