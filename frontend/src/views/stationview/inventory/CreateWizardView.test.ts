/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {ref} from 'vue'
import CreateWizardView from './CreateWizardView.vue'

const calls = vi.hoisted(() => ({
    create: vi.fn(),
    push: vi.fn(),
    listGroups: vi.fn(),
    listStationGroups: vi.fn(),
}))
vi.mock('./createwizardview/createInventory', () => ({createInventoryFromAnswers: calls.create}))
vi.mock('@/api', () => ({
    memberGroups: {listGroups: calls.listGroups},
    clusterStationGroups: {listGroups: calls.listStationGroups},
}))
vi.mock('@/composables/useStations', () => ({useStations: () => ({currentStationId: ref('st-1')})}))
const rights = vi.hoisted(() => ({held: new Set(['INVENTORY_EDIT', 'INVENTORY_MANAGER'])}))
vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({hasPermission: (permission: string) => rights.held.has(permission)})}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({push: calls.push}),
}))

function mountView(props: Record<string, unknown> = {}) {
    return mount(CreateWizardView, {
        props,
        global: {stubs: {GearIconPicker: true, ViewContent: {template: '<div><slot/></div>'}}},
        attachTo: document.body,
    })
}

type View = ReturnType<typeof mountView>

const next = (wrapper: View) => wrapper.get('[data-testid="wizard-next"]').trigger('click')
const title = (wrapper: View) => wrapper.get('[data-testid="wizard-step-title"]').text()

async function walkClothingToSummary(wrapper: View) {
    await wrapper.get('[data-testid="inventory-example-CLOTHING"]').trigger('click')
    await next(wrapper)
    await wrapper.get('[data-testid="inventory-name"] input, input[data-testid="inventory-name"]').setValue('Jacken')
    await next(wrapper)
    expect(wrapper.get('[data-testid="holds-proposal"]').text()).toContain('einheitliches Inventar')
    await next(wrapper)
    await next(wrapper)
    expect(title(wrapper)).toBe('Welche Größen gibt es?')
    await wrapper.get('input[data-testid="size-label"], [data-testid="size-label"] input').setValue('M')
    await wrapper.get('[data-testid="size-add"]').trigger('click')
    await next(wrapper)
    await next(wrapper)
    expect(title(wrapper)).toBe('Wer soll wie viele davon haben?')
    await next(wrapper)
}

/** An inventory created one question at a time, then its settings with taking stock offered. */
describe('CreateWizardView', () => {
    enableAutoUnmount(afterEach)

    beforeEach(() => {
        localStorage.clear()
        rights.held = new Set(['INVENTORY_EDIT', 'INVENTORY_MANAGER'])
        Object.values(calls).forEach(call => call.mockReset())
        calls.listGroups.mockResolvedValue([{id: 4, name: 'Atemschutz'}])
        calls.listStationGroups.mockResolvedValue([])
    })

    it('walks clothing through its steps and opens the new inventory\'s settings', async () => {
        calls.create.mockResolvedValue({inventoryId: 9, failedPart: null, error: null})
        const wrapper = mountView()
        await flushPromises()

        await walkClothingToSummary(wrapper)

        expect(wrapper.get('[data-testid="wizard-summary-name"]').text()).toContain('Jacken')
        expect(wrapper.get('[data-testid="wizard-summary-holds"]').text()).toContain('Einheitlich')
        expect(wrapper.get('[data-testid="wizard-summary-sizes"]').text()).toContain('M')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.create).toHaveBeenCalledWith(expect.objectContaining({name: 'Jacken', sizes: ['M'], homogeneous: true}))
        expect(calls.push).toHaveBeenCalledWith({name: 'inventory-edit', params: {id: 9}, query: {created: '1'}})
    })

    it('asks kinds instead of sizes and requirements for a collection, and warns of answers pointing two ways', async () => {
        const wrapper = mountView()
        await flushPromises()
        await wrapper.get('[data-testid="inventory-example-SET"]').trigger('click')
        await next(wrapper)
        await wrapper.get('input[data-testid="inventory-name"], [data-testid="inventory-name"] input').setValue('Funk')
        await next(wrapper)

        await wrapper.get('[data-testid="holds-member-yes"]').trigger('click')
        expect(wrapper.find('[data-testid="holds-conflict"]').exists()).toBe(true)
        await next(wrapper)
        await next(wrapper)

        expect(title(wrapper)).toBe('Welche Dinge liegen in der Sammlung?')
        await wrapper.get('[data-testid="draft-art-add"]').trigger('click')
        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()
        await wrapper.get('input[data-testid="art-name"], [data-testid="art-name"] input').setValue('Funkgerät')
        await next(wrapper)
        await next(wrapper)

        expect(title(wrapper)).toBe('Alles richtig?')
        expect(wrapper.get('[data-testid="wizard-summary-arts"]').text()).toContain('Funkgerät')
        expect(wrapper.find('[data-testid="wizard-summary-requirements"]').exists()).toBe(false)
    })

    it('shows a requirement\'s group by its name on the summary', async () => {
        const wrapper = mountView()
        await flushPromises()
        await walkClothingToSummary(wrapper)
        await wrapper.get('[data-testid="wizard-summary-requirements"] button').trigger('click')

        await wrapper.get('[data-testid="draft-requirement-add"]').trigger('click')
        const selects = wrapper.findAll('[data-testid="draft-requirement-0"] select')
        await selects.at(0)?.setValue('group')
        await wrapper.findAll('[data-testid="draft-requirement-0"] select').at(1)?.setValue('4')
        await next(wrapper)

        expect(wrapper.get('[data-testid="wizard-summary-requirements"]').text()).toContain('Atemschutz: 1')
    })

    it('shows the part that failed and leads to the settings instead of offering to create again', async () => {
        calls.create.mockResolvedValue({inventoryId: 9, failedPart: 'sizes', error: new Error('refused')})
        const wrapper = mountView()
        await flushPromises()
        await walkClothingToSummary(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="creation-wizard"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="inventory-wizard-partly"]').text()).toContain('die Größen')
        await wrapper.get('[data-testid="inventory-wizard-open-settings"]').trigger('click')
        expect(calls.push).toHaveBeenCalledWith({name: 'inventory-edit', params: {id: 9}, query: {created: '1'}})
    })

    it('stays on the summary with the failure where the inventory could not be created', async () => {
        calls.create.mockRejectedValue(new Error('down'))
        const wrapper = mountView()
        await flushPromises()
        await walkClothingToSummary(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(title(wrapper)).toBe('Alles richtig?')
        expect(calls.push).not.toHaveBeenCalled()
    })

    it('reads the association\'s station groups where requirements point at its stations, and cancels to the list', async () => {
        const wrapper = mountView({stationScoped: true})
        await flushPromises()

        expect(calls.listStationGroups).toHaveBeenCalled()
        await wrapper.get('[data-testid="wizard-cancel"]').trigger('click')
        expect(calls.push).toHaveBeenCalledWith({name: 'inventory-manage'})
    })

    it('asks nothing beyond the inventory and its sizes of somebody who may only create inventories', async () => {
        rights.held = new Set()
        const wrapper = mountView()
        await flushPromises()
        await wrapper.get('[data-testid="inventory-example-CLOTHING"]').trigger('click')

        expect(wrapper.findAll('[role="button"]').map(step => step.attributes('aria-label')))
            .toEqual(['Beginnen', 'Name', 'Inhalt', 'Eigentum', 'Größen', 'Übersicht'])
    })
})
