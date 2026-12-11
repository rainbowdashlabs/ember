/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import deDE from '@/i18n/de-DE'
import type {DocumentTemplateResponse} from '@/api/generated/schema'
import EditorActions from './EditorActions.vue'

vi.mock('vue-router', () => ({useRouter: () => ({push: vi.fn()})}))

const i18n = () => createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': deDE, en: {}}})

const SAVED = {version: 3, archivedAt: null} as unknown as DocumentTemplateResponse

function actions(locked: boolean) {
    return mount(EditorActions, {
        props: {saved: SAVED, save: async () => undefined, duplicating: false, canSave: true, listRoute: 'document-templates', locked},
        global: {plugins: [i18n()]},
    })
}

/** The actions of the template editor: a locked template only leads back to the list. */
describe('EditorActions', () => {
    it('offers saving, copying and archiving for a template the reader may change', () => {
        const wrapper = actions(false)

        expect(wrapper.find('[data-testid="template-save"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="template-duplicate"]').exists()).toBe(true)
        expect(wrapper.find('[data-testid="template-archive"]').exists()).toBe(true)
    })

    it('offers none of it for a locked template', () => {
        const wrapper = actions(true)

        expect(wrapper.find('[data-testid="template-save"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="template-duplicate"]').exists()).toBe(false)
        expect(wrapper.find('[data-testid="template-archive"]').exists()).toBe(false)
    })
})
