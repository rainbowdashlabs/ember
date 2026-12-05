/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import AttendanceConfigView from './AttendanceConfigView.vue'
import DeleteButton from '@/components/button/DeleteButton.vue'
import IconButton from '@/components/button/IconButton.vue'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'

const listTemplates = vi.fn()
const deleteTemplate = vi.fn()
const getTemplate = vi.fn()
const listTemplateTimeRules = vi.fn()
const createTemplateWithParts = vi.fn()

vi.mock('@/api', () => ({
    attendance: {
        listTemplates: (...args: unknown[]) => listTemplates(...args),
        deleteTemplate: (...args: unknown[]) => deleteTemplate(...args),
        getTemplate: (...args: unknown[]) => getTemplate(...args),
        listTemplateTimeRules: (...args: unknown[]) => listTemplateTimeRules(...args),
    },
}))
vi.mock('./attendanceconfigedit/createTemplate', async (original) => ({
    ...await original<typeof import('./attendanceconfigedit/createTemplate')>(),
    createTemplateWithParts: (...args: unknown[]) => createTemplateWithParts(...args),
}))

const audience = {userTypes: [], groupIds: [3], tagIds: [], memberIds: [], mode: 'OR'}
const rule = (label: string, intact: boolean) => ({
    id: label.length, label, preparationMinutes: 30, followUpMinutes: 0, position: 0, intact,
    audience: intact ? audience : {...audience, groupIds: []},
})

async function mountList() {
    const wrapper = await mountSuspended(AttendanceConfigView)
    await new Promise(resolve => setTimeout(resolve, 0))
    await wrapper.vm.$nextTick()
    return wrapper
}

async function copy(wrapper: Awaited<ReturnType<typeof mountList>>) {
    await wrapper.findComponent(IconButton).vm.$emit('click', new MouseEvent('click'))
    await new Promise(resolve => setTimeout(resolve, 0))
    await wrapper.vm.$nextTick()
}

/**
 * Deleting a template once took every sheet made from it, with everybody's attendance. The question
 * asked before it is the last place a reader learns what deleting does, so it has to show that the
 * sheets stay.
 */
describe('AttendanceConfigView', () => {
    beforeEach(() => {
        listTemplates.mockReset()
        deleteTemplate.mockReset()
        listTemplates.mockResolvedValue([{id: 3, stationId: '7f3c2a10-0000-4000-8000-000000000001', name: 'Sommerlager'}])
        deleteTemplate.mockResolvedValue(undefined)
        getTemplate.mockReset()
        listTemplateTimeRules.mockReset()
        createTemplateWithParts.mockReset()
        getTemplate.mockResolvedValue({
            id: 3,
            name: 'Sommerlager',
            userTypes: ['MEMBER'],
            groups: [{groupId: 3, position: 0}],
            fields: [{id: 8, name: ' Thema ', fieldType: 'TEXT', position: 4,
                config: {required: false, autoAttend: false, defaultValue: null, groupId: null, options: null, width: null}}],
        })
        listTemplateTimeRules.mockResolvedValue([rule('Ausbilder', true), rule('Verloren', false)])
        createTemplateWithParts.mockResolvedValue({templateId: 9, failedPart: null, error: null})
    })

    it('copies a template with its member types, groups, fields and the time rules that still name somebody', async () => {
        const wrapper = await mountList()

        await copy(wrapper)

        expect(createTemplateWithParts).toHaveBeenCalledWith({
            name: 'Sommerlager (Kopie)',
            userTypes: ['MEMBER'],
            groups: [{groupId: 3, position: 0}],
            fields: [expect.objectContaining({name: 'Thema', fieldType: 'TEXT', position: 0})],
            timeRules: [{label: 'Ausbilder', preparationMinutes: 30, followUpMinutes: 0, audience}],
        })
        expect(listTemplates).toHaveBeenCalledTimes(2)
    })

    it('shows a copy that did not arrive in full, ahead of a list that could not be read again', async () => {
        createTemplateWithParts.mockResolvedValue({templateId: 9, failedPart: 'fields', error: new Error('refused')})
        const wrapper = await mountList()
        listTemplates.mockRejectedValue(new Error('down'))

        await copy(wrapper)

        expect(wrapper.text()).toContain('nicht alles aus der Vorlage kam mit')
    })

    it('says before deleting that the template is archived and its sheets stay', async () => {
        const wrapper = await mountSuspended(AttendanceConfigView)
        await new Promise(resolve => setTimeout(resolve, 0))
        await wrapper.vm.$nextTick()

        await wrapper.findComponent(DeleteButton).vm.$emit('click', new MouseEvent('click'))
        await wrapper.vm.$nextTick()

        const message = wrapper.findComponent(ConfirmDeleteModal).props('message') as string
        expect(message).toContain('Sommerlager')
        expect(message).toContain('archiviert')
        expect(message).toContain('bleiben')
        expect(message).not.toContain('ebenfalls gelöscht')
    })
})
