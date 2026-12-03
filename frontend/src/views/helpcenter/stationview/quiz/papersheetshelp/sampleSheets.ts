/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {PaperSheetSummary} from '@/api/generated/schema'

/** Four sheets of one test: one printed for a person and entered, one blank and open, one for a person and open, one voided. */
export const SAMPLE_SHEETS: readonly PaperSheetSummary[] = [
    {code: 'K7Q2M4', memberId: 1, printedAt: '2026-03-02T18:00:00Z', attemptId: 2, voided: false},
    {code: 'B3X9T1', memberId: null, printedAt: '2026-03-02T18:00:00Z', attemptId: null, voided: false},
    {code: 'R5N8W2', memberId: 2, printedAt: '2026-03-02T18:00:00Z', attemptId: null, voided: false},
    {code: 'H4D6P7', memberId: null, printedAt: '2026-03-02T18:00:00Z', attemptId: null, voided: true},
]
