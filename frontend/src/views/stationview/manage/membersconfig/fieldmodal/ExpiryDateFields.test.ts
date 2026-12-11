/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import ExpiryDateFields from './ExpiryDateFields.vue'
import {expirySettingsOf} from '@/util/expiry'

/** Reminding the groups that look after a field is offered only where groups can look after it. */
describe('ExpiryDateFields', () => {
    it('offers to remind the caretakers on a station field only', async () => {
        const station = await mountSuspended(ExpiryDateFields, {props: {modelValue: expirySettingsOf({}), caretakers: true}})
        const association = await mountSuspended(ExpiryDateFields, {props: {modelValue: expirySettingsOf({})}})

        expect(station.text()).toContain('Betreuende Gruppen erinnern')
        expect(association.text()).not.toContain('Betreuende Gruppen erinnern')
    })
})
