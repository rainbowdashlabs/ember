/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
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

export type {ContactPreview, MemberPreview, PreviewResult} from '@/api/generated/schema'

export const SKIP_TARGET = 'skip'

export function createColumnMapping(csvColumn: string, target: string, mergeOrder: number): ColumnMapping {
    return {csvColumn, target, mergeOrder, mergeSeparator: ' ', valueMap: {}, splitChar: '', splitIndex: 0}
}
