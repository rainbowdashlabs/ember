/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import BaseInput from '@/components/input/BaseInput.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import PracticalRunSelect from './PracticalRunSelect.vue'
import PracticalSettingsForm from './PracticalSettingsForm.vue'

const RUN = {id: 4, name: 'Frühjahr', protocol: 'Leistungsabzeichen', date: '2026-04-11', open: true}

function mounted() {
    return shallowMount(PracticalSettingsForm, {
        props: {settings: {runId: null, run: null, passThreshold: null, linkedAttempts: 0}, runs: [RUN], busy: false},
        global: {renderStubDefaultSlot: true},
    })
}

/** The form sends the run and a threshold from 0 to 100, or none, and holds back anything else. */
describe('PracticalSettingsForm', () => {
    it('sends the chosen run and threshold', async () => {
        const wrapper = mounted()
        wrapper.findComponent(PracticalRunSelect).vm.$emit('update:modelValue', 4)
        wrapper.findComponent(BaseInput).vm.$emit('update:modelValue', '80')
        await wrapper.find('form').trigger('submit')

        expect(wrapper.emitted('save')).toEqual([[{runId: 4, passThreshold: 80}]])
    })

    it('sends no threshold for an empty field', async () => {
        const wrapper = mounted()
        await wrapper.find('form').trigger('submit')

        expect(wrapper.emitted('save')).toEqual([[{runId: null, passThreshold: null}]])
    })

    it('holds back a threshold above 100', async () => {
        const wrapper = mounted()
        wrapper.findComponent(BaseInput).vm.$emit('update:modelValue', '120')
        await wrapper.vm.$nextTick()
        await wrapper.find('form').trigger('submit')

        expect(wrapper.emitted('save')).toBeUndefined()
        expect(wrapper.findComponent(PrimaryButton).attributes('disabled')).toBeDefined()
    })
})
