/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, describe, expect, it} from 'vitest'
import {enableAutoUnmount, mount} from '@vue/test-utils'
import {defineComponent, h, ref} from 'vue'
import SelectInput from './SelectInput.vue'

enableAutoUnmount(afterEach)

const chosen = ref<number | null>(7)

/** A form holding a numeric id, as the finance dialogs do, with a placeholder that stands for no choice. */
const IdForm = defineComponent({
    setup() {
        return () => h(SelectInput, {
            'modelValue': chosen.value,
            'onUpdate:modelValue': (value: unknown) => { chosen.value = value as number | null },
        }, () => [
            h('option', {value: null}, 'none'),
            h('option', {value: 7}, 'seven'),
            h('option', {value: 12}, 'twelve'),
        ])
    },
})

async function pick(select: HTMLSelectElement, index: number) {
    select.selectedIndex = index
    select.dispatchEvent(new Event('change'))
    await Promise.resolve()
}

describe('SelectInput', () => {
    it('keeps a numeric model a number, and takes the placeholder as no choice', async () => {
        const select = mount(IdForm).get('select').element as HTMLSelectElement

        expect(select.selectedIndex).toBe(1)
        await pick(select, 2)
        expect(chosen.value).toBe(12)
        await pick(select, 0)
        expect(chosen.value).toBeNull()
    })
})
