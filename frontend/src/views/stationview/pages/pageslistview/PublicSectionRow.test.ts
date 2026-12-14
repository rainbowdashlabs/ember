/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount, mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {afterEach, describe, expect, it} from 'vitest'
import {PublicSection, type PublicSectionResponse} from '@/api/generated/schema'
import PublicSectionRow from './PublicSectionRow.vue'

enableAutoUnmount(afterEach)

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {publicStation: {calendar: 'Kalender'}}, en: {}},
    missingWarn: false,
    fallbackWarn: false,
})

function row(entry: Partial<PublicSectionResponse>, canManage = true) {
    return mount(PublicSectionRow, {
        props: {
            entry: {section: PublicSection.CALENDAR, title: null, sortOrder: 0, shown: true, hideable: true, canSwitch: true, ...entry},
            canManage,
        },
        global: {plugins: [i18n], stubs: {ActionsMenu: {template: '<div class="menu"><slot/></div>'}, FontAwesomeIcon: true}},
    })
}

describe('PublicSectionRow', () => {
    it('shows its own name, or the default where it has none', () => {
        expect(row({title: 'Termine'}).text()).toContain('Termine')
        expect(row({}).text()).toContain('Kalender')
    })

    it('offers the switch only to whoever may switch it and hides the page on it', async () => {
        const wrapper = row({})
        await wrapper.find('[data-testid="public-section-shown-CALENDAR"]').trigger('click')
        expect(wrapper.emitted('set-shown')?.[0]?.[1]).toBe(false)

        expect(row({canSwitch: false}).find('[data-testid="public-section-shown-CALENDAR"]').exists()).toBe(false)
    })

    it('offers renaming to page managers only', () => {
        expect(row({}, true).find('.menu').exists()).toBe(true)
        expect(row({}, false).find('.menu').exists()).toBe(false)
    })
})
