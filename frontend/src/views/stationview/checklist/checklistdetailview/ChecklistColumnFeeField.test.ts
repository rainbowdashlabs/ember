/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it, vi} from 'vitest'
import ChecklistColumnFeeField from './ChecklistColumnFeeField.vue'

vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({isModuleEnabled: () => true})}))
vi.mock('@/api/finance', () => ({listEventFees: vi.fn(async () => [])}))

const SOURCE = {eventId: 3, eventDate: '2026-07-04', eventName: 'Zeltlager'}

/** The fee a checklist column follows, and the mark of a column that lost its fee as the checklist moved. */
describe('ChecklistColumnFeeField', () => {
    it('shows that a column no longer follows a fee once the checklist stopped following its date', async () => {
        const field = await mountSuspended(ChecklistColumnFeeField, {props: {modelValue: null, source: SOURCE, cleared: true}})
        await flushPromises()

        expect(field.get('[data-testid="checklist-column-fee-cleared"]').text()).toContain('Nicht mehr mit einem Beitrag verbunden')
    })

    it('shows nothing for a column ticked by hand where the date asks no fee', async () => {
        const field = await mountSuspended(ChecklistColumnFeeField, {props: {modelValue: null, source: SOURCE}})
        await flushPromises()

        expect(field.find('[data-testid="checklist-column-fee"]').exists()).toBe(false)
    })
})
