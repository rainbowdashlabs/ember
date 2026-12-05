/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {createDraftStore, type StoredDraft} from '@/util/browserDrafts'

/**
 * How long a draft is worth keeping.
 *
 * <p>Long enough to survive a closed laptop and a weekend, short enough that nobody is offered work
 * they have long since forgotten writing. A draft is a rescue, not a second copy of the page.
 */
export const DRAFT_LIFETIME_MS = 7 * 24 * 60 * 60 * 1000

/** A draft of something being edited, and when it was last written. */
export type PageDraft<T> = StoredDraft<{content: T}>

/**
 * Keeps what somebody is writing, so that leaving the page by accident does not throw it away.
 *
 * <p>Every draft lives under one key, so the disclosure has one key to name rather than many. At most
 * ten are kept, newest first: a browser gives the whole application a few megabytes, and a page of
 * blocks is not small, so an editor left open on twenty pages must not be what fills it.
 *
 * <p>Drafts are not the truth. What the server holds is, which is why one is offered rather than
 * applied: a week-old draft silently replacing the page somebody else has since corrected would
 * lose more than it saves.
 */
const drafts = createDraftStore<{content: unknown}>({
    storageKey: 'page_drafts',
    lifetimeMs: DRAFT_LIFETIME_MS,
    maxDrafts: 10,
})

/**
 * Writes a draft for one thing being edited.
 *
 * @param key     what is being edited, such as a page or a knowledge base file
 * @param content whatever the editor holds, which is stored as it is
 */
export function saveDraft<T>(key: string, content: T): void {
    drafts.save(key, {content})
}

/** The draft for one thing, or null where there is none or it has expired. */
export function readDraft<T>(key: string): PageDraft<T> | null {
    return drafts.read(key) as PageDraft<T> | null
}

/** Forgets one draft, which is what saving or discarding it amounts to. */
export function clearDraft(key: string): void {
    drafts.clear(key)
}
