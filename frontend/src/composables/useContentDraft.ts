/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {onUnmounted, shallowRef, watch, type Ref} from 'vue'
import {clearDraft, readDraft, saveDraft, type PageDraft} from '@/util/pageDrafts'
import {quietWriter} from '@/util/browserDrafts'

/**
 * Keeps what somebody is writing, so leaving the page by accident does not throw it away.
 *
 * <p>A draft found on opening is offered rather than applied. What the server holds is the truth,
 * and a draft is only worth more than it where the reader says so: applying a week-old one over a
 * page somebody has since corrected would lose more than it saves.
 *
 * @param keyOf    names the thing being edited, or nothing where drafts do not apply
 * @param content  what the editor holds, watched for changes
 * @param readOnly whether this is a preview, which never writes a draft
 */
export function useContentDraft<T>(
    keyOf: () => string | undefined,
    content: Ref<T>,
    readOnly: () => boolean,
) {
    const draft = shallowRef<PageDraft<T> | null>(null)
    let scheduledKey: string | null = null
    const writer = quietWriter(() => {
        if (scheduledKey) saveDraft(scheduledKey, content.value)
    })

    const key = keyOf()
    if (key && !readOnly()) {
        draft.value = readDraft<T>(key)
    }

    /**
     * Writes once the typing stops, so a page is serialised on a pause rather than on a keystroke. The draft
     * goes under the key the change was made for, even when the editor has moved on to another thing since.
     */
    function keep() {
        const current = keyOf()
        if (!current || readOnly()) return
        scheduledKey = current
        writer.schedule()
    }

    /** Forgets the draft, which is what saving the real thing, or discarding the draft, amounts to. */
    function forget() {
        const current = keyOf()
        writer.cancel()
        draft.value = null
        if (current) clearDraft(current)
    }

    /** Puts the draft into the editor, at the reader's word rather than on its own. */
    function restore() {
        const found = draft.value
        if (!found) return
        content.value = found.content
        draft.value = null
    }

    watch(content, keep, {deep: true})

    onUnmounted(() => writer.cancel())

    return {draft, keep, forget, restore}
}
