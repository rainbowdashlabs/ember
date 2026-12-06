/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {LetterEdgeRequest, LetterEdgeResponse} from '@/api/generated/schema'

/**
 * The shared headers and footers of a station or an association, which their letter templates print in
 * place of rows of their own. A station's list holds its association's variants as well, marked as such;
 * only the association changes those.
 */
export interface LetterEdgeSource {
    /** The variants the owner's templates may print, headers first, each with how many templates print it. */
    list(): Promise<LetterEdgeResponse[]>
    create(request: LetterEdgeRequest): Promise<LetterEdgeResponse>
    /** Changes a variant; every template printing it prints the change from its next document on. */
    update(id: number, request: LetterEdgeRequest): Promise<LetterEdgeResponse>
    /** Deletes a variant no template in use prints. */
    remove(id: number): Promise<void>
}

function sourceAt(prefix: string): LetterEdgeSource {
    const edges = `${prefix}/letter-edges`
    return {
        async list() {
            const res = await client.get<LetterEdgeResponse[]>(edges)
            return res.data
        },
        async create(request) {
            const res = await client.post<LetterEdgeResponse>(edges, request)
            return res.data
        },
        async update(id, request) {
            const res = await client.put<LetterEdgeResponse>(`${edges}/${id}`, request)
            return res.data
        },
        async remove(id) {
            await client.delete(`${edges}/${id}`)
        },
    }
}

/** The headers and footers of the station the session acts for, and those of its association. */
export const stationLetterEdgeSource: LetterEdgeSource = sourceAt('')

/** The headers and footers of the association the session acts for. */
export const associationLetterEdgeSource: LetterEdgeSource = sourceAt('/cluster')
