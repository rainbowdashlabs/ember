/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {flushPromises} from '@vue/test-utils'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {describe, expect, it, vi} from 'vitest'
import ValueImportLink from './ValueImportLink.vue'

const fields = vi.hoisted(() => vi.fn())
vi.mock('../importshared/memberImport', async original => ({
    ...await original<typeof import('../importshared/memberImport')>(),
    valueImportFields: fields,
}))

async function linkFor(answer: () => Promise<unknown>) {
    fields.mockImplementation(answer)
    const wrapper = await mountSuspended(ValueImportLink)
    await flushPromises()
    return wrapper.find('[data-testid="value-import-link"]')
}

describe('ValueImportLink', () => {
    it('leads whoever edits members to the import of values, also where the station asks no field', async () => {
        expect((await linkFor(async () => ({editsMembers: true, fieldIds: []}))).exists()).toBe(true)
    })

    it('leads a caretaker who writes a field there', async () => {
        expect((await linkFor(async () => ({editsMembers: false, fieldIds: [7]}))).exists()).toBe(true)
    })

    it('stays away for somebody with nothing to import, and where the question fails', async () => {
        expect((await linkFor(async () => ({editsMembers: false, fieldIds: []}))).exists()).toBe(false)
        expect((await linkFor(async () => { throw new Error('offline') })).exists()).toBe(false)
    })
})
