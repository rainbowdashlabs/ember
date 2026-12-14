/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {QuizLinkAttempt, QuizLinkClaim, QuizLinkView, QuizTestAttempt} from './generated/schema'

/** A running test opened by its link, with the names it is meant for. */
export async function getQuizLink(token: string): Promise<QuizLinkView> {
    const res = await client.get<QuizLinkView>(`/public/quiz-link/${encodeURIComponent(token)}`)
    return res.data
}

/** Picks a name on a test link; the token handed back is what this device writes the test with. */
export async function claimQuizLink(token: string, memberId: number, takeOver = false): Promise<QuizLinkClaim> {
    const res = await client.post<QuizLinkClaim>(`/public/quiz-link/${encodeURIComponent(token)}/claim`, {memberId, takeOver})
    return res.data
}

function attemptPath(attemptToken: string): string {
    return `/public/quiz-attempt/${encodeURIComponent(attemptToken)}`
}

/** The attempt this device writes by link, with its questions without solutions. */
export async function getLinkAttempt(attemptToken: string): Promise<QuizLinkAttempt> {
    const res = await client.get<QuizLinkAttempt>(attemptPath(attemptToken))
    return res.data
}

export async function saveLinkAnswer(attemptToken: string, questionId: number, answer: string): Promise<void> {
    await client.post(`${attemptPath(attemptToken)}/answer`, {questionId, answer})
}

export async function submitLinkAttempt(attemptToken: string): Promise<QuizTestAttempt> {
    const res = await client.post<QuizTestAttempt>(`${attemptPath(attemptToken)}/submit`)
    return res.data
}

export async function countLinkBackground(attemptToken: string): Promise<void> {
    await client.post(`${attemptPath(attemptToken)}/background`)
}

/** The address of a question's picture for this device, usable as a plain image address. */
export function linkQuestionImageUrl(attemptToken: string, questionId: number, size: number): string {
    return `${client.defaults.baseURL}${attemptPath(attemptToken)}/questions/${questionId}/image?size=${size}`
}

/** The address of a further picture of a question for this device, usable as a plain image address. */
export function linkPictureUrl(attemptToken: string, pictureKey: string): string {
    return `${client.defaults.baseURL}${attemptPath(attemptToken)}/pictures/${encodeURIComponent(pictureKey)}`
}
