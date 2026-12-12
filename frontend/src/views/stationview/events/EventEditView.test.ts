/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, mount} from '@vue/test-utils'
import {computed, ref} from 'vue'
import EventEditView from './EventEditView.vue'
import EventEditBody from './eventeditview/EventEditBody.vue'
import AttachmentsCard from '@/components/attachments/AttachmentsCard.vue'
import {
    type StationFile,
    EventType,
    FederationStatus,
    RestrictionMode,
    ShareScope,
    StationPermission,
    type EventAttachment,
    type EventTemplate,
    type PartnerResponse,
    type RestrictionAudience,
    type TemplateDetailResponse,
} from '@/api/generated/schema'
import {createSessionInfo} from '@/test/mocks/factories'

const api = vi.hoisted(() => ({
    events: {
        getTemplate: vi.fn(),
        getWithdrawalDeadline: vi.fn(async () => ({rule: {kind: 'NONE' as const, at: null, offsetMinutes: null, anchor: null}, closesAt: null})),
        setWithdrawalDeadline: vi.fn(async () => ({rule: {kind: 'NONE' as const, at: null, offsetMinutes: null, anchor: null}, closesAt: null})),
        listTemplateAttachments: vi.fn(),
        getTemplateFieldDefaults: vi.fn(),
        getTemplateFederationShare: vi.fn(),
        getEvent: vi.fn(),
        getRestrictions: vi.fn(),
        getEventFields: vi.fn(),
        getEventReminders: vi.fn(),
        getFieldDefaults: vi.fn(),
        getFederationShare: vi.fn(),
        getPartnerPlaces: vi.fn(),
        listRegistrationFields: vi.fn(),
        listEventAttachments: vi.fn(),
        attachEventFile: vi.fn(),
        getNextDate: vi.fn(),
        createEvent: vi.fn(),
        updateEvent: vi.fn(),
        setFieldDefaults: vi.fn(),
        setEventReminders: vi.fn(),
        setEventFields: vi.fn(),
        setRegistrationFields: vi.fn(),
        setQueueOrder: vi.fn(),
        setFederationShare: vi.fn(),
        removeFederationShare: vi.fn(),
        setPartnerPlaces: vi.fn(),
    },
    eventGroups: {
        eventGroupOfEvent: vi.fn(async (): Promise<unknown> => null), getEventGroup: vi.fn(), partSettings: vi.fn(), setPartLimit: vi.fn(),
    },
    federation: {listPartners: vi.fn()},
    appointmentDocuments: {offeredTemplates: vi.fn(), listRequirements: vi.fn(), setRequirements: vi.fn(async () => [])},
}))
vi.mock('@/api', () => api)

const held = ref<string[]>([])
vi.mock('@/composables/usePermissions', () => ({usePermissions: () => ({isModuleEnabled: () => false})}))
const fee = vi.hoisted(() => ({askOn: vi.fn()}))
vi.mock('./eventshared/usePendingEventFee', async () => {
    const {ref: pendingRef} = await import('vue')
    return {usePendingEventFee: () => ({pending: pendingRef(null), askOn: fee.askOn})}
})
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({
        loaded: ref(true),
        sessionInfo: ref(createSessionInfo()),
        stationTimezone: ref('Europe/Berlin'),
        hasPermission: (permission: string) => held.value.includes(permission),
    }),
}))
const routes = vi.hoisted(() => ({current: {index: 'events'} as {index: string, eventGroupCreate?: string}}))
vi.mock('@/composables/useEventRoutes', () => ({useEventRoutes: () => routes.current}))
const route = vi.hoisted(() => ({params: {} as Record<string, string>, query: {}}))
vi.mock('vue-router', () => ({
    useRoute: () => route,
    useRouter: () => ({push: vi.fn()}),
}))
/** Field 11 is on sheet 4, the template's, and field 21 on sheet 7. */
const SHEET_FIELDS = vi.hoisted(() => [{id: 11, templateId: 4}, {id: 21, templateId: 7}])
vi.mock('./eventeditview/useEventEditData', () => ({
    useEventEditData: (selectedSheet: () => string) => ({
        props: computed(() => ({
            eventTemplates: [], categories: [], templates: [], groups: [], tags: [],
            attendanceFields: SHEET_FIELDS.filter(field => String(field.templateId) === selectedSheet()),
            allMembers: [], groupMembers: new Map(), currentTemplateFields: [],
        })),
        load: async () => undefined,
    }),
}))

