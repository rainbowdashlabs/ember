/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {LiveQuizJoined, LiveQuizJoinView, LiveQuizParticipantView, LiveQuizPhoneState} from './generated/schema'

function livePath(code: string): string {
    return `/public/live/${encodeURIComponent(code)}`
}

/** A running live quiz opened by its code, with the names that can join. */
export async function getLiveQuizJoin(code: string): Promise<LiveQuizJoinView> {
    const res = await client.get<LiveQuizJoinView>(livePath(code))
    return res.data
}

/** Picks a name and joins; the token handed back is what this device takes part with. */
export async function joinLiveQuiz(code: string, memberId: number): Promise<LiveQuizJoined> {
    const res = await client.post<LiveQuizJoined>(`${livePath(code)}/join`, {memberId})
    return res.data
}

/** Who this device takes part as, which also shows whether its token still counts. */
export async function getLiveQuizParticipant(code: string, token: string): Promise<LiveQuizParticipantView> {
    const res = await client.get<LiveQuizParticipantView>(`${livePath(code)}/participant/${encodeURIComponent(token)}`)
    return res.data
}

function participantPath(code: string, token: string): string {
    return `${livePath(code)}/participant/${encodeURIComponent(token)}`
}

/** Where this device follows a live quiz; the token in the address is all the stream needs. */
export function liveQuizParticipantStream(code: string, token: string): {url: string; headers: Record<string, string>} {
    return {url: `${client.defaults.baseURL}${participantPath(code, token)}/events`, headers: {}}
}

/** Answers the open question from this device, once; the state handed back shows that it was taken. */
export async function answerLiveQuiz(code: string, token: string, questionId: number, answer: string): Promise<LiveQuizPhoneState> {
    const res = await client.post<LiveQuizPhoneState>(`${participantPath(code, token)}/answer`, {questionId, answer})
    return res.data
}

/** The address of the current question's picture for this device, usable as a plain image address. */
export function liveQuestionImageUrl(code: string, token: string, questionId: number, size: number): string {
    return `${client.defaults.baseURL}${participantPath(code, token)}/questions/${questionId}/image?size=${size}`
}

/** The address of a further picture of the current question for this device, usable as a plain image address. */
export function livePictureUrl(code: string, token: string, pictureKey: string): string {
    return `${client.defaults.baseURL}${participantPath(code, token)}/pictures/${encodeURIComponent(pictureKey)}`
}
