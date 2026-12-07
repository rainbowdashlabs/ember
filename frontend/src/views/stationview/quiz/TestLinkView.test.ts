/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {flushPromises, mount} from '@vue/test-utils'
import {describe, expect, it, vi} from 'vitest'
import TestLinkView from './TestLinkView.vue'

const api = vi.hoisted(() => ({
    getTestLink: vi.fn(),
    getTest: vi.fn(),
    renewTestLink: vi.fn(),
    testLinkQrUrl: (testId: number, version: number) => `/qr/${testId}/${version}`,
}))

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))
vi.mock('vue-router', () => ({useRoute: () => ({params: {id: '4'}})}))
vi.mock('@/api', () => ({quiz: api}))
vi.mock('@/components/display/AuthImage.vue', () => ({default: {props: ['src'], template: '<img :src="src" data-testid="test-link-page-qr"/>'}}))
vi.mock('@/components/layout/ViewContent.vue', () => ({default: {props: ['title'], template: '<div><h1>{{ title }}</h1><slot/></div>'}}))

/** The link page shows the QR code and the address of a test and nothing else of it. */
describe('TestLinkView', () => {
    it('shows the QR code and the address under the test name', async () => {
        api.getTestLink.mockResolvedValue({url: 'https://ember.test/q/abc'})
        api.getTest.mockResolvedValue({test: {title: 'Wissenstest', description: 'geheim'}})
        const view = mount(TestLinkView)
        await flushPromises()

        expect(view.find('[data-testid="test-link-page-qr"]').attributes('src')).toBe('/qr/4/0')
        expect(view.find('[data-testid="test-link-page-url"]').text()).toBe('https://ember.test/q/abc')
        expect(view.text()).toContain('Wissenstest')
        expect(view.text()).not.toContain('geheim')
    })

    it('creates a link where the test has none', async () => {
        api.getTestLink.mockResolvedValue({url: null})
        api.getTest.mockResolvedValue({test: {title: 'Wissenstest', description: ''}})
        api.renewTestLink.mockResolvedValue({url: 'https://ember.test/q/new'})
        const view = mount(TestLinkView)
        await flushPromises()

        await view.find('[data-testid="test-link-page-create"]').trigger('click')
        await flushPromises()

        expect(view.find('[data-testid="test-link-page-url"]').text()).toBe('https://ember.test/q/new')
        expect(view.find('[data-testid="test-link-page-qr"]').attributes('src')).toBe('/qr/4/1')
    })
})
