/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import EnumerationInput from './EnumerationInput.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

/** An enumeration offers one field per expected item and keeps them as lines. */
describe('EnumerationInput', () => {
    it('shows one field per expected item and writes each field as its own line', async () => {
        const view = mount(EnumerationInput, {props: {config: {requiredCount: 3}, label: 'Q', modelValue: '', 'onUpdate:modelValue': (value: string) => view.setProps({modelValue: value})}})

        const fields = view.findAll('input')
        expect(fields).toHaveLength(3)

        await fields[1]?.setValue('Schaum')
        expect(view.props('modelValue')).toBe('\nSchaum')
        await view.findAll('input')[0]?.setValue('Wasser')
        expect(view.props('modelValue')).toBe('Wasser\nSchaum')
    })
})
