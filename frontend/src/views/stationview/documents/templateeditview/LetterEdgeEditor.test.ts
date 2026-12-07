/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {mountSuspended} from '@nuxt/test-utils/runtime'
import LetterEdgeEditor from './LetterEdgeEditor.vue'
import type {LetterCatalogue} from './letterBlockOptions'

const catalogue: LetterCatalogue = {
    placeholders: [], labels: new Map(), legal: false, choices: {groups: [], tags: []}, fonts: [], parts: [],
}

async function editor(locked: boolean) {
    let editing = false
    const view = await mountSuspended(LetterEdgeEditor, {
        props: {
            modelValue: [],
            editing,
            title: 'Kopfzeile',
            stationUid: 'uid',
            catalogue,
            family: null,
            sizePt: 10,
            locked,
            'onUpdate:editing': (value: boolean) => { editing = value },
        },
    })
    return {view, opened: () => editing}
}

/** A shared variant printed by the letter only shows; an own part opens on a click or a key. */
describe('LetterEdgeEditor', () => {
    it('opens an own part on a click and on Enter', async () => {
        const {view, opened} = await editor(false)
        await view.get('[data-testid="letter-edge-open"]').trigger('keydown', {key: 'Enter'})
        expect(opened()).toBe(true)
    })

    it('keeps a locked part shut, whatever is clicked or pressed', async () => {
        const {view, opened} = await editor(true)
        const locked = view.get('[data-testid="letter-edge-locked"]')
        await locked.trigger('click')
        await locked.trigger('keydown', {key: 'Enter'})
        expect(opened()).toBe(false)
        expect(view.find('[data-testid="letter-edge-open"]').exists()).toBe(false)
        expect(locked.attributes('title')).toContain('Kopf- und Fußzeilen')
    })
})
