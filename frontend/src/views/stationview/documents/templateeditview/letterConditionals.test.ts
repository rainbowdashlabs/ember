/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it, vi} from 'vitest'
import {h} from 'vue'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import {LetterPart} from '@/api/generated/schema'
import {letterBlockOptions} from './letterBlockOptions'

const catalogue = {
    placeholders: [],
    labels: new Map([['if(a, "b")', 'wenn mit: A']]),
    legal: false,
    choices: {groups: [], tags: []},
    fonts: [],
    parts: [{part: LetterPart.BODY, maxColumns: 1, kinds: []}],
}

/** The blocks of a letter take a text picked by a condition from a button above every text. */
describe('conditional texts in a letter', () => {
    it('put a new if in as a chip with its label where its dialog saves one', async () => {
        const open = vi.fn()
        const insert = vi.fn()
        const options = letterBlockOptions(catalogue, LetterPart.BODY, {open, label: 'Wenn …'})
        const tools = await mountSuspended({render: () => h(options.markdownTools!, {insert})})

        await tools.get('[data-testid="letter-if-insert"]').trigger('click')
        const [source, put] = open.mock.calls[0]!
        put('if(a, "b")')

        expect(source).toBeNull()
        expect(insert).toHaveBeenCalledWith({type: 'placeholderChip', attrs: {key: 'if(a, "b")', label: 'wenn mit: A'}})
    })

    it('offer no button where conditional texts are not taken', async () => {
        const options = letterBlockOptions(catalogue, LetterPart.BODY)
        const tools = await mountSuspended({render: () => h(options.markdownTools!, {insert: vi.fn()})})

        expect(tools.find('[data-testid="letter-if-insert"]').exists()).toBe(false)
    })
})
