/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import QuestionReportList from './QuestionReportList.vue'
import type {QuizQuestionReport} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: {acknowledgeReport: vi.fn()}}))

const report = {id: 31, questionId: 7, note: 'Die Abkürzung fehlt', reporterName: 'Mia', createdAt: '2026-12-01T10:00:00Z'} as unknown as QuizQuestionReport

/** A report offers to write its question again with its note, except where the catalog is only read. */
describe('QuestionReportList', () => {
    it('hands on the report whose question is to be written again', async () => {
        const list = mount(QuestionReportList, {props: {reports: [report]}})

        await list.get('[data-testid="report-regenerate"]').trigger('click')

        expect(list.emitted('regenerate')).toEqual([[report]])
    })

    it('offers nothing to do where the catalog is only read', () => {
        const list = mount(QuestionReportList, {props: {reports: [report], readonly: true}})

        expect(list.find('[data-testid="report-regenerate"]').exists()).toBe(false)
    })
})
