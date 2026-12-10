/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import RentalEmbedSection from './RentalEmbedSection.vue'
import RentalOpenSection from './RentalOpenSection.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

/** The switch of the public rental. */
describe('RentalOpenSection', () => {
    it('keeps a closed rental closed with the reason where the station cannot send mail', () => {
        const closed = mount(RentalOpenSection, {props: {modelValue: false, canOpen: false}, global: {plugins: [i18n]}})

        expect(closed.findComponent(ToggleSetting).props('disabled')).toBe(true)
        expect(closed.find('[data-testid="rental-cannot-open"]').exists()).toBe(true)
    })

    it('still closes an open rental where the station cannot send mail', () => {
        const open = mount(RentalOpenSection, {props: {modelValue: true, canOpen: false}, global: {plugins: [i18n]}})

        expect(open.findComponent(ToggleSetting).props('disabled')).toBe(false)
    })

    it('opens freely where the station can send mail', () => {
        const wrapper = mount(RentalOpenSection, {props: {modelValue: false, canOpen: true}, global: {plugins: [i18n]}})

        expect(wrapper.findComponent(ToggleSetting).props('disabled')).toBe(false)
        expect(wrapper.find('[data-testid="rental-cannot-open"]').exists()).toBe(false)
    })
})

/** The sites that may frame the catalog. */
describe('RentalEmbedSection', () => {
    it('marks an address the server would refuse and shows the snippet for the station', () => {
        const wrapper = mount(RentalEmbedSection, {
            props: {modelValue: ['https://ff.example', 'http://ff.example'], stationUid: 'uid-1'},
            global: {plugins: [i18n]},
        })

        expect(wrapper.findAll('[data-testid="rental-origin-invalid"]')).toHaveLength(1)
        expect(wrapper.find('[data-testid="rental-snippet"]').text()).toContain('/embed/station/uid-1/rental')
    })

    it('adds an address to fill in', async () => {
        const wrapper = mount(RentalEmbedSection, {
            props: {modelValue: ['https://ff.example'], stationUid: 'uid-1', 'onUpdate:modelValue': (value: string[]) => wrapper.setProps({modelValue: value})},
            global: {plugins: [i18n]},
        })

        await wrapper.find('[data-testid="rental-origin-add"]').trigger('click')
        expect(wrapper.props('modelValue')).toEqual(['https://ff.example', ''])
    })
})
