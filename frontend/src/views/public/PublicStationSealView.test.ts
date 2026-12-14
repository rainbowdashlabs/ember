/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, mount} from '@vue/test-utils'
import {ref} from 'vue'
import {createI18n} from 'vue-i18n'
import {afterEach, describe, expect, it, vi} from 'vitest'
import PublicStationSealView from './PublicStationSealView.vue'

enableAutoUnmount(afterEach)

const station = ref<{name: string, stationUid: string, hasLogo: boolean, sealAuthorities: unknown[]} | null>(null)

vi.mock('@/composables/usePublicStationAddress', () => ({
    usePublicStationAddress: () => ({station}),
}))

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function page() {
    return mount(PublicStationSealView, {
        global: {plugins: [i18n], stubs: {ViewContent: {template: '<div><slot/></div>'}, NuxtLink: true}},
    })
}

describe('PublicStationSealView', () => {
    it('shows the fingerprint of each signing authority of an organisation that seals', () => {
        station.value = {
            name: 'FF Nord', stationUid: 'uid-1', hasLogo: false,
            sealAuthorities: [{serialNumber: 'ab12', subject: 'CN=Nord', sha256Fingerprint: 'AA:BB', validFrom: '', validUntil: '', active: true}],
        }

        const wrapper = page()

        expect(wrapper.find('[data-testid="public-station-seal"]').exists()).toBe(true)
        expect(wrapper.find('a[href="/api/v1/public/signing/ca/ab12.crt"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="public-station-seal-none"]').exists()).toBe(false)
    })

    it('shows that nothing is sealed where the organisation seals nothing', () => {
        station.value = {name: 'FF Nord', stationUid: 'uid-1', hasLogo: false, sealAuthorities: []}

        const wrapper = page()

        expect(wrapper.find('[data-testid="public-station-seal-none"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="public-station-seal"]').exists()).toBe(false)
    })
})
