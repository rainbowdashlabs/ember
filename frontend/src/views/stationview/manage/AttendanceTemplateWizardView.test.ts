/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {ref} from 'vue'
import AttendanceTemplateWizardView from './AttendanceTemplateWizardView.vue'

const calls = vi.hoisted(() => ({create: vi.fn(), push: vi.fn(), listGroups: vi.fn(), choices: vi.fn()}))
vi.mock('./attendanceconfigedit/createTemplate', async (original) => ({
    ...await original<typeof import('./attendanceconfigedit/createTemplate')>(),
    createTemplateWithParts: calls.create,
}))
vi.mock('@/components/attendance/timerules/timeRuleChoices', () => ({loadTimeRuleChoices: calls.choices}))
vi.mock('@/api', () => ({memberGroups: {listGroups: calls.listGroups}}))
vi.mock('@/composables/useStations', () => ({useStations: () => ({currentStationId: ref('st-1')})}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({push: calls.push}),
}))

function mountView() {
    return mount(AttendanceTemplateWizardView, {
        global: {stubs: {ViewContent: {template: '<div><slot/></div>'}}},
        attachTo: document.body,
    })
}

type View = ReturnType<typeof mountView>

const next = (wrapper: View) => wrapper.get('[data-testid="wizard-next"]').trigger('click')
const title = (wrapper: View) => wrapper.get('[data-testid="wizard-step-title"]').text()

async function walkToSummary(wrapper: View) {
    await wrapper.get('[data-testid="attendance-template-name"]').setValue('Übungsdienst')
    await next(wrapper)
    expect(title(wrapper)).toBe('Wer steht auf der Liste?')
    await wrapper.get('[data-testid="attendance-template-type-MEMBER"]').setValue(true)
    await wrapper.findAll('button').find(button => button.text() === 'Atemschutz')?.trigger('click')
    await next(wrapper)
    await wrapper.get('[data-testid="attendance-field-preset-TEXT"]').trigger('click')
    await wrapper.get('[data-testid="attendance-field-preset-MEMBER"]').trigger('click')
    await next(wrapper)
    expect(title(wrapper)).toBe('Wer bekommt Zeit für Vor- und Nachbereitung?')
    await next(wrapper)
}

/** An attendance template created one question at a time, then its editor. */
describe('AttendanceTemplateWizardView', () => {
    enableAutoUnmount(afterEach)

    beforeEach(() => {
        localStorage.clear()
        Object.values(calls).forEach(call => call.mockReset())
        calls.listGroups.mockResolvedValue([{id: 3, name: 'Atemschutz'}])
        calls.choices.mockResolvedValue({groups: [], tags: [], members: []})
    })

    it('walks through every step and opens the new template in its editor', async () => {
        calls.create.mockResolvedValue({templateId: 5, failedPart: null, error: null})
        const wrapper = mountView()
        await flushPromises()

        await walkToSummary(wrapper)

        expect(wrapper.get('[data-testid="wizard-summary-who"]').text()).toContain('Atemschutz')
        expect(wrapper.get('[data-testid="wizard-summary-fields"]').text()).toContain('Thema, Leitung')
        expect(wrapper.get('[data-testid="wizard-summary-time"]').text()).toContain('Noch keine Regel')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.create).toHaveBeenCalledWith(expect.objectContaining({
            name: 'Übungsdienst',
            userTypes: ['MEMBER'],
            groups: [{groupId: 3, position: 0}],
            fields: [
                expect.objectContaining({name: 'Thema', fieldType: 'TEXT', position: 0}),
                expect.objectContaining({name: 'Leitung', fieldType: 'MEMBER', position: 1, config: expect.objectContaining({autoAttend: true})}),
            ],
            timeRules: [],
        }))
        expect(calls.push).toHaveBeenCalledWith({name: 'station-attendance-config-edit', params: {id: 5}, query: {created: '1'}})
    })

    it('holds a field without a name back', async () => {
        const wrapper = mountView()
        await flushPromises()
        await wrapper.get('[data-testid="attendance-template-name"]').setValue('Dienst')
        await next(wrapper)
        await next(wrapper)

        await wrapper.get('[data-testid="attendance-field-add"]').trigger('click')

        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()
    })

    it('holds a time rule for nobody back', async () => {
        const wrapper = mountView()
        await flushPromises()
        await wrapper.get('[data-testid="attendance-template-name"]').setValue('Dienst')
        await next(wrapper)
        await next(wrapper)
        await next(wrapper)

        await wrapper.get('[data-testid="time-rule-add"]').trigger('click')

        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()
    })

    it('shows the part that failed and leads to the editor instead of offering to create again', async () => {
        calls.create.mockResolvedValue({templateId: 5, failedPart: 'groups', error: new Error('refused')})
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="creation-wizard"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="wizard-partly-created"]').text()).toContain('die Gruppen')
        await wrapper.get('[data-testid="wizard-open-editor"]').trigger('click')
        expect(calls.push).toHaveBeenCalledWith({name: 'station-attendance-config-edit', params: {id: 5}, query: {created: '1'}})
    })

    it('cancels to the list of templates', async () => {
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="wizard-cancel"]').trigger('click')

        expect(calls.push).toHaveBeenCalledWith({name: 'station-attendance-config'})
    })
})
