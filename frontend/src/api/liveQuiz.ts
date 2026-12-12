/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {LiveQuizHostState, LiveQuizHostView, LiveQuizStartRequest} from './generated/schema'
import {tabStationId} from '@/util/tabPlace'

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

/** Opens the next question of a live quiz, or ends it with the final ranking after the last one. */
export async function goOnLiveQuiz(id: string): Promise<LiveQuizHostState> {
    const res = await client.post<LiveQuizHostState>(`/quiz/live/${encodeURIComponent(id)}/next`)
    return res.data
}

/** Closes the open question of a live quiz before its time is up. */
export async function revealLiveQuiz(id: string): Promise<LiveQuizHostState> {
    const res = await client.post<LiveQuizHostState>(`/quiz/live/${encodeURIComponent(id)}/reveal`)
    return res.data
}

/** Where the projector follows a live quiz, with the station header the stream needs. */
export function liveQuizStream(id: string): {url: string; headers: Record<string, string>} {
    const stationId = tabStationId()
    return {
        url: `${client.defaults.baseURL}/quiz/live/${encodeURIComponent(id)}/events`,
        headers: stationId ? {'X-Station-Id': stationId} : {},
    }
}
