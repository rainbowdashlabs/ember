/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import {createI18n} from 'vue-i18n'
import ResendConfirmation from './ResendConfirmation.vue'

const resendVerification = vi.fn()
vi.mock('@/api', () => ({auth: {resendVerification: (data: unknown) => resendVerification(data)}}))

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

/** A sign-in refused for an unconfirmed address offers a new confirmation mail. */
describe('ResendConfirmation', () => {
    it('asks for a new mail for what was typed and shows that it is on its way', async () => {
        resendVerification.mockResolvedValue({message: 'OK'})
        const wrapper = mount(ResendConfirmation, {props: {identifier: 'julian.s'}, global: {plugins: [i18n]}})

        await wrapper.find('button').trigger('click')
        await flushPromises()

        expect(resendVerification).toHaveBeenCalledWith({email: 'julian.s'})
        expect(wrapper.text()).toContain('login.confirmationSent')
        expect(wrapper.find('button').exists()).toBe(false)
    })
})
