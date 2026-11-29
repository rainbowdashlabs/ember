/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import {createI18n} from 'vue-i18n'
import ReplacementAction from './ReplacementAction.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', missingWarn: false, fallbackWarn: false, messages: {'de-DE': {}, en: {}}})

function action(props: {stage: 'PLANNED' | 'ORDERED' | null, offered: boolean, onMovement?: boolean}) {
    return mount(ReplacementAction, {props, global: {plugins: [i18n]}})
}

/** What a lost or damaged piece shows about its replacement. */
describe('ReplacementAction', () => {
    it('shows how far the order replacing a piece has come instead of offering another', () => {
        expect(action({stage: 'PLANNED', offered: true}).find('[data-testid="replacement-stage"]').text())
            .toBe('procurement.replacementPlanned')
        expect(action({stage: 'ORDERED', offered: true}).find('[data-testid="replacement-stage"]').text())
            .toBe('procurement.replacementOrdered')
        expect(action({stage: 'ORDERED', offered: true}).find('[data-testid="replacement-procure"]').exists()).toBe(false)
    })

    it('offers an order only where one may be placed and no movement brings the replacement already', async () => {
        const offered = action({stage: null, offered: true})
        await offered.find('[data-testid="replacement-procure"]').trigger('click')
        expect(offered.emitted('procure')).toHaveLength(1)

        expect(action({stage: null, offered: false}).find('[data-testid="replacement-procure"]').exists()).toBe(false)
        const moving = action({stage: null, offered: true, onMovement: true})
        expect(moving.find('[data-testid="replacement-procure"]').exists()).toBe(false)
        expect(moving.text()).toBe('procurement.replacementOnMovement')
    })
})
