/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {defineComponent, nextTick, ref} from 'vue'
import {mount} from '@vue/test-utils'
import MoneyInput from './MoneyInput.vue'

function field(start: number | null, startInvalid = false) {
    const cents = ref<number | null>(start)
    const invalid = ref(startInvalid)
    const wrapper = mount(defineComponent({
        components: {MoneyInput},
        setup: () => ({cents, invalid}),
        template: '<MoneyInput v-model="cents" v-model:invalid="invalid" data-testid="amount"/>',
    }))
    return {cents, invalid, input: () => wrapper.get('input[data-testid="amount"]')}
}

/**
 * An amount is typed in euros and held in cents: what was typed stays, the cents follow it, and a value set from
 * outside is written into the field.
 *
 * @vitest-environment happy-dom
 */
describe('MoneyInput', () => {
    it('shows the cents it starts with as euros', () => {
        expect((field(123450).input().element as HTMLInputElement).value).toBe('1234,50')
        expect((field(null).input().element as HTMLInputElement).value).toBe('')
    })

    it('holds the cents of what is typed, and nothing for an empty field', async () => {
        const {cents, invalid, input} = field(null)

        await input().setValue('12,5')
        expect(cents.value).toBe(1250)
        expect(invalid.value).toBe(false)
        await input().setValue('')
        expect(cents.value).toBeNull()
        expect(invalid.value).toBe(false)
    })

    it('marks text that is no amount and holds no cents for it', async () => {
        const {cents, invalid, input} = field(500)

        await input().setValue('zwölf')
        expect(cents.value).toBeNull()
        expect(invalid.value).toBe(true)
        expect((input().element as HTMLInputElement).value).toBe('zwölf')
    })

    it('starts as an amount, even where text that was no amount was marked before', () => {
        const {invalid, input} = field(null, true)

        expect(invalid.value).toBe(false)
        expect((input().element as HTMLInputElement).value).toBe('')
    })

    it('writes a value set from outside into the field', async () => {
        const {cents, input} = field(null)

        cents.value = -4000
        await nextTick()
        expect((input().element as HTMLInputElement).value).toBe('-40,00')
    })
})
