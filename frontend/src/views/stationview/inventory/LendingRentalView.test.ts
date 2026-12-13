/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, shallowMount} from '@vue/test-utils'
import {computed} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {FieldType, type RentalField, type RentalSettings} from '@/api/generated/schema'
import ConfirmDeleteModal from '@/components/feedback/ConfirmDeleteModal.vue'
import SaveButton from '@/components/button/SaveButton.vue'
import LendingRentalView from './LendingRentalView.vue'
import RentalEmbedSection from './lendingrentalview/RentalEmbedSection.vue'
import RentalLimitsSection from './lendingrentalview/RentalLimitsSection.vue'
import RentalNotifySection from './lendingrentalview/RentalNotifySection.vue'
import RentalOpenSection from './lendingrentalview/RentalOpenSection.vue'
import RentalQuestionsSection from './lendingrentalview/RentalQuestionsSection.vue'
import {blankRentalField} from './lendingrentalview/rentalFieldDraft'
import RentalInvoicingSection from './lendingrentalview/RentalInvoicingSection.vue'

enableAutoUnmount(afterEach)

const api = vi.hoisted(() => ({
    getRentalSettings: vi.fn(),
    saveRentalSettings: vi.fn(),
    listRentalFields: vi.fn(),
    createRentalField: vi.fn(),
    updateRentalField: vi.fn(),
    deleteRentalField: vi.fn(),
    orderRentalFields: vi.fn(),
}))
vi.mock('@/api/lendingRental', () => api)
vi.mock('@/api/stationMembers', () => ({
    listCompletions: vi.fn(async () => [{id: 4, name: 'Mia', email: null, userType: 'MEMBER'}]),
}))
let financeOn = false
vi.mock('@/composables/useSession', () => ({
    useSession: () => ({sessionInfo: computed(() => ({stationId: 'uid-1'})), isModuleEnabled: () => financeOn}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

const SETTINGS: RentalSettings = {
    stationId: 'uid-1', enabled: false, termsText: 'Bedingungen', privacyLink: null, noticeDays: 2, longestDays: 14,
    horizonMonths: 12, defaultMaxPerRequest: 10, notifyMemberIds: [], embedOrigins: [], guestRetentionDays: null, depositCapCents: null,
}

function field(id: number, position: number, name: string): RentalField {
    return {id, stationId: 'uid-1', name, fieldType: FieldType.TEXT, required: false, position, config: {}}
}

async function page() {
    const wrapper = shallowMount(LendingRentalView, {global: {plugins: [i18n], renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

function settingsSave(wrapper: Awaited<ReturnType<typeof page>>) {
    return wrapper.findAllComponents(SaveButton).find(button => button.attributes('data-testid') === 'rental-settings-save')!
}

/** The page on which a lending manager sets up the public rental. */
describe('LendingRentalView', () => {
    beforeEach(() => {
        vi.clearAllMocks()
        financeOn = false
        api.getRentalSettings.mockResolvedValue({settings: SETTINGS, canOpen: true, longestRetentionDays: 180})
        api.listRentalFields.mockResolvedValue([field(2, 1, 'Anlass'), field(1, 0, 'Anschrift')])
    })

    it('shows where loans are invoiced only while the organisation keeps its finances here', async () => {
        expect((await page()).findComponent(RentalInvoicingSection).exists()).toBe(false)
        financeOn = true
        expect((await page()).findComponent(RentalInvoicingSection).exists()).toBe(true)
    })

    it('shows the settings, the members to notify and the questions in their order', async () => {
        const wrapper = await page()

        expect(wrapper.findComponent(RentalOpenSection).props()).toEqual(expect.objectContaining({modelValue: false, canOpen: true}))
        expect(wrapper.findComponent(RentalLimitsSection).props('noticeDays')).toBe(2)
        expect(wrapper.findComponent(RentalNotifySection).props('members')).toEqual([expect.objectContaining({value: '4', name: 'Mia'})])
        expect(wrapper.findComponent(RentalEmbedSection).props('stationUid')).toBe('uid-1')
        expect(wrapper.findComponent(RentalQuestionsSection).props('modelValue').map((entry: {name: string}) => entry.name)).toEqual(['Anschrift', 'Anlass'])
    })

    it('offers saving only while the sites and the retention fit what the server takes', async () => {
        const wrapper = await page()
        expect(wrapper.findComponent(RentalLimitsSection).props('longestRetentionDays')).toBe(180)
        expect(settingsSave(wrapper).props('disabled')).toBe(false)

        wrapper.findComponent(RentalEmbedSection).vm.$emit('update:modelValue', ['https://ff.example:70000'])
        await flushPromises()
        expect(settingsSave(wrapper).props('disabled')).toBe(true)

        wrapper.findComponent(RentalEmbedSection).vm.$emit('update:modelValue', Array.from({length: 21}, (_, i) => `https://ff${i}.example`))
        await flushPromises()
        expect(settingsSave(wrapper).props('disabled')).toBe(true)

        wrapper.findComponent(RentalEmbedSection).vm.$emit('update:modelValue', ['https://ff.example', ''])
        wrapper.findComponent(RentalLimitsSection).vm.$emit('update:guestRetentionDays', 181)
        await flushPromises()
        expect(settingsSave(wrapper).props('disabled')).toBe(true)

        wrapper.findComponent(RentalLimitsSection).vm.$emit('update:guestRetentionDays', 30)
        await flushPromises()
        expect(settingsSave(wrapper).props('disabled')).toBe(false)
    })

    it('hands a station that cannot send mail on to the switch', async () => {
        api.getRentalSettings.mockResolvedValue({settings: SETTINGS, canOpen: false, longestRetentionDays: 180})
        const wrapper = await page()

        expect(wrapper.findComponent(RentalOpenSection).props('canOpen')).toBe(false)
    })

    it('saves every setting at once, chosen members included', async () => {
        api.saveRentalSettings.mockResolvedValue({settings: {...SETTINGS, enabled: true, notifyMemberIds: [4]}, canOpen: true, longestRetentionDays: 180})
        const wrapper = await page()

        wrapper.findComponent(RentalOpenSection).vm.$emit('update:modelValue', true)
        wrapper.findComponent(RentalNotifySection).vm.$emit('update:notify', 'members')
        wrapper.findComponent(RentalNotifySection).vm.$emit('update:memberIds', ['4'])
        wrapper.findComponent(RentalLimitsSection).vm.$emit('update:defaultMaxPerRequest', 20)
        await flushPromises()
        await (settingsSave(wrapper).props('action') as () => Promise<void>)()

        expect(api.saveRentalSettings).toHaveBeenCalledWith(expect.objectContaining({enabled: true, notifyMemberIds: [4], defaultMaxPerRequest: 20}))
        expect(wrapper.findComponent(RentalNotifySection).props('notify')).toBe('members')
    })

    it('writes new and changed questions and then their order', async () => {
        api.createRentalField.mockResolvedValue(field(7, 2, 'Telefon im Notfall'))
        const wrapper = await page()
        const questions = wrapper.findComponent(RentalQuestionsSection)

        const drafts = questions.props('modelValue')
        questions.vm.$emit('update:modelValue', [drafts[1], drafts[0], {...blankRentalField(), name: 'Telefon im Notfall'}])
        await flushPromises()
        api.listRentalFields.mockResolvedValue([field(2, 0, 'Anlass'), field(1, 1, 'Anschrift'), field(7, 2, 'Telefon im Notfall')])
        await (questions.props('saveFields') as () => Promise<void>)()

        expect(api.updateRentalField).toHaveBeenCalledTimes(2)
        expect(api.createRentalField).toHaveBeenCalledWith(expect.objectContaining({name: 'Telefon im Notfall', fieldType: 'TEXT'}))
        expect(api.orderRentalFields).toHaveBeenCalledWith([2, 1, 7])
    })

    it('asks before removing a saved question and drops an unsaved one at once', async () => {
        api.deleteRentalField.mockResolvedValue(undefined)
        const wrapper = await page()
        const questions = wrapper.findComponent(RentalQuestionsSection)
        questions.vm.$emit('update:modelValue', [...questions.props('modelValue'), blankRentalField()])
        await flushPromises()

        questions.vm.$emit('delete', 2)
        await flushPromises()
        expect(questions.props('modelValue')).toHaveLength(2)
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(false)

        questions.vm.$emit('delete', 0)
        await flushPromises()
        expect(wrapper.findComponent(ConfirmDeleteModal).props('modelValue')).toBe(true)
        wrapper.findComponent(ConfirmDeleteModal).vm.$emit('confirm')
        await flushPromises()
        expect(api.deleteRentalField).toHaveBeenCalledWith(1)
        expect(questions.props('modelValue').map((entry: {name: string}) => entry.name)).toEqual(['Anlass'])
    })
})
