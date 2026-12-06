/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {mount} from '@vue/test-utils'
import ProgressBar from './ProgressBar.vue'

function bar(props: {value: number, max?: number, size?: 'md' | 'sm'}) {
    return mount(ProgressBar, {props}).get('[role="progressbar"]')
}

/** The bar follows its value against its maximum, clamped, and names its share for screen readers. */
describe('ProgressBar', () => {
    it('fills by the share of the value, clamped to the bar', () => {
        expect(bar({value: 40, max: 200}).attributes('aria-valuenow')).toBe('20')
        expect(bar({value: 300, max: 200}).attributes('aria-valuenow')).toBe('100')
        expect(bar({value: -5}).attributes('aria-valuenow')).toBe('0')
    })

    it('fills a bar with nothing to measure against only where there is a value', () => {
        expect(bar({value: 10, max: 0}).attributes('aria-valuenow')).toBe('100')
        expect(bar({value: 0, max: 0}).attributes('aria-valuenow')).toBe('0')
    })

    it('draws a thin bar on request', () => {
        expect(bar({value: 1, size: 'sm'}).classes()).toContain('h-1.5')
        expect(bar({value: 1}).classes()).toContain('h-3')
    })
})
