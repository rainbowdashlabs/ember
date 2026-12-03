/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, shallowMount} from '@vue/test-utils'
import {beforeEach, describe, expect, it, vi} from 'vitest'
import type {PaperEntry} from '@/api/generated/schema'
import PaperEntryView from './PaperEntryView.vue'
import PaperEntryForm from './paperentryview/PaperEntryForm.vue'
import PaperSheetStatus from './paperentryview/PaperSheetStatus.vue'

const api = vi.hoisted(() => ({quiz: {getPaperSheet: vi.fn()}, stationMembers: {listMembers: vi.fn()}}))
vi.mock('@/api', () => api)
vi.mock('vue-router', () => ({useRoute: () => ({params: {code: 'K7Q2'}})}))

function sheet(overrides: Partial<PaperEntry>): PaperEntry {
    return {
        code: 'K7Q2', testId: 3, testTitle: 'Grundlagen', memberId: null, memberName: null,
        attemptId: null, voided: false, attempts: [], questions: [], ...overrides,
    }
}

async function mounted() {
    const wrapper = shallowMount(PaperEntryView, {global: {renderStubDefaultSlot: true}})
    await flushPromises()
    return wrapper
}

/** A sheet that takes answers shows the form; an entered or voided one shows where it stands instead. */
describe('PaperEntryView', () => {
    beforeEach(() => {
        vi.resetAllMocks()
        api.stationMembers.listMembers.mockResolvedValue([])
    })

    it('shows the link to the attempt of an entered sheet instead of the form', async () => {
        api.quiz.getPaperSheet.mockResolvedValue(sheet({attemptId: 41, memberId: 8, memberName: 'Anna Weber'}))
        const wrapper = await mounted()

        expect(wrapper.findComponent(PaperEntryForm).exists()).toBe(false)
        expect(wrapper.findComponent(PaperSheetStatus).exists()).toBe(true)
        expect(api.stationMembers.listMembers).not.toHaveBeenCalled()
    })

    it('shows the attempt instead of the form when the person it was printed for already has one', async () => {
        api.quiz.getPaperSheet.mockResolvedValue(sheet({memberId: 8, memberName: 'Anna Weber', attempts: [{memberId: 8, attemptId: 52}]}))
        const wrapper = await mounted()

        expect(wrapper.findComponent(PaperEntryForm).exists()).toBe(false)
        expect(wrapper.findComponent(PaperSheetStatus).exists()).toBe(true)
    })

    it('shows the form with the members to choose from for a blank sheet', async () => {
        api.quiz.getPaperSheet.mockResolvedValue(sheet({}))
        const wrapper = await mounted()

        expect(api.quiz.getPaperSheet).toHaveBeenCalledWith('K7Q2')
        expect(wrapper.findComponent(PaperEntryForm).exists()).toBe(true)
        expect(api.stationMembers.listMembers).toHaveBeenCalledOnce()
    })
})
