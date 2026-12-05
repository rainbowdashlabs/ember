/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** @vitest-environment happy-dom */
import {afterEach, beforeEach, describe, expect, it, vi} from 'vitest'
import {defineComponent, nextTick, ref} from 'vue'
import {mount} from '@vue/test-utils'
import {useContentDraft} from './useContentDraft'
import {readDraft, saveDraft} from '@/util/pageDrafts'
import {DRAFT_QUIET_MS} from '@/util/browserDrafts'

function mountDraft(key: () => string, content = ref('Server'), readOnly = false) {
    let result: ReturnType<typeof useContentDraft<string>> | undefined
    const wrapper = mount(defineComponent({
        setup() {
            result = useContentDraft(key, content, () => readOnly)
            return () => null
        },
    }))
    if (!result) throw new Error('draft not set up')
    return {wrapper, content, draft: result}
}

describe('useContentDraft', () => {
    beforeEach(() => {
        localStorage.clear()
        localStorage.setItem('storage_consent', 'accepted')
        vi.useFakeTimers()
    })

    afterEach(() => vi.useRealTimers())

    it('offers a draft found on opening and puts it in only when restored', () => {
        saveDraft('page:a', 'Entwurf')
        const {content, draft} = mountDraft(() => 'page:a')

        expect(draft.draft.value?.content).toBe('Entwurf')
        expect(content.value).toBe('Server')

        draft.restore()

        expect(content.value).toBe('Entwurf')
        expect(draft.draft.value).toBeNull()
    })

    it('writes once the typing pauses, under the key the change was made for', async () => {
        const key = ref('page:a')
        const {content} = mountDraft(() => key.value)

        content.value = 'Geändert'
        await nextTick()
        key.value = 'page:b'
        vi.advanceTimersByTime(DRAFT_QUIET_MS)

        expect(readDraft<string>('page:a')?.content).toBe('Geändert')
        expect(readDraft<string>('page:b')).toBeNull()
    })

    it('forgets the draft and a write still waiting', async () => {
        saveDraft('page:a', 'Entwurf')
        const {content, draft} = mountDraft(() => 'page:a')

        content.value = 'Geändert'
        await nextTick()
        draft.forget()
        vi.advanceTimersByTime(DRAFT_QUIET_MS)

        expect(readDraft('page:a')).toBeNull()
    })

    it('writes nothing in a preview', async () => {
        const {content} = mountDraft(() => 'page:a', ref('Server'), true)

        content.value = 'Geändert'
        await nextTick()
        vi.advanceTimersByTime(DRAFT_QUIET_MS)

        expect(readDraft('page:a')).toBeNull()
    })
})
