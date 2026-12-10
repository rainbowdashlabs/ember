/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {GuestLoanAsk, LendingRequest} from './generated/schema'

/** Lends gear of the station to a guest, approved at once; the guest gets the link to the loan by mail. */
export async function lendToGuest(ask: GuestLoanAsk): Promise<LendingRequest> {
    return (await client.post<LendingRequest>('/lending/guest-loans', ask)).data
}
