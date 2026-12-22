/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it, vi} from 'vitest'
import {mount} from '@vue/test-utils'
import TestAccessGrant from './TestAccessGrant.vue'

vi.mock('vue-i18n', () => ({useI18n: () => ({t: (key: string) => key})}))

function grantCard(offersWithoutPractical: boolean) {
    return mount(TestAccessGrant, {
        props: {testId: 3, members: [], offersWithoutPractical},
        global: {
            stubs: {
                MemberSelectInput: {props: ['modelValue'], emits: ['update:modelValue'], template: '<button data-testid="pick" @click="$emit(\'update:modelValue\', \'40\')"/>'},
                DateTimeInput: true,
            },
        },
    })
}

/** A member is let in, without the practical part where it is offered and ticked. */
describe('TestAccessGrant', () => {
    it('lets a member in without the practical part when the box is ticked', async () => {
        const card = grantCard(true)

        await card.get('[data-testid="pick"]').trigger('click')
        await card.get('[data-testid="grant-without-practical"] input').setValue(true)
        await card.get('[data-testid="grant-access"]').trigger('click')

        expect(card.emitted('grant')).toEqual([[40, null, true]])
    })

    it('offers no box and never waives where it is not offered', async () => {
        const card = grantCard(false)

        expect(card.find('[data-testid="grant-without-practical"]').exists()).toBe(false)
        await card.get('[data-testid="pick"]').trigger('click')
        await card.get('[data-testid="grant-access"]').trigger('click')

        expect(card.emitted('grant')).toEqual([[40, null, false]])
    })

    it('offers the make-up writers only while the test is active', async () => {
        const idle = grantCard(false)
        expect(idle.get('[data-testid="make-up-open"]').attributes('disabled')).toBeDefined()
        expect(idle.find('[data-testid="make-up-not-running"]').exists()).toBe(true)

        const running = mount(TestAccessGrant, {props: {testId: 3, members: [], running: true}, global: {stubs: {DateTimeInput: true, MemberSelectInput: true}}})
        expect(running.get('[data-testid="make-up-open"]').attributes('disabled')).toBeUndefined()
        expect(running.find('[data-testid="make-up-not-running"]').exists()).toBe(false)
    })
})
