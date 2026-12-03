/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PaperSheetSummary} from '@/api/generated/schema'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/** Where a printed sheet stands: still to be entered, entered as an attempt, or voided. */
export const SheetStates = {
    OPEN: 'open',
    ENTERED: 'entered',
    VOIDED: 'voided',
} as const

export type SheetState = (typeof SheetStates)[keyof typeof SheetStates]

/** The words each state reads as, in the order they sort in: what still needs doing first. */
const STATE_LABEL_KEYS: Readonly<Record<SheetState, string>> = {
    [SheetStates.OPEN]: 'quiz.paperSheets.stateOpen',
    [SheetStates.ENTERED]: 'quiz.paperSheets.stateEntered',
    [SheetStates.VOIDED]: 'quiz.paperSheets.stateVoided',
}

/** The state of a sheet. A voided sheet was never entered, since an entered one cannot be voided. */
export function stateOf(sheet: PaperSheetSummary): SheetState {
    if (sheet.voided) return SheetStates.VOIDED
    if (sheet.attemptId !== null) return SheetStates.ENTERED
    return SheetStates.OPEN
}

/** The label of a state. */
export function stateLabel(state: SheetState, t: Translate): string {
    return t(STATE_LABEL_KEYS[state])
}

/**
 * The columns of the sheet list: the code, who it was printed for (a blank sheet reads as such),
 * when it was printed and where it stands.
 */
export function paperSheetColumns(t: Translate, nameOf: (memberId: number) => string): TableColumn<PaperSheetSummary>[] {
    return [
        {key: 'code', label: t('quiz.paperSheets.code'), type: ColumnTypes.TEXT, value: sheet => sheet.code, pinned: true},
        {
            key: 'person', label: t('quiz.paperSheets.person'), type: ColumnTypes.TEXT,
            value: sheet => sheet.memberId === null ? t('quiz.paperSheets.blank') : nameOf(sheet.memberId),
        },
        {key: 'printedAt', label: t('quiz.paperSheets.printedAt'), type: ColumnTypes.DATE_TIME, value: sheet => sheet.printedAt},
        {
            key: 'state', label: t('quiz.paperSheets.state'), type: ColumnTypes.ENUM, value: stateOf,
            options: enumOptions(Object.values(SheetStates), value => stateLabel(value as SheetState, t)),
        },
    ]
}
