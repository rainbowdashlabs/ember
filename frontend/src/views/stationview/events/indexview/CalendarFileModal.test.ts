/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {flushPromises, type VueWrapper} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {events} from '@/api'
import type {CalendarBreak, EventBreak} from '@/api/generated/schema'
import FileUploadButton from '@/components/button/FileUploadButton.vue'
import FailureAlert from '@/components/feedback/FailureAlert.vue'
import CheckboxInput from '@/components/input/toggle/CheckboxInput.vue'
import CalendarFileModal from './CalendarFileModal.vue'

vi.mock('@/api', () => ({
    events: {readCalendarFile: vi.fn(), createBreak: vi.fn()},
}))

const AUTUMN: CalendarBreak = {uid: 'a', name: 'Herbstferien', startDate: '2026-10-19', endDate: '2026-10-31'}
const WINTER: CalendarBreak = {uid: 'w', name: 'Winterferien', startDate: '2027-02-01', endDate: '2027-02-06'}
const EASTER: CalendarBreak = {uid: 'e', name: 'Osterferien', startDate: '2027-03-22', endDate: '2027-04-02'}

async function chooseFile(wrapper: VueWrapper) {
    wrapper.findComponent(FileUploadButton).vm.$emit('select', new File([''], 'ferien.ics'))
    await flushPromises()
}

/** The open dialog of an organisation that has the autumn holidays already. */
async function mountDialog() {
    const {name, startDate, endDate} = AUTUMN
    const wrapper: VueWrapper = await mountSuspended(CalendarFileModal, {
        props: {
            modelValue: true,
            breaks: [{id: 1, name, startDate, endDate, stationId: 's', calendarId: null}],
            'onUpdate:modelValue': (shown: boolean) => wrapper.setProps({modelValue: shown}),
        },
        global: {stubs: {Modal: {template: '<div><slot/></div>'}}},
    })
    return wrapper
}

async function mountWithFile() {
    const wrapper = await mountDialog()
    await chooseFile(wrapper)
    return wrapper
}

async function submit(wrapper: VueWrapper) {
    await wrapper.find('[data-testid="calendar-file-import"]').trigger('click')
    await flushPromises()
}

function isOpen(wrapper: VueWrapper) {
    return (wrapper.props() as {modelValue: boolean}).modelValue
}

function boxes(wrapper: VueWrapper) {
    return wrapper.findAllComponents(CheckboxInput).map(box => [box.props('modelValue'), box.props('disabled')])
}

function writtenNames() {
    return vi.mocked(events.createBreak).mock.calls.map(([entry]) => entry.name)
}

/** Taking breaks over from a calendar file. */
describe('CalendarFileModal', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        vi.mocked(events.readCalendarFile).mockResolvedValue({entries: [AUTUMN, WINTER, EASTER], leftOut: 2})
        vi.mocked(events.createBreak).mockResolvedValue({} as EventBreak)
    })

    it('writes the chosen breaks and leaves out those already there', async () => {
        const wrapper = await mountWithFile()
        expect(boxes(wrapper)).toEqual([[false, true], [true, false], [true, false]])
        expect(wrapper.text()).toContain('sich wiederholen: 2')

        wrapper.findAllComponents(CheckboxInput)[2]!.vm.$emit('update:modelValue', false)
        await flushPromises()
        await submit(wrapper)

        expect(vi.mocked(events.createBreak).mock.calls)
            .toEqual([[{name: 'Winterferien', startDate: '2027-02-01', endDate: '2027-02-06'}]])
        expect(wrapper.emitted('imported')).toHaveLength(1)
        expect(isOpen(wrapper)).toBe(false)
    })

    it('stays open after a failure and never writes a break twice, not even from the file chosen again', async () => {
        const wrapper = await mountWithFile()
        vi.mocked(events.createBreak)
            .mockResolvedValueOnce({} as EventBreak)
            .mockRejectedValueOnce(new Error('down'))

        await submit(wrapper)
        expect(isOpen(wrapper)).toBe(true)
        expect(wrapper.emitted('imported')).toBeUndefined()
        expect(wrapper.findComponent(FailureAlert).props('failure')).not.toBeNull()

        await chooseFile(wrapper)
        expect(wrapper.findComponent(FailureAlert).props('failure')).toBeNull()
        expect(boxes(wrapper)).toEqual([[false, true], [false, true], [true, false]])

        await submit(wrapper)
        expect(writtenNames()).toEqual(['Winterferien', 'Osterferien', 'Osterferien'])
        expect(wrapper.emitted('imported')).toHaveLength(1)
    })

    it('stops writing once it is closed and lets the page read again after the last answer', async () => {
        const wrapper = await mountWithFile()
        let answer: (entry: EventBreak) => void = () => undefined
        vi.mocked(events.createBreak).mockReturnValueOnce(new Promise(resolve => { answer = resolve }))

        await submit(wrapper)
        await wrapper.setProps({modelValue: false})
        expect(wrapper.emitted('imported')).toBeUndefined()

        answer({} as EventBreak)
        await flushPromises()
        expect(writtenNames()).toEqual(['Winterferien'])
        expect(wrapper.emitted('imported')).toHaveLength(1)
    })

    it('opens without the failure or the file of last time', async () => {
        vi.mocked(events.readCalendarFile).mockRejectedValueOnce(new Error('no calendar'))
        const wrapper = await mountWithFile()
        expect(wrapper.findComponent(FailureAlert).props('failure')).not.toBeNull()

        await wrapper.setProps({modelValue: false})
        await wrapper.setProps({modelValue: true})

        expect(wrapper.findComponent(FailureAlert).props('failure')).toBeNull()
        expect(boxes(wrapper)).toEqual([])
    })

    it('shows that a file holds nothing to take over', async () => {
        vi.mocked(events.readCalendarFile).mockResolvedValue({entries: [], leftOut: 0})
        const wrapper = await mountWithFile()

        expect(wrapper.text()).toContain('Die Datei enthält keine ganztägigen Einträge.')
        expect(wrapper.text()).not.toContain('sich wiederholen:')
    })
})
