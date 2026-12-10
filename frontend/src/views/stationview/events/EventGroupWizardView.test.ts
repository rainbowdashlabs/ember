/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {reactive, ref} from 'vue'
import EventGroupWizardView from './EventGroupWizardView.vue'

const calls = vi.hoisted(() => ({
    createEventGroup: vi.fn(),
    createPart: vi.fn(),
    setPartRequired: vi.fn(),
    writeSettings: vi.fn(),
    attachFiles: vi.fn(),
    push: vi.fn(),
    fillSettings: vi.fn(),
    takeRequirements: vi.fn(),
    readTemplate: vi.fn(),
    askOn: vi.fn(),
    order: [] as string[],
    finance: false,
}))

vi.mock('@/api', () => ({eventGroups: {createPart: calls.createPart, setPartRequired: calls.setPartRequired}}))
vi.mock('@/composables/useStations', () => ({useStations: () => ({currentStationId: ref('st-1')})}))
vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({isModuleEnabled: () => calls.finance})}))
vi.mock('./eventshared/useEventFeeSetup', async original => {
    const {computed: feeComputed} = await import('vue')
    return {
        ...await original<typeof import('./eventshared/useEventFeeSetup')>(),
        useEventFeeSetup: () => ({mayAsk: feeComputed(() => calls.finance), load: vi.fn(() => Promise.resolve())}),
    }
})
vi.mock('./eventshared/usePendingEventFee', async () => {
    const {ref: pendingRef} = await import('vue')
    return {usePendingEventFee: () => ({pending: pendingRef({name: 'Lehrgang', amountCents: 2000}), askOn: calls.askOn})}
})
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({loaded: ref(true), hasPermission: () => false, stationTimezone: ref('Europe/Berlin')}),
}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({push: calls.push}),
}))
vi.mock('./eventgroupeditview/useEventGroupEditor', async (original) => {
    const actual = await original<typeof import('./eventgroupeditview/useEventGroupEditor')>()
    const {emptyRestriction} = await import('@/components/input/restriction')
    return {
        ...actual,
        useEventGroupEditor: (_: unknown, defaultSetName: string) => ({
            federationShare: {
                state: reactive({federationShared: false, federationScope: 'ALL_PARTNERS', federationPartnerIds: [], federationPlaces: {}}),
                partners: ref([]),
                loadPartners: vi.fn(() => Promise.resolve()),
            },
            groups: ref([]), tags: ref([]), members: ref([]), groupMembers: ref(new Map()),
            details: ref(actual.emptyEventGroupDetails()),
            sets: ref([{id: null, name: defaultSetName, minimum: 1, maximum: null}]),
            registration: ref(emptyRestriction()),
            view: ref(emptyRestriction()),
            questions: ref([]), fields: ref([]),
            dateSettings: {
                request: () => ({templateId: null, categoryId: null, reminderDays: [], fieldDefaults: []}),
                fill: calls.fillSettings,
            },
            requirements: {load: vi.fn(() => Promise.resolve()), takeFrom: calls.takeRequirements},
            fromTemplate: {
                templates: ref([]), props: ref({templates: [], leftOut: [], present: [], files: []}),
                loadTemplates: vi.fn(() => Promise.resolve()), read: calls.readTemplate, attachFiles: calls.attachFiles,
            },
            loadChoices: vi.fn(() => Promise.resolve()),
            applyTemplate: vi.fn(),
            createEventGroup: calls.createEventGroup,
            writeSettings: calls.writeSettings,
        }),
    }
})

function mountView() {
    return mount(EventGroupWizardView, {
        global: {stubs: {ViewContent: {template: '<div><slot/></div>'}, AboutStep: {template: '<p>about</p>'}, EventGroupSignUpFields: true}},
        attachTo: document.body,
    })
}

type View = ReturnType<typeof mountView>

const next = (wrapper: View) => wrapper.get('[data-testid="wizard-next"]').trigger('click')
const title = (wrapper: View) => wrapper.get('[data-testid="wizard-step-title"]').text()

/** Walks to the summary with a name and two appointments, the second required. */
async function walkToSummary(wrapper: View) {
    const vm = wrapper.vm as unknown as {$: {setupState: {details: {name: string}}}}
    vm.$.setupState.details.name = 'Grundlehrgang'
    await flushPromises()
    await next(wrapper)
    expect(title(wrapper)).toBe('Wie wird aus den Terminen gewählt?')
    await next(wrapper)
    expect(title(wrapper)).toBe('Welche Termine gehören dazu?')
    for (const [index, day] of ['2027-03-06', '2027-03-07'].entries()) {
        await wrapper.get('[data-testid="event-group-wizard-add-part"]').trigger('click')
        const row = wrapper.get(`[data-testid="event-group-wizard-part-${index}"]`)
        await row.get('[data-testid="event-group-part-name"]').setValue(`Tag ${index + 1}`)
        const moments = row.findAll('[data-moment] input')
        await moments.at(0)?.setValue(day)
        await moments.at(1)?.setValue('08:00')
        await moments.at(2)?.setValue(day)
        await moments.at(3)?.setValue('16:00')
    }
    await wrapper.get('[data-testid="event-group-wizard-part-1"]').find('[role="switch"], input[type="checkbox"], button').trigger('click')
    for (let step = 0; step < (calls.finance ? 5 : 4); step++) await next(wrapper)
    expect(title(wrapper)).toBe('Alles richtig?')
}