const NOBODY: RestrictionAudience = {groupIds: [], memberIds: [], mode: RestrictionMode.AND, tagIds: [], userTypes: []}

const TEMPLATE: EventTemplate = {
    id: 31,
    stationId: '00000000-0000-0000-0000-000000000001',
    name: 'Übungsabend',
    title: null,
    description: null,
    categoryId: null,
    eventType: null,
    requiresRegistration: null,
    requiresConfirmation: null,
    registrationLimit: null,
    queueOrder: null,
    registrationDeadline: {kind: 'NONE', at: null, offsetMinutes: null, anchor: null},
    minRegistrations: null,
    thresholdDays: null,
    attendanceTemplateId: 4,
    restrictionMode: null,
    viewRestrictionMode: RestrictionMode.AND,
}

function partner(id: number, status: FederationStatus = FederationStatus.ACTIVE): PartnerResponse {
    return {partner: {id, status}, partnerStationName: `Wache ${id}`} as PartnerResponse
}

function file(id: number, fileName: string, label: string | null = null, internal = false): EventAttachment {
    return {
        id, eventId: 31, fileId: 40 + id, label, internal, sortOrder: id,
        createdAt: '2026-05-12T10:00:00Z', fileName, mimeType: 'application/pdf', fileSize: 1024, contentHash: `h${id}`, fromEventGroup: false,
    }
}

async function applyTemplateInEditor() {
    const wrapper = mount(EventEditView, {
        global: {renderStubDefaultSlot: true, stubs: {ViewContent: {template: '<div><slot/></div>'}, EventEditBody: true, DocumentRequirementsEditor: true}},
    })
    await flushPromises()
    wrapper.findComponent(EventEditBody).vm.$emit('apply-template', '31')
    await flushPromises()
    return wrapper
}

/**
 * A new appointment made from a template takes over what the template carries, so the save that
 * creates it writes the field starting values and the share. Somebody who may not share
 * appointments gets the share skipped with a note rather than a save that fails over it.
 */
