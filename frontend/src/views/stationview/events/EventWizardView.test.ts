/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {computed, reactive, ref} from 'vue'
import EventWizardView from './EventWizardView.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'

const calls = vi.hoisted(() => ({
    createEvent: vi.fn(),
    push: vi.fn(),
    writeParts: vi.fn(),
    applyEventTemplate: vi.fn(),
    takeOverCarried: vi.fn(),
    takeFrom: vi.fn(),
    reset: vi.fn(),
    query: {} as Record<string, string>,
    templates: [] as {id: number, name: string, title: string | null}[],
    partners: [] as {id: number}[],
    federate: true,
    finance: false,
    askOn: vi.fn(),
}))

vi.mock('@/api', () => ({events: {createEvent: calls.createEvent}}))
vi.mock('@/composables/useStations', () => ({useStations: () => ({currentStationId: ref('st-1')})}))
vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({isModuleEnabled: () => calls.finance})}))
vi.mock('./eventshared/useEventFeeSetup', () => ({useEventFeeSetup: () => ({mayAsk: computed(() => calls.finance), load: vi.fn(() => Promise.resolve())})}))
vi.mock('./eventshared/usePendingEventFee', () => ({
    usePendingEventFee: () => ({pending: ref({name: 'Zeltlager', amountCents: 4000}), askOn: calls.askOn}),
}))
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        loaded: ref(true),
        hasPermission: (permission: string) => permission === 'EVENTS_FEDERATE' ? calls.federate : true,
        managedEventCategoryIds: () => [],
        stationTimezone: ref('Europe/Berlin'),
    }),
}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRouter: () => ({push: calls.push}),
    useRoute: () => ({query: calls.query}),
}))
vi.mock('./eventeditview/useEventEditor', async (original) => {
    const {useEventForm} = await import('./eventeditview/useEventForm')
    return {
        ...await original<typeof import('./eventeditview/useEventEditor')>(),
        useEventEditor: () => {
            const form = useEventForm()
            return {
                form,
                data: {
                    props: computed(() => ({
                        eventTemplates: calls.templates, categories: [{id: 2, name: 'Übung'}], templates: [],
                        attendanceFields: [], groups: [], tags: [], allMembers: [], groupMembers: new Map(),
                        currentTemplateFields: [],
                    })),
                    load: vi.fn(() => Promise.resolve()),
                },
                federationShare: {
                    state: reactive({federationShared: false, federationScope: 'ALL_PARTNERS', federationPartnerIds: [], federationPlaces: {}}),
                    partners: ref(calls.partners),
                    loadPartners: vi.fn(() => Promise.resolve()),
                },
                fieldDefaults: {defaults: ref(new Map()), setSource: vi.fn(), setValue: vi.fn()},
                documentRequirements: {load: vi.fn(() => Promise.resolve()), takeFrom: calls.takeFrom},
                registrationFields: ref([]),
                applyEventTemplate: async (id: number) => {
                    await calls.applyEventTemplate(id)
                    form.state.name = 'Aus Vorlage'
                    form.appliedTemplateId.value = id
                    return {shareSkipped: false, droppedPartners: 0}
                },
                takeOverCarried: calls.takeOverCarried,
                reset: () => {
                    calls.reset()
                    form.state.name = ''
                },
                writeParts: calls.writeParts,
            }
        },
    }
})

function mountView() {
    return mount(EventWizardView, {
        global: {stubs: {ViewContent: {template: '<div><slot/></div>'}, MarkdownEditor: true, FederationCard: true}},
        attachTo: document.body,
    })
}

type View = ReturnType<typeof mountView>

const next = (wrapper: View) => wrapper.get('[data-testid="wizard-next"]').trigger('click')
const title = (wrapper: View) => wrapper.get('[data-testid="wizard-step-title"]').text()

async function fillWhat(wrapper: View) {
    await wrapper.get('input[data-testid="event-name"], [data-testid="event-name"] input').setValue('Übungsdienst')
    const dates = wrapper.findAll('[data-testid="event-start"] input, [data-testid="event-end"] input')
    await dates.at(0)?.setValue('2030-06-01')
    await dates.at(1)?.setValue('19:00')
    await dates.at(2)?.setValue('2030-06-01')
    await dates.at(3)?.setValue('21:00')
}

