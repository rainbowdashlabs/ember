/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {getItem, setItem} from '@/api/storage'
import {withoutKey} from '@/util/record'

/** Something half-done, kept with the moment it was last kept. */
export type StoredDraft<T> = T & {savedAt: number}

/** The drafts of one kind kept in this browser, read, kept and forgotten by their key. */
export interface DraftStore<T> {
    /** The draft kept under the given key, or null where there is none or it has expired. */
    read(key: string): StoredDraft<T> | null
    /** Keeps the draft under the given key, as the newest one. */
    save(key: string, draft: T): void
    /** Forgets the draft kept under the given key. */
    clear(key: string): void
}

/** How a kind of draft is stored. */
export interface DraftStoreOptions {
    /** The one storage key all drafts of this kind live under, as declared in the storage disclosure. */
    storageKey: string
    /** How long a draft is kept after it was last kept. */
    lifetimeMs: number
    /** How many drafts of this kind are kept at once, newest first. */
    maxDrafts: number
}

type Stored<T> = Record<string, StoredDraft<T>>

/**
 * Drafts kept in this browser only, all of one kind under a single storage key, so the disclosure
 * lists one key per kind.
 *
 * <p>Everything here is best effort: a browser refusing storage, or a visitor who has not allowed
 * storage for features, leaves the page working as before, just without a way back to the draft.
 * Expired drafts and those beyond the newest few are dropped whenever the store is read.
 */
export function createDraftStore<T extends object>(options: DraftStoreOptions): DraftStore<T> {
    function read(): Stored<T> {
        try {
            const raw = getItem(options.storageKey)
            const parsed = raw ? (JSON.parse(raw) as Stored<T>) : {}
            return parsed && typeof parsed === 'object' ? parsed : {}
        } catch {
            return {}
        }
    }

    function write(store: Stored<T>): void {
        try {
            setItem(options.storageKey, JSON.stringify(store))
        } catch {
            void 0
        }
    }

    function pruned(store: Stored<T>, now: number): Stored<T> {
        return Object.fromEntries(Object.entries(store)
            .filter(([, draft]) => draft && now - draft.savedAt < options.lifetimeMs)
            .sort(([, a], [, b]) => b.savedAt - a.savedAt)
            .slice(0, options.maxDrafts))
    }

    return {
        read(key) {
            return pruned(read(), Date.now())[key] ?? null
        },
        save(key, draft) {
            const now = Date.now()
            const store = pruned(read(), now)
            store[key] = {...draft, savedAt: now}
            write(pruned(store, now))
        },
        clear(key) {
            const store = pruned(read(), Date.now())
            if (!(key in store)) return
            write(withoutKey(store, key))
        },
    }
}

/**
 * How long the typing pauses before a draft is written.
 *
 * <p>An editor changes on every keystroke, and writing to storage on each one would serialise the whole
 * draft hundreds of times a minute. A second of quiet is long enough to be cheap and short enough that a
 * closed tab loses nothing worth having.
 */
export const DRAFT_QUIET_MS = 1000

/** A write that waits for the typing to pause, as {@link quietWriter} returns it. */
export interface QuietWriter {
    /** Runs the write once nothing has asked for it for the quiet period, replacing a write still waiting. */
    schedule(): void
    /** Drops a write still waiting. */
    cancel(): void
    /** Runs a write still waiting right away, for a page that is being left. */
    flush(): void
}

/** Runs a draft write only once the changes pause for {@link DRAFT_QUIET_MS}. */
export function quietWriter(write: () => void): QuietWriter {
    let timer: ReturnType<typeof setTimeout> | null = null
    return {
        schedule() {
            if (timer) clearTimeout(timer)
            timer = setTimeout(() => {
                timer = null
                write()
            }, DRAFT_QUIET_MS)
        },
        cancel() {
            if (timer) clearTimeout(timer)
            timer = null
        },
        flush() {
            if (!timer) return
            clearTimeout(timer)
            timer = null
            write()
        },
    }
}
