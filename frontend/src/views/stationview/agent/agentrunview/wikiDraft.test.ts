/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {describe, expect, it} from 'vitest'
import {draftOf, fileIdOf} from './wikiDraft'

/** A recorded draft reads with its target and sources, and anything missing stays empty. */
describe('wikiDraft', () => {
    it('reads a draft with its target and sources', () => {
        const draft = draftOf({
            title: 'Atemschutz', markdown: '## Alter', folderId: 4, fileId: null,
            sources: [{ref: 'wiki:12', fileId: 12, title: 'Merkblatt', version: 3, excerpt: 'Ab 18.'}],
        })

        expect(draft).toEqual(expect.objectContaining({title: 'Atemschutz', markdown: '## Alter', folderId: 4, fileId: null}))
        expect(draft.sources[0]).toEqual(expect.objectContaining({fileId: 12, excerpt: 'Ab 18.'}))
    })

    it('leaves what is missing empty', () => {
        expect(draftOf(null)).toEqual({title: '', markdown: '', folderId: null, fileId: null, baseVersion: null, sources: []})
        expect(draftOf({fileId: 9, baseVersion: 3}).baseVersion).toBe(3)
        expect(fileIdOf(null)).toBeNull()
        expect(fileIdOf({fileId: 9})).toBe(9)
    })
})