/** A single appointment created one question at a time, then its editor. */
describe('EventWizardView', () => {
    enableAutoUnmount(afterEach)

    beforeEach(() => {
        localStorage.clear()
        for (const call of [calls.createEvent, calls.push, calls.writeParts, calls.applyEventTemplate, calls.takeOverCarried, calls.takeFrom, calls.reset]) call.mockReset()
        calls.query = {}
        calls.templates = []
        calls.partners = []
        calls.federate = true
        calls.finance = false
        calls.askOn.mockReset()
        calls.createEvent.mockResolvedValue({id: 42})
        calls.writeParts.mockResolvedValue(undefined)
    })

    it('asks what and when first where there is no template, and holds an incomplete appointment back', async () => {
        const wrapper = mountView()
        await flushPromises()

        expect(title(wrapper)).toBe('Was findet wann statt?')
        expect(wrapper.get('[data-testid="wizard-next"]').attributes('disabled')).toBeDefined()
        expect(wrapper.findAll('[role="button"]').map(step => step.attributes('aria-label')))
            .toEqual(['Was und wann', 'Anwesenheit', 'Wo', 'Wer', 'Anmeldung', 'Übersicht'])
    })

    it('starts from a template the way the editor applies one', async () => {
        calls.templates = [{id: 7, name: 'Übungsabend', title: 'Übung'}]
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="event-wizard-template-7"]').trigger('click')
        await flushPromises()

        expect(calls.applyEventTemplate).toHaveBeenCalledWith(7)
        await next(wrapper)
        expect((wrapper.get('[data-testid="event-name"]').element as HTMLInputElement).value).toBe('Aus Vorlage')
    })

    it('creates the appointment, writes what hangs off it and opens its editor', async () => {
        const wrapper = mountView()
        await flushPromises()
        await fillWhat(wrapper)
        for (let step = 0; step < 5; step++) await next(wrapper)

        expect(title(wrapper)).toBe('Alles richtig?')
        expect(wrapper.get('[data-testid="wizard-summary-what"]').text()).toContain('Übungsdienst')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.createEvent).toHaveBeenCalledWith(expect.objectContaining({name: 'Übungsdienst', eventType: 'ONE_TIME'}))
        expect(calls.writeParts).toHaveBeenCalledWith(42, false)
        expect(calls.push).toHaveBeenCalledWith({name: 'event-edit', params: {id: 42}, query: {created: '1'}})
    })

    it('asks the fee drafted on the way on the day of the appointment once it exists', async () => {
        calls.finance = true
        const wrapper = mountView()
        await flushPromises()
        await fillWhat(wrapper)
        for (let step = 0; step < 6; step++) await next(wrapper)

        expect(wrapper.get('[data-testid="wizard-summary-fee"]').text()).toContain('Zeltlager')
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.askOn).toHaveBeenCalledWith({eventId: 42, eventDate: '2030-06-01'})
        expect(calls.push).toHaveBeenCalledWith({name: 'event-edit', params: {id: 42}, query: {created: '1'}})
    })

    it('asks no fee where the station keeps no finances', async () => {
        const wrapper = mountView()
        await flushPromises()
        await fillWhat(wrapper)
        for (let step = 0; step < 5; step++) await next(wrapper)

        expect(wrapper.find('[data-testid="wizard-summary-fee"]').exists()).toBe(false)
        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.askOn).not.toHaveBeenCalled()
    })

    it('goes back where it was sent from, such as the next setup step', async () => {
        calls.query = {returnTo: '/station/setup/kb-seed'}
        const wrapper = mountView()
        await flushPromises()
        await fillWhat(wrapper)
        for (let step = 0; step < 5; step++) await next(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(calls.push).toHaveBeenCalledWith('/station/setup/kb-seed')
    })

    it('shows what failed once the appointment exists and leads to its editor', async () => {
        calls.writeParts.mockRejectedValue(new Error('refused'))
        const wrapper = mountView()
        await flushPromises()
        await fillWhat(wrapper)
        for (let step = 0; step < 5; step++) await next(wrapper)

        await wrapper.get('[data-testid="wizard-finish"]').trigger('click')
        await flushPromises()

        expect(wrapper.find('[data-testid="creation-wizard"]').exists()).toBe(false)
        expect(wrapper.get('[data-testid="wizard-partly-created"]').text()).toContain('Der Termin wurde angelegt')
        await wrapper.get('[data-testid="wizard-open-editor"]').trigger('click')
        expect(calls.push).toHaveBeenCalledWith({name: 'event-edit', params: {id: 42}, query: {created: '1'}})
    })

    it('asks about sharing only where the reader may share and partners exist', async () => {
        calls.partners = [{id: 3}]
        const wrapper = mountView()
        await flushPromises()

        expect(wrapper.findAll('[role="button"]').map(step => step.attributes('aria-label'))).toContain('Partner')
    })

    it('starts over when the reader chooses a different start, so two templates never pile up', async () => {
        calls.templates = [{id: 7, name: 'Übungsabend', title: null}, {id: 8, name: 'Dienstabend', title: null}]
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="event-wizard-template-7"]').trigger('click')
        await flushPromises()
        expect(calls.reset).not.toHaveBeenCalled()

        await wrapper.get('[data-testid="event-wizard-template-8"]').trigger('click')
        await flushPromises()
        expect(calls.reset).toHaveBeenCalledTimes(1)
        expect(calls.applyEventTemplate).toHaveBeenLastCalledWith(8)

        await wrapper.get('[data-testid="event-wizard-template-none"]').trigger('click')
        await flushPromises()
        expect(calls.reset).toHaveBeenCalledTimes(2)
        expect(calls.applyEventTemplate).toHaveBeenCalledTimes(2)
    })

    it('resumes a draft into the editor state and takes the template\'s parts again', async () => {
        calls.templates = [{id: 7, name: 'Übungsabend', title: null}]
        seedDraft(7)
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="wizard-draft-resume"]').trigger('click')
        await flushPromises()

        expect((wrapper.get('[data-testid="event-name"]').element as HTMLInputElement).value).toBe('Aus dem Entwurf')
        expect(calls.takeFrom).toHaveBeenCalledWith({kind: 'event-templates', id: 7})
        expect(calls.takeOverCarried).toHaveBeenCalledWith(7)
    })

    it('shows when the template\'s parts cannot be taken again on resuming', async () => {
        calls.templates = [{id: 7, name: 'Übungsabend', title: null}]
        calls.takeOverCarried.mockRejectedValue(new Error('gone'))
        seedDraft(7)
        const wrapper = mountView()
        await flushPromises()

        await wrapper.get('[data-testid="wizard-draft-resume"]').trigger('click')
        await flushPromises()

        expect(wrapper.findAllComponents(FailureAlert).some(alert => alert.props('failure') != null)).toBe(true)
        expect(calls.takeOverCarried).toHaveBeenCalledWith(7)
    })
})

/** A draft of the wizard as a reader left it, from template 7, standing on what and when. */
function seedDraft(eventTemplateId: number) {
    localStorage.setItem('storage_consent', 'accepted')
    const form = {
        name: 'Aus dem Entwurf', description: '', categoryId: '', templateId: '', eventType: 'ONE_TIME', dayOfWeek: '1',
        startTime: '', endTime: '', repeatUntil: '', requiresRegistration: false, requiresConfirmation: false,
        registrationDeadline: {kind: 'NONE'}, queueOrder: 'TIME', restriction: {userTypes: [], groupIds: [], tagIds: [], mode: 'OR'},
        viewRestriction: {userTypes: [], groupIds: [], tagIds: [], mode: 'OR'}, fields: [], reminders: [],
    }
    localStorage.setItem('creation_wizard_drafts', JSON.stringify({
        'event:events:st-1': {
            answers: {started: true, eventTemplateId, form, questions: []},
            stepId: 'what',
            visited: ['template', 'what'],
            savedAt: Date.now(),
        },
    }))
}