describe('EventEditView creating from a template', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        route.params = {}
        held.value = [StationPermission.EVENTS_FEDERATE]
        api.events.getTemplate.mockResolvedValue({
            template: TEMPLATE, fields: [], registrationFields: [], reminderDays: [],
            restriction: {register: NOBODY, view: NOBODY},
        } satisfies TemplateDetailResponse)
        api.events.listTemplateAttachments.mockResolvedValue([file(1, 'laufzettel.pdf')])
        api.events.getTemplateFieldDefaults.mockResolvedValue([
            {eventId: 31, fieldId: 11, source: 'VALUE', value: 'Halle'},
            {eventId: 31, fieldId: 21, source: 'VALUE', value: 'Hof'},
        ])
        api.events.getTemplateFederationShare.mockResolvedValue({shared: true, scope: ShareScope.SPECIFIC, partnerIds: [5, 6, 9]})
        api.federation.listPartners.mockResolvedValue([partner(5), partner(6, FederationStatus.SUSPENDED)])
        api.appointmentDocuments.offeredTemplates.mockResolvedValue({total: 0, items: []})
        api.appointmentDocuments.listRequirements.mockResolvedValue([])
    })

    /**
     * A new appointment takes files before it exists. They go on last, once everything else of the
     * save has landed, behind the template's, which the server attaches with the creation itself; a
     * file the template brings already is not attached a second time.
     */
    it('attaches the files added to a new appointment at the end of its save, not the template\'s again', async () => {
        api.events.createEvent.mockResolvedValue({id: 55, eventType: EventType.ONE_TIME})
        api.events.attachEventFile.mockImplementation(async (_id: number, fileId: number) => file(9, `datei-${fileId}`))
        const wrapper = await applyTemplateInEditor()
        const card = wrapper.findComponent(AttachmentsCard)
        expect(card.props('pending')).toBe(true)

        card.vm.$emit('add', {id: 70, fileName: 'anfahrt.pdf'} as StationFile)
        card.vm.$emit('add', {id: 41, fileName: 'laufzettel.pdf'} as StationFile)
        await flushPromises()
        expect(api.events.attachEventFile).not.toHaveBeenCalled()

        wrapper.findComponent(EventEditBody).vm.$emit('submit')
        await flushPromises()

        expect(api.events.attachEventFile.mock.calls).toEqual([[55, 70, null, false]])
        expect(api.appointmentDocuments.setRequirements.mock.invocationCallOrder[0])
            .toBeLessThan(api.events.attachEventFile.mock.invocationCallOrder[0]!)
    })

    /** A save refused after the appointment was created changes that appointment when tried again, files included once. */
    it('changes the appointment it created when the save is tried again, and attaches the files once', async () => {
        api.events.createEvent.mockResolvedValue({id: 55, eventType: EventType.ONE_TIME})
        api.events.updateEvent.mockResolvedValue({id: 55, eventType: EventType.ONE_TIME})
        api.events.attachEventFile.mockImplementation(async (_id: number, fileId: number) => file(9, `datei-${fileId}`))
        api.events.setEventReminders.mockRejectedValueOnce({response: {status: 500, data: {}}})
        const wrapper = await applyTemplateInEditor()
        wrapper.findComponent(AttachmentsCard).vm.$emit('add', {id: 70, fileName: 'anfahrt.pdf'} as StationFile)
        await flushPromises()

        wrapper.findComponent(EventEditBody).vm.$emit('submit')
        await flushPromises()
        expect(api.events.attachEventFile).not.toHaveBeenCalled()

        wrapper.findComponent(EventEditBody).vm.$emit('submit')
        await flushPromises()

        expect(api.events.createEvent).toHaveBeenCalledOnce()
        expect(api.events.updateEvent).toHaveBeenCalledWith(55, expect.objectContaining({scope: null}))
        expect(api.events.attachEventFile.mock.calls).toEqual([[55, 70, null, false]])
    })

    it('asks a fee drafted for a new one-off appointment on the day it starts, once it exists', async () => {
        api.events.createEvent.mockResolvedValue({id: 55, eventType: EventType.ONE_TIME})
        const wrapper = await applyTemplateInEditor()
        const body = wrapper.findComponent(EventEditBody)
        body.vm.$emit('update:startTime', '2030-06-01T19:00')
        await flushPromises()

        body.vm.$emit('submit')
        await flushPromises()

        expect(fee.askOn).toHaveBeenCalledWith({eventId: 55, eventDate: '2030-06-01'})
        expect(fee.askOn.mock.invocationCallOrder[0]).toBeGreaterThan(api.events.createEvent.mock.invocationCallOrder[0]!)
    })

    it('saves the withdrawal deadline of a new appointment with sign-up, and none without it', async () => {
        api.events.createEvent.mockResolvedValue({id: 55, eventType: EventType.ONE_TIME})
        const rule = {kind: 'RELATIVE' as const, at: null, offsetMinutes: 2880, anchor: 'MIDNIGHT' as const}
        const wrapper = await applyTemplateInEditor()
        const body = wrapper.findComponent(EventEditBody)
        body.vm.$emit('update:requiresRegistration', true)
        body.vm.$emit('update:withdrawalDeadline', rule)
        await flushPromises()

        body.vm.$emit('submit')
        await flushPromises()
        expect(api.events.setWithdrawalDeadline).toHaveBeenLastCalledWith({kind: 'event', id: 55}, rule)

        body.vm.$emit('update:requiresRegistration', false)
        body.vm.$emit('submit')
        await flushPromises()
        expect(api.events.setWithdrawalDeadline).toHaveBeenLastCalledWith({kind: 'event', id: 55}, expect.objectContaining({kind: 'NONE'}))
    })

    it('asks no fee for a new repeating appointment', async () => {
        api.events.createEvent.mockResolvedValue({id: 55, eventType: EventType.RECURRING})
        const wrapper = await applyTemplateInEditor()
        const body = wrapper.findComponent(EventEditBody)
        body.vm.$emit('update:startTime', '2030-06-01T19:00')
        body.vm.$emit('update:eventType', EventType.RECURRING)
        await flushPromises()

        body.vm.$emit('submit')
        await flushPromises()

        expect(api.events.createEvent).toHaveBeenCalled()
        expect(fee.askOn).not.toHaveBeenCalled()
    })

    it('takes the field starting values into the form', async () => {
        const wrapper = await applyTemplateInEditor()

        const body = wrapper.findComponent(EventEditBody)
        expect(api.events.getTemplateFieldDefaults).toHaveBeenCalledWith(31)
        expect(body.props('fieldDefaults').get(11)).toEqual({source: 'VALUE', value: 'Halle'})
        expect(body.props('fieldDefaults').has(21), 'a field off the template\'s sheet gets no value').toBe(false)
    })

    it('drops the starting values of the sheet left behind when the sheet changes', async () => {
        const wrapper = await applyTemplateInEditor()

        const body = wrapper.findComponent(EventEditBody)
        body.vm.$emit('update:templateId', '7')
        await flushPromises()

        expect(body.props('fieldDefaults').size).toBe(0)
    })

    it('takes the share over, dropping partners that are not active', async () => {
        const wrapper = await applyTemplateInEditor()

        const body = wrapper.findComponent(EventEditBody)
        expect(body.props('federationShared')).toBe(true)
        expect(body.props('federationScope')).toBe(ShareScope.SPECIFIC)
        expect(body.props('federationPartnerIds')).toEqual([5])
        expect(body.props('federationNote')).toContain('2')
    })

    it('skips a template\'s share without the right to share and says so', async () => {
        held.value = []

        const wrapper = await applyTemplateInEditor()

        const body = wrapper.findComponent(EventEditBody)
        expect(api.federation.listPartners).not.toHaveBeenCalled()
        expect(body.props('federationShared')).toBe(false)
        expect(body.props('federationNote')).toContain('Termine föderieren')
        expect(api.events.getTemplateFieldDefaults).toHaveBeenCalledWith(31)
    })

    it('names the template files that are attached on saving', async () => {
        const wrapper = await applyTemplateInEditor()

        expect(wrapper.get('[data-testid="template-files-note"]').text()).toContain('laufzettel.pdf')
    })

    it('says nothing about sharing to somebody without the right when the template shares nothing', async () => {
        held.value = []
        api.events.getTemplateFederationShare.mockResolvedValue({shared: false, scope: null, partnerIds: null})

        const wrapper = await applyTemplateInEditor()

        expect(wrapper.findComponent(EventEditBody).props('federationNote')).toBe('')
    })
})

