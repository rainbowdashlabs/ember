/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from '@/api/client'
import type {UpdateFields} from '@/api/generated/schema'

/** One CSV column and the member field it is written to. */
export interface ColumnMapping {
    csvColumn: string
    target: string
    mergeOrder: number
    mergeSeparator: string
    valueMap: Record<string, string>
    splitChar: string
    splitIndex: number
}

export type {ContactPreview, MemberPreview, PreviewResult, UpdateFields} from '@/api/generated/schema'

export const SKIP_TARGET = 'skip'

/** The target of the columns an import of values puts the name to match together from. */
export const MATCH_NAME_TARGET = 'matchName'

/** What an import of values may write for the reader: the fields of other members they write, and whether they edit members. */
export async function valueImportFields(): Promise<UpdateFields> {
    const response = await client.get<UpdateFields>('/members/import-update/fields')
    return response.data
}

export function createColumnMapping(csvColumn: string, target: string, mergeOrder: number): ColumnMapping {
    return {csvColumn, target, mergeOrder, mergeSeparator: ' ', valueMap: {}, splitChar: '', splitIndex: 0}
}
