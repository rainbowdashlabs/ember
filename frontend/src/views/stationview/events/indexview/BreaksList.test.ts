/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {events} from '@/api'
import type {BreakCalendar, EventBreak} from '@/api/generated/schema'
import DeleteButton from '@/components/button/DeleteButton.vue'
import EditButton from '@/components/button/EditButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import TextInput from '@/components/input/text/TextInput.vue'
import ToggleSetting from '@/components/input/toggle/ToggleSetting.vue'
import BreaksList from './BreaksList.vue'

const session = vi.hoisted(() => ({edits: true}))
vi.mock('@/api', () => ({
    events: {
        listBreakCalendars: vi.fn(),
        subscribeBreakCalendar: vi.fn(),
        removeBreakCalendar: vi.fn(),
        setBreakHidden: vi.fn(),
    },
}))
vi.mock('@/composables/useSession', () => ({useSession: () => ({hasPermission: () => session.edits})}))

const BERLIN: BreakCalendar = {
    id: 5, name: 'Schulferien Berlin', address: 'https://ferien.example/be.ics', stationId: 's',
    lastSuccessAt: '2026-12-30T08:00:00Z', failure: null,
}
const OWN: EventBreak = {id: 1, name: 'Lager', startDate: '2027-01-08', endDate: '2027-01-09', stationId: 's', calendarId: null}
const WINTER: EventBreak = {id: 2, name: 'Winterferien', startDate: '2027-02-01', endDate: '2027-02-06', stationId: 's', calendarId: 5}
const FREE_DAY: EventBreak = {id: 3, name: 'Unterrichtsfreier Tag', startDate: '2027-05-07', endDate: '2027-05-07', stationId: 's', calendarId: 5}

async function mountList() {
    const wrapper: VueWrapper = await mountSuspended(BreaksList, {
        props: {breaks: [OWN, WINTER]},
        global: {stubs: {Modal: {props: ['modelValue'], template: '<div v-if="modelValue"><slot/></div>'}}},
    })
    await flushPromises()
    return wrapper
}

/** The breaks of an organisation, those that follow a calendar among them. */
describe('BreaksList', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        session.edits = true
        vi.mocked(events.listBreakCalendars).mockResolvedValue({calendars: [BERLIN], hidden: [FREE_DAY]})
    })

    it('lets a break of a calendar only be hidden and shows which calendar it follows', async () => {
        const wrapper = await mountList()
        const [own, winter] = wrapper.findAll('[data-testid="break"]')

        expect(own!.findComponent(EditButton).exists()).toBe(true)
        expect(winter!.text()).toContain('Schulferien Berlin')
        expect(winter!.findComponent(EditButton).exists()).toBe(false)
        expect(winter!.findComponent(DeleteButton).exists()).toBe(false)

        winter!.findComponent(IconButton).vm.$emit('click')
        await flushPromises()
        expect(events.setBreakHidden).toHaveBeenCalledWith(2, true)
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('brings a hidden break back', async () => {
        const wrapper = await mountList()
        const row = wrapper.find('[data-testid="hidden-break"]')
        expect(row.text()).toContain('Unterrichtsfreier Tag')

        row.findComponent(IconButton).vm.$emit('click')
        await flushPromises()

        expect(events.setBreakHidden).toHaveBeenCalledWith(3, false)
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('adds a calendar and keeps the dialog open where it cannot be fetched', async () => {
        const wrapper = await mountList()
        await wrapper.find('[data-testid="break-calendar-open"]').trigger('click')
        const [name, address] = wrapper.findAllComponents(TextInput)
        name!.vm.$emit('update:modelValue', ' Ferien ')
        address!.vm.$emit('update:modelValue', ' webcal://ferien.example/ni.ics ')
        await flushPromises()
        const submit = () => wrapper.find('[data-testid="break-calendar-subscribe"]')

        vi.mocked(events.subscribeBreakCalendar).mockRejectedValueOnce(new Error('unreachable'))
        await submit().trigger('click')
        await flushPromises()
        expect(submit().exists()).toBe(true)
        expect(wrapper.findAllComponents(FailureAlert).some(alert => alert.props('failure') != null)).toBe(true)
        expect(wrapper.emitted('changed')).toBeUndefined()

        await submit().trigger('click')
        await flushPromises()
        expect(events.subscribeBreakCalendar)
            .toHaveBeenLastCalledWith({name: 'Ferien', address: 'webcal://ferien.example/ni.ics'})
        expect(submit().exists()).toBe(false)
        expect(wrapper.emitted('changed')).toHaveLength(1)
    })

    it('removes a calendar with its breaks unless they are kept', async () => {
        const wrapper = await mountList()
        const calendar = wrapper.find('[data-testid="break-calendar"]')

        calendar.findComponent(DeleteButton).vm.$emit('click')
        await flushPromises()
        wrapper.findComponent(ToggleSetting).vm.$emit('update:modelValue', true)
        await flushPromises()
        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(events.removeBreakCalendar).toHaveBeenLastCalledWith(5, true)

        calendar.findComponent(DeleteButton).vm.$emit('click')
        await flushPromises()
        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(events.removeBreakCalendar).toHaveBeenLastCalledWith(5, false)
    })

    it('shows why a calendar could not be fetched', async () => {
        vi.mocked(events.listBreakCalendars)
            .mockResolvedValue({calendars: [{...BERLIN, failure: 'UNREACHABLE'}], hidden: []})
        const wrapper = await mountList()

        expect(wrapper.find('[data-testid="break-calendar"]').text())
            .toContain('Der Kalender ließ sich zuletzt nicht abrufen.')
    })

    it('asks for no calendars where the reader does not edit breaks', async () => {
        session.edits = false
        const wrapper = await mountList()

        expect(events.listBreakCalendars).not.toHaveBeenCalled()
        expect(wrapper.find('[data-testid="break-calendar-open"]').exists()).toBe(false)
        expect(wrapper.findComponent(IconButton).exists()).toBe(false)
    })
})
