/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {beforeEach, describe, expect, it, vi} from 'vitest'
import {reactive} from 'vue'
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import ConsentModal from './ConsentModal.vue'

const state = vi.hoisted(() => ({signedIn: false}))

vi.mock('@/api/sessionCookie', () => ({hasSessionCookie: () => state.signedIn}))
vi.mock('@/util/publicRoute', () => ({isPublicRoute: (path: string) => path === '/login'}))

const current = vi.hoisted(() => ({route: {path: '/login', meta: {}}}))
vi.mock('vue-router', async (original) => ({
    ...await original<typeof import('vue-router')>(),
    useRoute: () => current.route,
}))
const route = reactive({path: '/login', meta: {}})
current.route = route

/**
 * The consent laid over a signed-in page for whoever was never asked. It is mounted once with the app, so what
 * the sign-in form stored meanwhile has to count, or a consent given there is asked for a second time.
 */
const STUBS = {
    Modal: {props: ['modelValue'], template: '<div v-if="modelValue" data-testid="consent-modal"><slot/></div>'},
    ConsentStep: true,
}

describe('ConsentModal', () => {
    beforeEach(() => {
        localStorage.clear()
        state.signedIn = false
        route.path = '/login'
    })

    it('asks whoever is signed in and never answered', async () => {
        const wrapper = await mountSuspended(ConsentModal, {global: {stubs: STUBS}})
        state.signedIn = true
        route.path = '/org/dashboard/overview'
        await flushPromises()

        expect(wrapper.find('[data-testid="consent-modal"]').exists()).toBe(true)
    })

    it('asks nobody who agreed on the sign-in form after the modal was mounted', async () => {
        const wrapper = await mountSuspended(ConsentModal, {global: {stubs: STUBS}})
        localStorage.setItem('storage_consent', 'accepted')
        state.signedIn = true
        route.path = '/org/dashboard/overview'
        await flushPromises()

        expect(wrapper.find('[data-testid="consent-modal"]').exists()).toBe(false)
    })
})
