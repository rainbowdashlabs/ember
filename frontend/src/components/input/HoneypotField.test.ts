/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import HoneypotField from './HoneypotField.vue'

/**
 * The hidden field a person never reaches and a script fills in.
 */
describe('HoneypotField', () => {
    it('stays out of sight, out of screen readers and out of the tab order', () => {
        const view = mount(HoneypotField)

        expect(view.get('div').attributes('aria-hidden')).toBe('true')
        expect(view.get('div').classes()).toContain('-left-[10000px]')
        const input = view.get('input')
        expect(input.attributes('tabindex')).toBe('-1')
        expect(input.attributes('autocomplete')).toBe('off')
    })

    it('is labelled, so a script reads it as an ordinary field', () => {
        const view = mount(HoneypotField)

        const id = view.get('input').attributes('id')
        expect(view.get('label').attributes('for')).toBe(id)
        expect(view.get('label').text()).toBe('Dieses Feld bitte leer lassen')
        expect(view.get('input').attributes('name')).toBe('website')
    })

    it('takes another field name where a form asks for one', () => {
        const view = mount(HoneypotField, {props: {name: 'homepage'}})

        expect(view.get('input').attributes('name')).toBe('homepage')
    })

    it('hands on what a script wrote into it', async () => {
        const view = mount(HoneypotField, {props: {modelValue: ''}})

        await view.get('input').setValue('https://spam.example')

        expect(view.emitted('update:modelValue')?.at(-1)).toEqual(['https://spam.example'])
    })
})
