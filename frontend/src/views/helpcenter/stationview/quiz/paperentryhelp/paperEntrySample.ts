/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {EntryQuestion, PaperEntry} from '@/api/generated/schema'

type Translate = (key: string) => string

/** A blank sheet of a short test, as the entry page shows it, with its texts in the reader's language. */
export function sampleSheet(t: Translate, attemptId: number | null): PaperEntry {
    return {
        code: 'K7Q2M4',
        testId: 0,
        testTitle: t('helpCenter.quizPaperEntry.sampleTest'),
        memberId: null,
        memberName: null,
        attemptId,
        voided: false,
        attempts: [],
        questions: sampleQuestions(t),
    }
}

function sampleQuestions(t: Translate): EntryQuestion[] {
    const choice = {
        kind: 'choice' as const,
        options: [
            {text: t('helpCenter.quizPaperEntry.sampleOptionB'), correct: false, index: 1},
            {text: t('helpCenter.quizPaperEntry.sampleOptionA'), correct: true, index: 0},
            {text: t('helpCenter.quizPaperEntry.sampleOptionC'), correct: false, index: 2},
        ],
    }
    const steps = [t('helpCenter.quizPaperEntry.sampleStep2'), t('helpCenter.quizPaperEntry.sampleStep1'), t('helpCenter.quizPaperEntry.sampleStep3')]
    const ordering = {kind: 'ordering' as const, items: steps, order: [1, 0, 2]}
    return [
        {number: 1, questionId: 0, type: 'MULTIPLE_CHOICE', title: t('helpCenter.quizPaperEntry.sampleChoiceTitle'), points: 1, hasImage: false, printed: choice, key: choice},
        {number: 2, questionId: 0, type: 'ORDERING', title: t('helpCenter.quizPaperEntry.sampleOrderingTitle'), points: 3, hasImage: false, printed: ordering, key: ordering},
    ]
}
