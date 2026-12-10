/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {enableAutoUnmount, flushPromises, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, describe, expect, it, vi} from 'vitest'
import LoanMessageThread from './LoanMessageThread.vue'

enableAutoUnmount(afterEach)

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

/** The messages of a loan, whoever reads them. */
describe('LoanMessageThread', () => {
    it('signs each message by its side and sends a trimmed one, reading the thread again', async () => {
        const list = vi.fn(async () => [
            {key: '1', mine: false, text: 'Abholung ab 9', system: false, createdAt: '2030-06-01T09:00:00Z'},
            {key: '2', mine: true, text: 'Danke', system: false, createdAt: '2030-06-01T10:00:00Z'},
        ])
        const send = vi.fn(async () => undefined)
        const wrapper = mount(LoanMessageThread, {
            props: {channel: {list, send}, mineLabel: 'Du', otherLabel: 'Die Organisation', maxLength: 10},
            global: {plugins: [i18n]},
        })
        await flushPromises()

        const shown = wrapper.findAll('[data-testid="loan-message"]').map(entry => entry.text())
        expect(shown[0]).toContain('Die Organisation')
        expect(shown[1]).toContain('Du')

        await wrapper.find('textarea').setValue('viel zu langer Text')
        expect(wrapper.find('[data-testid="loan-message-send"]').attributes('disabled')).toBeDefined()

        await wrapper.find('textarea').setValue('  Bis dann ')
        await wrapper.find('[data-testid="loan-message-send"]').trigger('click')
        await flushPromises()
        expect(send).toHaveBeenCalledWith('Bis dann')
        expect(list).toHaveBeenCalledTimes(2)
    })
})
