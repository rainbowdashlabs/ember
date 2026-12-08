/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** A question source of a section as the test builder edits it. */
export interface SourceDraft {
    key: string
    catalogId: number | null
    categoryIds: number[]
    questionCount: number
    /** The lowest difficulty drawn, none when null. */
    minDifficulty: number | null
    /** The highest difficulty drawn, none when null. */
    maxDifficulty: number | null
}

/** A section of a test as the test builder edits it. */
export interface SectionDraft {
    key: string
    title: string
    description: string
    sources: SourceDraft[]
}
