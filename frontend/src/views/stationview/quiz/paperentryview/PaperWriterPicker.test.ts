/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {shallowMount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import MemberSelectInput from '@/components/input/select/MemberSelectInput.vue'
import type {MemberLike} from '@/components/input/select/memberOption'
import PaperWriterPicker from './PaperWriterPicker.vue'

const MEMBERS: MemberLike[] = [
    {id: 5, name: 'Anna Weber'},
    {id: 6, name: 'Jonas Becker'},
    {id: 7, name: 'Lea Schmidt'},
]

/** People who already have an attempt at the test are not offered as the writer of a blank sheet. */
describe('PaperWriterPicker', () => {
    it('leaves out everybody with an attempt and shows how many', () => {
        const wrapper = shallowMount(PaperWriterPicker, {props: {modelValue: '', members: MEMBERS, takenIds: [6, 7]}})

        const offered = wrapper.findComponent(MemberSelectInput).props('members') ?? []
        expect(offered.map(option => option.value)).toEqual(['5'])
        expect(wrapper.find('[data-testid="paper-writers-left-out"]').exists()).toBe(true)
    })

    it('offers everybody when nobody has an attempt yet', () => {
        const wrapper = shallowMount(PaperWriterPicker, {props: {modelValue: '', members: MEMBERS, takenIds: []}})

        expect(wrapper.findComponent(MemberSelectInput).props('members')).toHaveLength(3)
        expect(wrapper.find('[data-testid="paper-writers-left-out"]').exists()).toBe(false)
    })
})
