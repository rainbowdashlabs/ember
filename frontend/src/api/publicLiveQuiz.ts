/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {LiveQuizJoined, LiveQuizJoinView, LiveQuizParticipantView} from './generated/schema'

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
