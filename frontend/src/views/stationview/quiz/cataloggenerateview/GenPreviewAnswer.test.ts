/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {mount} from '@vue/test-utils'
import {describe, expect, it} from 'vitest'
import GenPreviewAnswer from './GenPreviewAnswer.vue'

/** A generated gap question in the bracket form shows the answers read from its text. */
describe('GenPreviewAnswer', () => {
    it('reads the answers out of the brackets when none are listed', () => {
        const wrapper = mount(GenPreviewAnswer, {
            props: {quizQuestionType: 'FILL_IN_THE_BLANK', config: JSON.stringify({text: 'Ein C-Schlauch ist [15 Meter] lang, ein B-Schlauch [20 Meter].'})},
        })

        expect(wrapper.text()).toContain('15 Meter, 20 Meter')
    })

    it('keeps the answers a question lists', () => {
        const wrapper = mount(GenPreviewAnswer, {
            props: {quizQuestionType: 'FILL_IN_THE_BLANK', config: JSON.stringify({text: 'Text ___', answers: ['Wasser']})},
        })

        expect(wrapper.text()).toContain('Wasser')
    })
})
