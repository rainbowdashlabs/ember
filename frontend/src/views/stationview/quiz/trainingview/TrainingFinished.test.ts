/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import TrainingFinished from './TrainingFinished.vue'
import TrainingProgressBar from './TrainingProgressBar.vue'
import {TrainingOutcome} from '@/api/generated/schema'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string, values?: Record<string, unknown>) => (values ? `${key} ${JSON.stringify(values)}` : key)})}))

/** The end of a session sums up the answers and the moves between boxes; the progress bar shows the boxes. */
describe('training summary and progress', () => {
    it('counts right, partly and wrong answers and the moves up and down', () => {
        const finished = mount(TrainingFinished, {
            props: {
                verdicts: [
                    {outcome: TrainingOutcome.RIGHT, share: 1, boxBefore: 1, boxAfter: 2, waitDays: 3},
                    {outcome: TrainingOutcome.PARTLY, share: 0.5, boxBefore: 2, boxAfter: 2, waitDays: 3},
                    {outcome: TrainingOutcome.WRONG, share: 0, boxBefore: 3, boxAfter: 1, waitDays: 0},
                ],
            },
        })

        expect(finished.text()).toContain('"right":1,"partly":1,"wrong":1')
        expect(finished.text()).toContain('"up":1,"down":1')
    })

    it('draws the unseen questions and each filled box', () => {
        const bar = mount(TrainingProgressBar, {props: {progress: {catalogId: 1, unseen: 2, boxes: [1, 0, 3, 0, 0], due: 3, levels: [], categories: []}}})

        expect(bar.find('[data-testid="training-progress-unseen"]').exists()).toBe(true)
        expect(bar.find('[data-testid="training-progress-box1"]').exists()).toBe(true)
        expect(bar.find('[data-testid="training-progress-box2"]').exists()).toBe(false)
        expect(bar.text()).toContain('"count":3')
    })
})
