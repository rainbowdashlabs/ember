/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {BatchProblem, BatchValue, ProfileBatchResponse} from './generated/schema'

/** The most members one request carries, well below what the server takes, so none of them runs long. */
const MEMBERS_PER_REQUEST = 100

/** One answer to store, with the answer it replaces as the writer saw it. Both are JSON documents. */
export type ProfileValueChange = Required<BatchValue>

/** Values of whole members, split into requests: a member's values always travel together. */
export function inRequests(values: readonly ProfileValueChange[]): ProfileValueChange[][] {
    const byMember = new Map<number, ProfileValueChange[]>()
    for (const value of values) byMember.set(value.memberId, [...byMember.get(value.memberId) ?? [], value])
    const members = [...byMember.values()]
    return Array.from({length: Math.ceil(members.length / MEMBERS_PER_REQUEST)}, (_, index) =>
        members.slice(index * MEMBERS_PER_REQUEST, (index + 1) * MEMBERS_PER_REQUEST).flat())
}

/** Stores the values and returns those that were not stored, each with the reason. */
export async function storeProfileValues(values: readonly ProfileValueChange[]): Promise<BatchProblem[]> {
    const response = await client.put<ProfileBatchResponse>('/member-profiles', {values})
    return response.data.problems
}
