/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import {createI18n} from 'vue-i18n'
import {TrainingOutcome} from '@/api/generated/schema'
import TrainingBoxTrack from './TrainingBoxTrack.vue'

const i18n = createI18n({
    legacy: false,
    locale: 'de-DE',
    messages: {'de-DE': {quiz: {training: {boxTitle: 'Fach {box} von 5', waitNow: 'Sofort wieder', waitDays: 'In {days} Tagen wieder'}}}, en: {}},
})

function track(boxBefore: number, boxAfter: number, waitDays: number) {
    return mount(TrainingBoxTrack, {
        props: {verdict: {outcome: TrainingOutcome.RIGHT, share: 1, boxBefore, boxAfter, waitDays}},
        global: {plugins: [i18n]},
    })
}

describe('TrainingBoxTrack', () => {
    it('fills the box the question landed in and shows when it comes back', () => {
        const view = track(1, 2, 3)

        const boxes = view.findAll('[aria-hidden="true"] > span')
        expect(boxes).toHaveLength(5)
        expect(boxes.map(box => box.classes().includes('bg-primary'))).toEqual([false, true, false, false, false])
        expect(view.get('[data-testid="training-wait"]').text()).toBe('In 3 Tagen wieder')
    })

    it('brings a question of the first box back right away', () => {
        expect(track(3, 1, 0).get('[data-testid="training-wait"]').text()).toBe('Sofort wieder')
    })
})
