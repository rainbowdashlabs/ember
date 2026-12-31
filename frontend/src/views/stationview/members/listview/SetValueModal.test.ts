/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {enableAutoUnmount} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {nextTick, ref} from 'vue'
import {afterEach, describe, expect, it, vi} from 'vitest'
import type {ProfileField} from '@/api/generated/schema'
import SetValueModal from './SetValueModal.vue'
import type {MemberListConfig} from './useMemberListConfig'

enableAutoUnmount(afterEach)

const SIZE = {id: 1, name: 'Schuhgröße', fieldType: 'TEXT', config: {}} as unknown as ProfileField
const SWIMS = {id: 2, name: 'Schwimmer', fieldType: 'BOOLEAN', config: {}} as unknown as ProfileField

function inPage<T extends HTMLElement>(testId: string): T {
    return document.querySelector<T>(`[data-testid="${testId}"]`)!
}

async function enter(testId: string, value: string) {
    const box = inPage<HTMLInputElement | HTMLSelectElement>(testId)
    box.value = value
    box.dispatchEvent(new Event(box instanceof HTMLSelectElement ? 'change' : 'input'))
    await nextTick()
    await nextTick()
}

/** The dialog opened over three ticked members, of whom each field reaches as many as given. */
async function openDialog(reachedBy: number | ((field: ProfileField) => number)) {
    const reached = (field: ProfileField) => typeof reachedBy === 'number' ? reachedBy : reachedBy(field)
    const setForTicked = vi.fn()
    const setColumnsVisible = vi.fn()
    const config = {
        editing: {ticked: ref(new Set([7, 8, 9])), tickedWriting: (field: ProfileField) => Array.from({length: reached(field)}), setForTicked},
        writableTabFields: ref([SIZE, SWIMS]),
        table: {setColumnsVisible},
    } as unknown as MemberListConfig
    const wrapper = await mountSuspended(SetValueModal, {props: {config, modelValue: false}})
    await wrapper.setProps({modelValue: true})
    await nextTick()
    return {wrapper, setForTicked, setColumnsVisible}
}

describe('SetValueModal', () => {
    it('fills one value in and shows its column', async () => {
        const {wrapper, setForTicked, setColumnsVisible} = await openDialog(2)
        expect(inPage('value-set-reach').textContent).toContain('2 von 3')

        await enter('value-set-value', '40')
        inPage('value-set-submit').click()

        expect(setForTicked).toHaveBeenCalledWith(SIZE, '40')
        expect(setColumnsVisible).toHaveBeenCalledWith(['1'], true)
        expect(wrapper.emitted('update:modelValue')).toContainEqual([false])
    })

    it('offers yes and no as a choice and forgets what was entered for another field', async () => {
        const {setForTicked} = await openDialog(3)
        await enter('value-set-value', '40')
        await enter('value-set-field', '2')

        const box = inPage<HTMLSelectElement>('value-set-value')
        expect(box.value).toBe('')
        expect([...box.options].map(option => option.value)).toEqual(expect.arrayContaining(['true', 'false']))
        await enter('value-set-value', 'false')
        inPage('value-set-submit').click()

        expect(setForTicked).toHaveBeenCalledWith(SWIMS, 'false')
    })

    it('starts with the first field that is asked of somebody ticked', async () => {
        await openDialog(field => field.id === SWIMS.id ? 1 : 0)

        expect(inPage<HTMLSelectElement>('value-set-field').value).toBe('2')
    })

    it('holds back where the field is asked of nobody ticked', async () => {
        await openDialog(0)

        expect(inPage<HTMLButtonElement>('value-set-submit').disabled).toBe(true)
    })
})
