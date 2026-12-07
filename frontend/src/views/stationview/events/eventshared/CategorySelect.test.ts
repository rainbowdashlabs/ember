/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {nextTick} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {EventCategory} from '@/api/generated/schema'
import CategorySelect from './CategorySelect.vue'

const reader = vi.hoisted(() => ({editsEvery: false, managed: [] as number[]}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        hasPermission: (permission: string) => permission === 'EVENT_EDIT' && reader.editsEvery,
        managedEventCategoryIds: () => reader.managed,
    }),
}))

const category = (id: number, name: string): EventCategory =>
    ({id, stationId: 'test-station', name, position: id, maxShownEvents: null, isPublic: false, color: null})

const CATEGORIES = [category(1, 'Übungen'), category(2, 'Jugend'), category(3, 'Wettbewerbe')]

/** The category select of the appointment and event group forms, for both kinds of reader. */
describe('CategorySelect', () => {
    beforeEach(() => {
        reader.editsEvery = false
        reader.managed = []
    })

    it('offers whoever edits every appointment every category and none', () => {
        reader.editsEvery = true
        const wrapper = mount(CategorySelect, {props: {categories: CATEGORIES, modelValue: ''}})

        const options = wrapper.findAll('option').map(option => option.text())
        expect(options).toEqual(['-', 'Übungen', 'Jugend', 'Wettbewerbe'])
        expect(wrapper.find('select').attributes('required')).toBeUndefined()
        expect(wrapper.emitted('update:modelValue')).toBeUndefined()
    })

    it('offers a manager of categories only theirs, requires one and picks one of them at once', async () => {
        reader.managed = [3]
        const wrapper = mount(CategorySelect, {props: {categories: CATEGORIES, modelValue: ''}})
        await nextTick()

        expect(wrapper.findAll('option').map(option => option.text())).toEqual(['Wettbewerbe'])
        expect(wrapper.find('select').attributes('required')).toBeDefined()
        expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['3'])
    })

    it('replaces a category the manager does not manage, as a template brings it', async () => {
        reader.managed = [2, 3]
        const wrapper = mount(CategorySelect, {props: {categories: CATEGORIES, modelValue: '2'}})
        await nextTick()
        expect(wrapper.emitted('update:modelValue')).toBeUndefined()

        await wrapper.setProps({modelValue: '1'})

        expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['2'])
    })
})
