/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {quiz} from '@/api'
import * as publicQuizLink from '@/api/publicQuizLink'
import type {PracticalNote, QuizAttemptDetail, QuizQuestionRead} from '@/api/generated/schema'

/** A test sheet as the take page writes it, wherever it came from. */
export interface TakeSheet {
    detail: Pick<QuizAttemptDetail, 'attempt' | 'questions' | 'answers' | 'orders'>
    title: string
    timeLimit: number | null
    questions: Map<number, QuizQuestionRead>
    /** The practical part's note where it came along; undefined where the page reads it by the test. */
    practicalNote?: PracticalNote | null
}

/**
 * Where the take page gets its sheet from and sends its answers to: the reader's own session, or a device that
 * picked a name on a test link. Picture addresses are plain image addresses for a link, and left to the
 * authenticated loader in a session.
 */
export interface TakeSource {
    load(): Promise<TakeSheet>
    saveAnswer(attemptId: number, questionId: number, answer: string): Promise<unknown>
    submit(attemptId: number): Promise<unknown>
    countBackground(attemptId: number): Promise<unknown>
    imageSrcOf?: (questionId: number, size: number) => string
    pictureSrcOf?: (pictureKey: string) => string
}

/** The attempt at a test of the reader, or of a member in their care where one is named, started on first opening. */
export function sessionSource(testId: number, memberId: number | null = null): TakeSource {
    return {
        async load() {
            const existing = await quiz.getMyAttempt(testId, memberId).catch(() => null)
            const detail = existing && quiz.hasAttempt(existing) ? existing : await quiz.startAttempt(testId, memberId)
            const test = (await quiz.getTest(testId)).test
            const questions = new Map<number, QuizQuestionRead>()
            await Promise.all([...new Set(detail.questions.map(q => q.questionId))].map(async id => {
                try {
                    questions.set(id, await quiz.getQuestion(id))
                } catch {
                    void 0
                }
            }))
            return {detail, title: test.title, timeLimit: test.timeLimit ?? null, questions}
        },
        saveAnswer: (attemptId, questionId, answer) => quiz.saveAnswer(attemptId, questionId, answer),
        submit: attemptId => quiz.submitAttempt(attemptId),
        countBackground: attemptId => quiz.countAttemptBackground(attemptId),
    }
}

/** The attempt a device writes after picking a name on a test link, reached by the device's own token. */
export function linkSource(attemptToken: string): TakeSource {
    return {
        async load() {
            const sheet = await publicQuizLink.getLinkAttempt(attemptToken)
            const questions = new Map<number, QuizQuestionRead>()
            sheet.questionDetails.forEach(question => questions.set(question.id, question))
            return {
                detail: {attempt: sheet.attempt, questions: sheet.questions, answers: sheet.answers, orders: sheet.orders},
                title: sheet.title,
                timeLimit: sheet.timeLimit ?? null,
                questions,
                practicalNote: sheet.practicalNote ?? null,
            }
        },
        saveAnswer: (_attemptId, questionId, answer) => publicQuizLink.saveLinkAnswer(attemptToken, questionId, answer),
        submit: () => publicQuizLink.submitLinkAttempt(attemptToken),
        countBackground: () => publicQuizLink.countLinkBackground(attemptToken),
        imageSrcOf: (questionId, size) => publicQuizLink.linkQuestionImageUrl(attemptToken, questionId, size),
        pictureSrcOf: pictureKey => publicQuizLink.linkPictureUrl(attemptToken, pictureKey),
    }
}
