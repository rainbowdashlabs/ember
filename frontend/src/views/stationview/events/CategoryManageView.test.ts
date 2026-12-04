/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount, type VueWrapper} from '@vue/test-utils'
import {ref} from 'vue'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import IconButton from '@/components/button/IconButton.vue'
import PrimaryButton from '@/components/button/PrimaryButton.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import type {RestrictionSelection} from '@/api/types'
import {createGroup} from '@/test/mocks/factories'
import AudienceField from '@/components/input/AudienceField.vue'
import CategoryManageView from './CategoryManageView.vue'

const listCategories = vi.fn()
const listCategoryManagers = vi.fn()
const updateCategory = vi.fn()
const createCategory = vi.fn()
const setCategoryManagers = vi.fn()
vi.mock('@/api', () => ({
    events: {
        listCategories: () => listCategories(),
        listCategoryManagers: () => listCategoryManagers(),
        updateCategory: (id: number, data: unknown) => updateCategory(id, data),
        createCategory: (data: unknown) => createCategory(data),
        setCategoryManagers: (id: number, managers: unknown) => setCategoryManagers(id, managers),
        deleteCategory: vi.fn(),
        reorderCategories: vi.fn(),
    },
}))
const leaders = createGroup({id: 12, name: 'Betreuer'})
vi.mock('@/api/memberGroups', () => ({listGroups: () => Promise.resolve([leaders])}))
vi.mock('@/api/userTags', () => ({listChoosableTags: () => Promise.resolve([])}))
vi.mock('@/api/stationMembers', () => ({listCompletions: () => Promise.resolve([])}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({loaded: ref(true), hasPermission: () => true})}))

const LEADERS: RestrictionSelection = {userTypes: [], groupIds: [12], tagIds: [], memberIds: [], mode: 'AND'}
const NOBODY: RestrictionSelection = {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: 'AND'}

async function view() {
    const wrapper = shallowMount(CategoryManageView, {global: {renderStubDefaultSlot: true, stubs: {DragList: false}}})
    await flushPromises()
    return wrapper
}

async function save(wrapper: VueWrapper) {
    await (wrapper.findComponent(SaveButton).props('action') as () => Promise<void>)()
    await flushPromises()
}

/** Who manages a category is shown in the list, chosen in the category's dialog and stored only when it changed. */
describe('CategoryManageView', () => {
    beforeEach(() => {
        listCategories.mockReset().mockResolvedValue([
            {id: 7, stationId: 3, name: 'Jugend', position: 0, maxShownEvents: null, isPublic: false, color: null},
            {id: 8, stationId: 3, name: 'Übungen', position: 1, maxShownEvents: null, isPublic: false, color: null},
        ])
        listCategoryManagers.mockReset().mockResolvedValue([
            {categoryId: 7, managers: LEADERS},
            {categoryId: 8, managers: NOBODY},
        ])
        updateCategory.mockReset().mockResolvedValue(undefined)
        createCategory.mockReset().mockResolvedValue({id: 9})
        setCategoryManagers.mockReset().mockResolvedValue(undefined)
    })

    it('shows who manages a category, and nothing for one nobody manages', async () => {
        const wrapper = await view()

        const shown = wrapper.findAll('[data-testid="event-category-managed-by"]')
        expect(shown).toHaveLength(1)
        expect(shown[0]?.text()).toContain('Betreuer')
    })

    it('opens a category with its managers and stores a change to them', async () => {
        const wrapper = await view()

        await wrapper.findAllComponents(IconButton)[0]?.vm.$emit('click')
        const field = wrapper.findComponent(AudienceField)
        expect(field.props('modelValue')).toEqual(LEADERS)

        const changed = {...LEADERS, memberIds: [21]}
        field.vm.$emit('update:modelValue', changed)
        await save(wrapper)

        expect(updateCategory).toHaveBeenCalledWith(7, expect.objectContaining({name: 'Jugend'}))
        expect(setCategoryManagers).toHaveBeenCalledWith(7, changed)
    })

    it('leaves the managers alone where they did not change', async () => {
        const wrapper = await view()

        await wrapper.findAllComponents(IconButton)[0]?.vm.$emit('click')
        await save(wrapper)

        expect(updateCategory).toHaveBeenCalledWith(7, expect.anything())
        expect(setCategoryManagers).not.toHaveBeenCalled()
    })

    it('gives a new category its managers once it is created', async () => {
        const wrapper = await view()

        await wrapper.findComponent(PrimaryButton).vm.$emit('click')
        wrapper.findComponent(TextInput).vm.$emit('update:modelValue', 'Wettbewerbe')
        wrapper.findComponent(AudienceField).vm.$emit('update:modelValue', LEADERS)
        await save(wrapper)

        expect(createCategory).toHaveBeenCalledWith(expect.objectContaining({name: 'Wettbewerbe'}))
        expect(setCategoryManagers).toHaveBeenCalledWith(9, LEADERS)
    })

    it('changes a new category on the next save after its managers were refused', async () => {
        setCategoryManagers.mockReset().mockRejectedValueOnce(new Error('refused')).mockResolvedValue(undefined)
        const wrapper = await view()

        await wrapper.findComponent(PrimaryButton).vm.$emit('click')
        wrapper.findComponent(TextInput).vm.$emit('update:modelValue', 'Wettbewerbe')
        wrapper.findComponent(AudienceField).vm.$emit('update:modelValue', LEADERS)
        await expect(save(wrapper)).rejects.toThrow('refused')
        await save(wrapper)

        expect(createCategory).toHaveBeenCalledTimes(1)
        expect(updateCategory).toHaveBeenCalledWith(9, expect.objectContaining({name: 'Wettbewerbe'}))
        expect(listCategories.mock.calls.length).toBeGreaterThan(1)
    })
})
