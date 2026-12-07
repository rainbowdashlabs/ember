/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import TestLinkCard from './TestLinkCard.vue'

const api = vi.hoisted(() => ({
    getTestLink: vi.fn(),
    renewTestLink: vi.fn(),
    removeTestLink: vi.fn(),
    testLinkQrUrl: (testId: number, version: number) => `/qr/${testId}/${version}`,
}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/components/display/AuthImage.vue', () => ({default: {props: ['src'], template: '<img :src="src" data-testid="test-link-qr"/>'}}))

/** The link is created at once, while renewing or switching it off asks first. */
describe('TestLinkCard', () => {
    it('creates a link and shows it with its QR code', async () => {
        api.getTestLink.mockResolvedValue({url: null})
        api.renewTestLink.mockResolvedValue({url: 'https://ember.test/q/abc'})
        const view = mount(TestLinkCard, {props: {testId: 4, open: true}})
        await flushPromises()

        await view.find('[data-testid="test-link-create"]').trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="test-link-url"]').text()).toBe('https://ember.test/q/abc')
        expect(view.find('[data-testid="test-link-qr"]').attributes('src')).toBe('/qr/4/1')
    })

    it('asks before switching the link off', async () => {
        api.getTestLink.mockResolvedValue({url: 'https://ember.test/q/abc'})
        api.removeTestLink.mockResolvedValue(undefined)
        const view = mount(TestLinkCard, {props: {testId: 4, open: false}})
        await flushPromises()

        await view.find('[data-testid="test-link-remove"]').trigger('click')
        expect(api.removeTestLink).not.toHaveBeenCalled()
        await view.find('[data-testid="test-link-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(api.removeTestLink).toHaveBeenCalledWith(4)
        expect(view.find('[data-testid="test-link-create"]').exists()).toBe(true)
    })

    it('asks before renewing, then shows the new address and reloads the QR code', async () => {
        api.getTestLink.mockResolvedValue({url: 'https://ember.test/q/old'})
        api.renewTestLink.mockResolvedValue({url: 'https://ember.test/q/new'})
        const view = mount(TestLinkCard, {props: {testId: 4, open: false}})
        await flushPromises()

        expect(view.text()).toContain('quiz.testLink.notOpen')
        await view.find('[data-testid="test-link-renew"]').trigger('click')
        expect(api.renewTestLink).not.toHaveBeenCalled()
        await view.find('[data-testid="test-link-confirm-yes"]').trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="test-link-url"]').text()).toBe('https://ember.test/q/new')
        expect(view.find('[data-testid="test-link-qr"]').attributes('src')).toBe('/qr/4/1')
    })
})
