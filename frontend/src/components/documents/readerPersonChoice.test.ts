/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {computed, nextTick, ref} from 'vue'
import type {ReaderPerson} from '@/composables/useReaderPeople'
import {useReaderPersonChoice} from './readerPersonChoice'

const reader: ReaderPerson = {id: 1, name: 'Anna Weber', own: true}
const ward: ReaderPerson = {id: 2, name: 'Mia Weber', own: false}

/** A screen starts on the reader, or on the preferred person where they are among the reader's people. */
describe('useReaderPersonChoice', () => {
    it('starts on the reader without a preferred person', () => {
        const {selected} = useReaderPersonChoice(computed(() => [reader, ward]))

        expect(selected.value).toBe(1)
    })

    it('switches to the preferred person once the members in the reader\'s care arrive after the reader', async () => {
        const people = ref<ReaderPerson[]>([])
        const {selected} = useReaderPersonChoice(computed(() => people.value), 2)
        people.value = [reader]
        await nextTick()
        expect(selected.value).toBe(1)

        people.value = [reader, ward]
        await nextTick()

        expect(selected.value).toBe(2)
    })

    it('keeps a person picked by hand before the preferred one arrives', async () => {
        const other: ReaderPerson = {id: 3, name: 'Ben Weber', own: false}
        const people = ref<ReaderPerson[]>([reader, other])
        const {selected} = useReaderPersonChoice(computed(() => people.value), 2)
        selected.value = 3

        people.value = [reader, other, ward]
        await nextTick()

        expect(selected.value).toBe(3)
    })

    it('falls back to the reader for a preferred person outside their care', () => {
        const {selected} = useReaderPersonChoice(computed(() => [reader, ward]), 99)

        expect(selected.value).toBe(1)
    })
})
