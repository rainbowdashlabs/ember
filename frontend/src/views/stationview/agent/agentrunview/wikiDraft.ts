/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {QuizSourceRef} from '@/api/generated/schema'
import {sourcesOf} from './agentSteps'

/** A wiki article the agent drafted, as the run records it and the member confirms it. */
export interface WikiDraft {
    title: string
    markdown: string
    /** The folder a new article goes into, or null for the top of the wiki. */
    folderId: number | null
    /** The article it is a new version of, or null for a new one. */
    fileId: number | null
    /** The version of the article the draft was written against, which the confirmation is checked against. */
    baseVersion: number | null
    sources: QuizSourceRef[]
}

type Fields = Record<string, unknown>

function fieldsOf(value: unknown): Fields {
    return typeof value === 'object' && value !== null ? value as Fields : {}
}

function idOf(value: unknown): number | null {
    return typeof value === 'number' ? value : null
}

/** A draft read from what the run recorded, with anything missing left empty. */
export function draftOf(payload: unknown): WikiDraft {
    const fields = fieldsOf(payload)
    return {
        title: typeof fields.title === 'string' ? fields.title : '',
        markdown: typeof fields.markdown === 'string' ? fields.markdown : '',
        folderId: idOf(fields.folderId),
        fileId: idOf(fields.fileId),
        baseVersion: idOf(fields.baseVersion),
        sources: sourcesOf(fields.sources),
    }
}

/** The article a confirmed draft created or changed, or null before it is confirmed. */
export function fileIdOf(result: unknown): number | null {
    return idOf(fieldsOf(result).fileId)
}
