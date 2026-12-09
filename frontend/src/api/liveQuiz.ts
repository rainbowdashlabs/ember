/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {LiveQuizHostView, LiveQuizStartRequest} from './generated/schema'

/** Starts a live quiz from a catalog of the station. */
export async function startLiveQuiz(request: LiveQuizStartRequest): Promise<LiveQuizHostView> {
    const res = await client.post<LiveQuizHostView>('/quiz/live', request)
    return res.data
}

/** A running live quiz of the station with who joined. */
export async function getLiveQuiz(id: string): Promise<LiveQuizHostView> {
    const res = await client.get<LiveQuizHostView>(`/quiz/live/${encodeURIComponent(id)}`)
    return res.data
}

/** Ends a running live quiz; its code leads nowhere from then on. */
export async function endLiveQuiz(id: string): Promise<void> {
    await client.delete(`/quiz/live/${encodeURIComponent(id)}`)
}

/** The QR code phones join a live quiz with, for an image loaded with the session. */
export function liveQuizQrUrl(id: string): string {
    return `/quiz/live/${encodeURIComponent(id)}/qr`
}
