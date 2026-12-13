/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {describe, expect, it} from 'vitest'
import type {QuizTestDetail} from '@/api/generated/schema'
import TestSectionsList from './TestSectionsList.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function section(id: number, title: string): QuizTestDetail['sections'][number] {
    return {id, title, description: '', sortOrder: id, sources: []} as unknown as QuizTestDetail['sections'][number]
}

describe('TestSectionsList', () => {
    it('shows a section\'s title where it has one and its number alone where it has none', () => {
        const wrapper = mount(TestSectionsList, {
            props: {sections: [section(1, 'Theorie'), section(2, '')], catalogName: () => ''},
            global: {plugins: [i18n]},
        })

        const titles = wrapper.findAll('[data-testid="test-section-title"]')
        expect(titles.map(title => title.text())).toEqual(['Theorie'])
        expect(wrapper.text()).not.toContain('Unbenannt')
        expect(wrapper.text()).toContain('2.')
    })
})
