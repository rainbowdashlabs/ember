/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it, vi} from 'vitest'
import AgreementMark from './AgreementMark.vue'

const downloadAuthed = vi.hoisted(() => vi.fn())
vi.mock('@/util/downloadAuthed', () => ({downloadAuthed}))
vi.mock('@/api/lending', () => ({loanPaperworkFileUrl: (id: number, documentId: number) => `paperwork/${id}/${documentId}`}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function mark(signed: boolean) {
    return mount(AgreementMark, {
        props: {requestId: 9, agreement: {documentId: 42, signed}},
        global: {plugins: [i18n], stubs: {'font-awesome-icon': true, AppIcon: true}},
    })
}

/** The agreement of a guest loan on its row: signed or waiting, opening the PDF on a click. */
describe('AgreementMark', () => {
    it('shows whether the guest signed', () => {
        expect(mark(true).find('[data-testid="agreement-mark-signed"]').exists()).toBe(true)
        const waiting = mark(false)
        expect(waiting.find('[data-testid="agreement-mark-unsigned"]').exists()).toBe(true)
        expect(waiting.get('[data-testid="agreement-mark-unsigned"]').attributes('aria-label')).toBe('lendingOverview.agreementUnsigned')
    })

    it('opens the agreement', async () => {
        const wrapper = mark(false)
        await wrapper.get('[data-testid="agreement-mark-unsigned"]').trigger('click')
        await flushPromises()
        expect(downloadAuthed).toHaveBeenCalledWith('paperwork/9/42')
    })
})
