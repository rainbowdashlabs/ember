/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FormAnswerValue} from '@/api/generated/schema'
import {createDraftStore, type StoredDraft} from '@/util/browserDrafts'

/** What a reader filled in of a public form so far. */
interface FormDraftContent {
    answers: Record<number, FormAnswerValue>
    /** The pages visited so far, the page to continue on last. */
    path: string[]
}

/** What a reader filled in of a public form so far, and when. */
export type FormDraft = StoredDraft<FormDraftContent>

/**
 * Half-filled public forms, kept in this browser only.
 *
 * <p>A visitor has no account to keep them under, and a draft on the server would need a visitor token
 * outliving the visit, for answers nobody has decided to send. So they stay on the device, kept for
 * two weeks (long enough to come back after a weekend, short enough that nobody finds answers they have
 * long forgotten giving), ten at most.
 */
const drafts = createDraftStore<FormDraftContent>({
    storageKey: 'form_drafts',
    lifetimeMs: 14 * 24 * 60 * 60 * 1000,
    maxDrafts: 10,
})

/** The half-filled form kept under the given key, or null where there is none. */
export function readFormDraft(key: string): FormDraft | null {
    return drafts.read(key)
}

/** Keeps what was filled in so far under the given key. */
export function saveFormDraft(key: string, draft: FormDraftContent): void {
    drafts.save(key, draft)
}

/** Forgets the half-filled form kept under the given key. */
export function clearFormDraft(key: string): void {
    drafts.clear(key)
}