/**
 * A template applied to an appointment that already exists: the server links a template's files
 * only when it creates an appointment, so the editor attaches them right away, as every change to
 * the files of a saved appointment is written.
 */
describe('EventEditView applying a template to a saved appointment', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        route.params = {id: '12'}
        held.value = [StationPermission.EVENTS_FEDERATE]
        api.events.getTemplate.mockResolvedValue({
            template: TEMPLATE, fields: [], registrationFields: [], reminderDays: [],
            restriction: {register: NOBODY, view: NOBODY},
        } satisfies TemplateDetailResponse)
        api.events.getEvent.mockResolvedValue({id: 12, name: 'Dienst', eventType: EventType.ONE_TIME})
        api.events.getRestrictions.mockResolvedValue({register: NOBODY, view: NOBODY})
        api.events.getEventFields.mockResolvedValue([])
        api.events.getEventReminders.mockResolvedValue([])
        api.events.getFieldDefaults.mockResolvedValue([])
        api.events.getFederationShare.mockResolvedValue({shared: false, scope: null, partnerIds: null})
        api.events.getPartnerPlaces.mockResolvedValue([])
        api.events.listRegistrationFields.mockResolvedValue([])
        api.events.listEventAttachments.mockResolvedValue([file(5, 'schon-da.pdf')])
        api.events.attachEventFile.mockImplementation(async () => file(9, 'neu.pdf'))
        api.events.listTemplateAttachments.mockResolvedValue([
            file(1, 'laufzettel.pdf', 'Laufzettel', false),
            file(5, 'schon-da.pdf'),
            file(2, 'plan.pdf', null, true),
        ])
        api.events.getTemplateFieldDefaults.mockResolvedValue([])
        api.events.getTemplateFederationShare.mockResolvedValue({shared: false, scope: null, partnerIds: null})
        api.federation.listPartners.mockResolvedValue([])
        api.appointmentDocuments.offeredTemplates.mockResolvedValue({total: 0, items: []})
        api.appointmentDocuments.listRequirements.mockResolvedValue([])
    })

    it('attaches the template files in order, with label and flag, leaving files already there', async () => {
        const wrapper = await applyTemplateInEditor()

        expect(api.events.attachEventFile.mock.calls).toEqual([
            [12, 41, 'Laufzettel', false],
            [12, 42, null, true],
        ])
        expect(wrapper.find('[data-testid="template-files-note"]').exists()).toBe(false)
    })
})

