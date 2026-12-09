/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {QuizQuestionType, type GenerationShape} from '@/api/generated/schema'
import GenerationShapeFields from './GenerationShapeFields.vue'
import ToggleInput from '@/components/input/toggle/ToggleInput.vue'

const i18n = createI18n({legacy: false, locale: 'de-DE', messages: {'de-DE': {}, en: {}}, missingWarn: false, fallbackWarn: false})

function fields(type: QuizQuestionType, shape: GenerationShape) {
    return mount(GenerationShapeFields, {props: {type, modelValue: shape}, global: {plugins: [i18n]}})
}

describe('GenerationShapeFields', () => {
    it('hides the wrong words of a gap text while they are switched off and shows them once switched on', async () => {
        const view = fields(QuizQuestionType.FILL_IN_THE_BLANK, {sentences: {min: 1, max: 5}, gaps: {min: 1, max: 2}, wrongWords: false, wrong: {min: 2, max: 4}})
        expect(view.find('[data-testid="shape-wrong"]').exists()).toBe(false)

        view.findComponent(ToggleInput).vm.$emit('update:modelValue', true)
        const changed = view.emitted('update:modelValue')?.at(-1)?.[0] as GenerationShape
        expect(changed.wrongWords).toBe(true)
        await view.setProps({modelValue: changed})
        expect(view.find('[data-testid="shape-wrong"]').exists()).toBe(true)
    })

    it('shows a hint while a range is turned round and nothing for true or false', () => {
        expect(fields(QuizQuestionType.ORDERING, {steps: {min: 5, max: 3}}).find('[data-testid="generation-shape-unfit"]').exists()).toBe(true)
        expect(fields(QuizQuestionType.TRUE_FALSE, {}).find('[data-testid="generation-shape"]').exists()).toBe(false)
    })
})
