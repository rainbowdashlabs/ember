/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {FinanceSearchHit} from './generated/schema'

/** The invoices, payment references, bookings and donation receipts the reader finds by what they typed. */
export async function searchFinances(q: string): Promise<FinanceSearchHit[]> {
    const res = await client.get<FinanceSearchHit[]>('/finance/search', {params: {q}})
    return res.data
}