/**
 * A part of an event group shows the group's fields in its editor as the group stores them, so a
 * field the part already replaces is still there to strike through, and comes back when the part's
 * own field goes.
 */
describe('EventEditView of a part of an event group', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        route.params = {id: '12'}
        held.value = []
        api.events.getEvent.mockResolvedValue({id: 12, name: 'Übung Samstag', eventType: EventType.ONE_TIME, templateId: 4, categoryId: 6})
        api.events.getRestrictions.mockResolvedValue({register: NOBODY, view: NOBODY})
        api.events.getEventFields.mockResolvedValue([])
        api.events.getEventReminders.mockResolvedValue([])
        api.events.getFieldDefaults.mockResolvedValue([])
        api.events.getFederationShare.mockResolvedValue({shared: false, scope: null, partnerIds: null})
        api.events.getPartnerPlaces.mockResolvedValue([])
        api.events.listRegistrationFields.mockResolvedValue([])
        api.events.listEventAttachments.mockResolvedValue([])
        api.federation.listPartners.mockResolvedValue([])
        api.appointmentDocuments.offeredTemplates.mockResolvedValue({total: 0, items: []})
        api.appointmentDocuments.listRequirements.mockResolvedValue([])
        api.eventGroups.eventGroupOfEvent.mockResolvedValue({
            eventGroupId: 3, eventGroupName: 'Jugendflamme', setId: 1, setName: 'Übung', number: 1, count: 4,
        })
        api.eventGroups.getEventGroup.mockResolvedValue({fields: [{id: 5, name: 'Ort', value: 'Gerätehaus'}]})
        api.eventGroups.partSettings.mockResolvedValue({
            eventGroupId: 3, ownTemplateId: null, ownCategoryId: 6,
            eventGroup: {templateId: 4, categoryId: 2, reminderDays: [3], fieldDefaults: []},
        })
    })

    it('edits the part\'s own template and category and shows the group\'s beside them', async () => {
        const wrapper = mount(EventEditView, {
            global: {renderStubDefaultSlot: true, stubs: {ViewContent: {template: '<div><slot/></div>'}, EventEditBody: true, DocumentRequirementsEditor: true}},
        })
        await flushPromises()

        const body = wrapper.findComponent(EventEditBody)
        expect(api.eventGroups.partSettings).toHaveBeenCalledWith(12)
        expect(body.props('templateId')).toBe('')
        expect(body.props('categoryId')).toBe('6')
        expect(body.props('inheritedSettings')).toEqual({templateId: 4, categoryId: 2, reminderDays: [3], fieldDefaults: []})
    })

    /** A part saves the places it sets itself through the part route, and only where they changed. */
    it('saves the part\'s own places through the part route', async () => {
        api.events.getNextDate.mockResolvedValue(null)
        api.events.updateEvent.mockResolvedValue({id: 12, eventType: EventType.ONE_TIME})
        api.eventGroups.setPartLimit.mockResolvedValue({})
        const wrapper = mount(EventEditView, {
            global: {renderStubDefaultSlot: true, stubs: {ViewContent: {template: '<div><slot/></div>'}, EventEditBody: true, DocumentRequirementsEditor: true}},
        })
        await flushPromises()

        const body = wrapper.findComponent(EventEditBody)
        expect(body.props('registrationLimit')).toBeUndefined()
        body.vm.$emit('update:registrationLimit', 20)
        await flushPromises()
        body.vm.$emit('submit')
        await flushPromises()

        expect(api.eventGroups.setPartLimit).toHaveBeenCalledWith(12, 20)
        expect(api.events.setQueueOrder).not.toHaveBeenCalled()
    })

    it('reads the own fields for editing and the group fields as the group stores them', async () => {
        const wrapper = mount(EventEditView, {
            global: {renderStubDefaultSlot: true, stubs: {ViewContent: {template: '<div><slot/></div>'}, EventEditBody: true, DocumentRequirementsEditor: true}},
        })
        await flushPromises()

        expect(api.events.getEventFields).toHaveBeenCalledWith(12, null, true)
        expect(api.eventGroups.getEventGroup).toHaveBeenCalledWith(3)
        expect(wrapper.findComponent(EventEditBody).props('inheritedFields')).toEqual([
            {id: 5, name: 'Ort', value: 'Gerätehaus'},
        ])
    })
})

