/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {inject, provide, ref, type InjectionKey, type Ref} from 'vue'
import {quiz} from '@/api'
import {pictureKeys, readImageMatch, setPictureKey, unusedPictureKeys} from '../../imagematchconfigeditor/imageMatchConfig'

/** A picture file chosen for a matching question, kept here until the question is saved. */
export type PendingPicture = {file: File; preview: string}

/** What the matching editor reads and changes of the pictures waiting for the save. */
export type MatchPictures = ReturnType<typeof useMatchPictures>

const MATCH_PICTURES: InjectionKey<MatchPictures> = Symbol('matchPictures')

/**
 * Holds the files chosen for the pictures of a matching question until the question is saved.
 *
 * <p>A further picture belongs to a question and is stored under that question's id, so a question that
 * does not exist yet cannot take one. Rather than make the editor save twice, every chosen file waits
 * here, keyed by the picture it is for, and is shown from the file meanwhile. Once the question has been
 * created or updated, {@link uploadPending} stores the files one by one and writes each key into the
 * settings the moment it comes back, so a save that fails halfway keeps the pictures already stored and
 * a second attempt uploads only what is still waiting. {@link deleteUnused} afterwards removes every
 * stored picture of the question its saved settings do not show, which covers a replaced picture as well
 * as one left over by an earlier attempt that failed. Nothing is deleted before the save succeeds, so
 * leaving the editor without saving keeps every picture.
 */
export function useMatchPictures() {
    const pending = ref<Record<string, PendingPicture>>({})

    function revokeAll() {
        Object.values(pending.value).forEach(picture => URL.revokeObjectURL(picture.preview))
    }

    function reset() {
        revokeAll()
        pending.value = {}
    }

    function pick(itemId: string, file: File) {
        drop(itemId)
        pending.value = {...pending.value, [itemId]: {file, preview: URL.createObjectURL(file)}}
    }

    function drop(itemId: string) {
        const picture = pending.value[itemId]
        if (!picture) return
        URL.revokeObjectURL(picture.preview)
        pending.value = Object.fromEntries(Object.entries(pending.value).filter(([id]) => id !== itemId))
    }

    function previewOf(itemId: string): string | null {
        return pending.value[itemId]?.preview ?? null
    }

    /**
     * Stores the waiting files of the pictures the settings still hold, writing each key into the
     * settings as soon as its file is stored.
     *
     * @returns whether any file was stored, and so whether the settings changed
     */
    async function uploadPending(questionId: number, config: Ref<Record<string, unknown>>): Promise<boolean> {
        const waiting = readImageMatch(config.value).items.filter(item => pending.value[item.id])
        for (const item of waiting) {
            const picture = pending.value[item.id]
            if (!picture) continue
            const stored = await quiz.uploadQuestionPicture(questionId, picture.file)
            config.value = {...config.value, ...setPictureKey(readImageMatch(config.value), item.id, stored.key)}
            drop(item.id)
        }
        return waiting.length > 0
    }

    /**
     * Deletes every stored picture of the question its saved settings do not show. A picture that cannot
     * be listed or deleted stays; the save it follows has already succeeded.
     */
    async function deleteUnused(questionId: number, config: Record<string, unknown>) {
        let stored: string[]
        try {
            stored = (await quiz.listQuestionPictures(questionId)).map(picture => picture.key)
        } catch {
            return
        }
        for (const key of unusedPictureKeys(stored, pictureKeys(readImageMatch(config)))) {
            try {
                await quiz.deleteQuestionPicture(key)
            } catch {
                void 0
            }
        }
    }

    return {pending, reset, pick, drop, previewOf, uploadPending, deleteUnused}
}

/** Hands the waiting pictures to the matching editor further down. */
export function provideMatchPictures(pictures: MatchPictures) {
    provide(MATCH_PICTURES, pictures)
}

/** The waiting pictures of the question being edited, or null outside a question section. */
export function injectMatchPictures(): MatchPictures | null {
    return inject(MATCH_PICTURES, null)
}
