/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {LetterPage, LetterPageDefault} from '@/api/generated/schema'

/**
 * The page a new letter template of a station or an association starts with: its margins, the space to its
 * header and footer, its text size and its fonts. A font the owner no longer reaches comes back left out of the
 * page and listed beside it.
 */
export interface LetterPageDefaultSource {
    get(): Promise<LetterPageDefault>
    /** Keeps the page; templates already written stay as they are. */
    save(page: LetterPage): Promise<LetterPageDefault>
}

function sourceAt(prefix: string): LetterPageDefaultSource {
    const address = `${prefix}/letter-page-default`
    return {
        async get() {
            const res = await client.get<LetterPageDefault>(address)
            return res.data
        },
        async save(page) {
            const res = await client.put<LetterPageDefault>(address, page)
            return res.data
        },
    }
}

/** The page new templates of the station the session acts for start with. */
export const stationLetterPageDefaultSource: LetterPageDefaultSource = sourceAt('')

/** The page new templates of the association the session acts for start with. */
export const associationLetterPageDefaultSource: LetterPageDefaultSource = sourceAt('/cluster')