/**
 * A saved one-time appointment of a station that is in no group yet offers to join one. A repeating
 * appointment, a new one, a part of a group and the association's appointments, which have no event
 * groups, do not.
 */
describe('EventEditView offering to join an event group', () => {
    function mountEditor() {
        return mount(EventEditView, {
            global: {stubs: {ViewContent: {template: '<div><slot/></div>'}, EventEditBody: true, DocumentRequirementsEditor: true, AddToEventGroupCard: true}},
        })
    }

    beforeEach(() => {
        vi.clearAllMocks()
        route.params = {id: '12'}
        held.value = []
        routes.current = {index: 'events', eventGroupCreate: 'event-group-new'}
        api.events.getEvent.mockResolvedValue({id: 12, name: 'Dienst', eventType: EventType.ONE_TIME})
        api.events.getRestrictions.mockResolvedValue({register: NOBODY, view: NOBODY})
        api.events.getEventFields.mockResolvedValue([])
        api.events.getEventReminders.mockResolvedValue([])
        api.events.getFieldDefaults.mockResolvedValue([])
        api.events.getFederationShare.mockResolvedValue({shared: false, scope: null, partnerIds: null})
        api.events.getPartnerPlaces.mockResolvedValue([])
        api.events.listRegistrationFields.mockResolvedValue([])
        api.events.listEventAttachments.mockResolvedValue([])
        api.federation.listPartners.mockResolvedValue([])
        api.appointmentDocuments.offeredTemplates.mockResolvedValue({total: 0, items: []})
        api.appointmentDocuments.listRequirements.mockResolvedValue([])
        api.eventGroups.eventGroupOfEvent.mockResolvedValue(null)
    })

    /** An appointment of its own keeps its limit in its own save and never touches the part route. */
    it('saves no part places for an appointment of its own', async () => {
        api.events.getNextDate.mockResolvedValue(null)
        api.events.updateEvent.mockResolvedValue({id: 12, eventType: EventType.ONE_TIME})
        const wrapper = mountEditor()
        await flushPromises()

        wrapper.findComponent(EventEditBody).vm.$emit('submit')
        await flushPromises()

        expect(api.events.updateEvent).toHaveBeenCalled()
        expect(api.eventGroups.setPartLimit).not.toHaveBeenCalled()
    })

    /** Saving replaces every question, so an editor that could not read them must not offer to save. */
    it('shows no form where the questions could not be read', async () => {
        api.events.listRegistrationFields.mockRejectedValue({response: {status: 500, data: {}}})
        const wrapper = mountEditor()
        await flushPromises()

        expect(wrapper.findComponent(EventEditBody).exists()).toBe(false)
        expect(api.events.setRegistrationFields).not.toHaveBeenCalled()
    })

    it('offers it for a saved one-time appointment of the station', async () => {
        const wrapper = mountEditor()
        await flushPromises()

        expect(wrapper.findComponent({name: 'AddToEventGroupCard'}).exists()).toBe(true)
    })

    it('does not offer it for a repeating appointment', async () => {
        api.events.getEvent.mockResolvedValue({id: 12, name: 'Dienst', eventType: EventType.RECURRING})
        const wrapper = mountEditor()
        await flushPromises()

        expect(wrapper.findComponent({name: 'AddToEventGroupCard'}).exists()).toBe(false)
    })

    it('does not offer it where there are no event groups', async () => {
        routes.current = {index: 'events'}
        const wrapper = mountEditor()
        await flushPromises()

        expect(wrapper.findComponent({name: 'AddToEventGroupCard'}).exists()).toBe(false)
    })

    it('does not offer it for a new appointment', async () => {
        route.params = {}
        const wrapper = mountEditor()
        await flushPromises()

        expect(wrapper.findComponent({name: 'AddToEventGroupCard'}).exists()).toBe(false)
    })
})
