/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import ExplanationReview from './ExplanationReview.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

/** The new explanation of a rewrite is shown with its changes, open to correction, and can be left out. */
describe('ExplanationReview', () => {
    it('marks the changed words and hides the text box once the old explanation is kept', async () => {
        const review = mount(ExplanationReview, {
            props: {take: true, explanation: 'Sand brennt nie', current: 'Sand brennt nicht', proposed: 'Sand brennt nie'},
        })

        expect(review.find('[data-kind="removed"]').text()).toContain('nicht')
        expect(review.find('[data-kind="added"]').text()).toContain('nie')
        expect(review.find('textarea').exists()).toBe(true)

        await review.setProps({take: false})
        expect(review.find('textarea').exists()).toBe(false)
    })
})
