/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {PublicQuizCatalog, PublicQuizQuestion} from './generated/schema'

export async function listPublicCatalogs(stationUid: string): Promise<PublicQuizCatalog[]> {
    const res = await client.get<PublicQuizCatalog[]>(`/public/quiz/${stationUid}/catalogs`)
    return res.data
}

export async function getRandomPublicQuestion(stationUid: string, catalogIds: number[]): Promise<PublicQuizQuestion> {
    const params = {catalogs: catalogIds.join(','), _t: Date.now()}
    const res = await client.get<PublicQuizQuestion>(`/public/quiz/${stationUid}/random`, {params})
    return res.data
}

/**
 * The address of the main picture of a question in a public catalog, for an `<img>` on a public page.
 *
 * @param size the width variant to ask for, the original when left out
 */
export function publicQuestionImageUrl(stationUid: string, questionId: number, size?: number): string {
    const base = `${client.defaults.baseURL}/public/quiz/${encodeURIComponent(stationUid)}/questions/${questionId}/image`
    return size ? `${base}?size=${size}` : base
}

/**
 * The address of a further picture of a question in a public catalog, named by its picture key.
 *
 * @param size the width variant to ask for, the original when left out
 */
export function publicQuestionPictureUrl(stationUid: string, pictureKey: string, size?: number): string {
    const base = `${client.defaults.baseURL}/public/quiz/${encodeURIComponent(stationUid)}/pictures/${encodeURIComponent(pictureKey)}`
    return size ? `${base}?size=${size}` : base
}