/** An event group created one question at a time, with its appointments in their blocks. */
describe('EventGroupWizardView', () => {
    enableAutoUnmount(afterEach)

    beforeEach(() => {
        localStorage.clear()
        Object.values(calls).forEach(call => {
            if (typeof call === 'function') call.mockReset()
        })
        calls.createEventGroup.mockResolvedValue({eventGroup: {id: 5}, sets: [{id: 31}]})
        calls.order = []
        calls.finance = false
        calls.createPart.mockImplementation((_: number, request: {name: string}) => {
            calls.order.push(`part ${request.name}`)
            return Promise.resolve({eventId: request.name === 'Tag 1' ? 101 : 102})
        })
        calls.writeSettings.mockImplementation(() => {
            calls.order.push('settings')
            return Promise.resolve()
        })
        calls.attachFiles.mockResolvedValue([])
    })

    it('creates the group, its appointments in their block with the required one marked, then opens its editor', async () => {
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper)

        expect(wrapper.get('[data-testid="wizard-summary-appointments"]').text()).toContain('Tag 1')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.createEventGroup).toHaveBeenCalledWith(null)
        expect(calls.createPart.mock.calls.map(([groupId, request]) => [groupId, request.name, request.setId]))
            .toEqual([[5, 'Tag 1', 31], [5, 'Tag 2', 31]])
        expect(calls.setPartRequired).toHaveBeenCalledWith(5, 102, true)
        expect(calls.writeSettings).toHaveBeenCalledWith(5, false)
        expect(calls.order).toEqual(['settings', 'part Tag 1', 'part Tag 2'])
        expect(calls.attachFiles).toHaveBeenCalledWith(5)
        expect(calls.askOn, 'no fee where the station keeps no finances').not.toHaveBeenCalled()
        expect(calls.push).toHaveBeenCalledWith({name: 'event-group-edit', params: {eventGroupId: 5}, query: {created: '1'}})
    })

    it('asks the fee drafted on the way on the earliest appointment created', async () => {
        calls.finance = true
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper)

        expect(wrapper.get('[data-testid="wizard-summary-fee"]').text()).toContain('Lehrgang')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.askOn).toHaveBeenCalledWith(101, '2027-03-06')
    })

    it('asks the fee on the earliest appointment that was created when an earlier one failed', async () => {
        calls.finance = true
        calls.createPart.mockImplementation((_: number, request: {name: string}) =>
            (request.name === 'Tag 1' ? Promise.reject(new Error('refused')) : Promise.resolve({eventId: 102})))
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.askOn).toHaveBeenCalledWith(102, '2027-03-07')
    })

    it('creates the other appointments when one fails, names it and leads to the editor', async () => {
        calls.createPart.mockImplementation((_: number, request: {name: string}) =>
            (request.name === 'Tag 1' ? Promise.reject(new Error('refused')) : Promise.resolve({eventId: 102})))
        const wrapper = mountView()
        await flushPromises()
        await walkToSummary(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.createPart).toHaveBeenCalledTimes(2)
        expect(calls.setPartRequired).toHaveBeenCalledWith(5, 102, true)
        expect(wrapper.get('[data-testid="wizard-partly-created"]').text()).toContain('Nicht angelegt: Tag 1.')
        await wrapper.get('[data-testid="wizard-open-editor"]').trigger('click')
        expect(calls.push).toHaveBeenCalledWith({name: 'event-group-edit', params: {eventGroupId: 5}, query: {created: '1'}})
    })

    it('holds the group back without an appointment', async () => {
        const wrapper = mountView()
        await flushPromises()
        const vm = wrapper.vm as unknown as {$: {setupState: {details: {name: string}}}}
        vm.$.setupState.details.name = 'Grundlehrgang'
        await flushPromises()
        await next(wrapper)
        await next(wrapper)

        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()
    })

    it('resumes a draft with its settings and share, and takes the template\'s documents and files again', async () => {
        localStorage.setItem('storage_consent', 'accepted')
        const settings = {templateId: 4, categoryId: 2, reminderDays: [1], fieldDefaults: []}
        localStorage.setItem('creation_wizard_drafts', JSON.stringify({
            'event-group:st-1': {
                answers: {
                    templateId: 9, settings, share: {federationShared: true},
                    sets: [{id: null, name: 'Theorie', minimum: 1, maximum: null}, {id: null, name: 'Praxis', minimum: 1, maximum: null}],
                    parts: [{key: 'p', name: 'Übung', start: '2027-03-06T08:00', end: '2027-03-06T16:00', setIndex: 1, required: false}],
                },
                stepId: 'about',
                visited: ['about'],
                savedAt: Date.now(),
            },
        }))
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="wizard-draft-resume"]').trigger('click')
        await flushPromises()

        expect(calls.fillSettings).toHaveBeenCalledWith(expect.objectContaining({templateId: 4, categoryId: 2, reminderDays: [1]}))
        expect(calls.takeRequirements).toHaveBeenCalledWith({kind: 'event-templates', id: 9})
        expect(calls.readTemplate).toHaveBeenCalledWith(9)
        const vm = wrapper.vm as unknown as {$: {setupState: {parts: {setIndex: number}[]}}}
        expect(vm.$.setupState.parts.map(part => part.setIndex), 'the appointment stays in its block').toEqual([1])
    })
})
