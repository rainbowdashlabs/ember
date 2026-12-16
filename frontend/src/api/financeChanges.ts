/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {ChangeSubject, FinanceChange} from './generated/schema'

/** What was changed on an account, by members, by partner stations and by the system, the latest first. */
export async function listAccountActivity(accountId: number, fundId: number | null = null): Promise<FinanceChange[]> {
    const res = await client.get<FinanceChange[]>(`/finance/accounts/${accountId}/activity`, {params: fundId === null ? {} : {fundId}})
    return res.data
}

/** What was changed on one thing, the latest first, as far as the reader may see it. */
export async function listChangeHistory(subject: ChangeSubject, id: number): Promise<FinanceChange[]> {
    const res = await client.get<FinanceChange[]>('/finance/changes', {params: {subject, id}})
    return res.data
}

/** The bookings of an account removed in a financial year, by number, each with its last content. */
export async function listDeletedBookings(accountId: number, year: number, fundId: number | null = null): Promise<FinanceChange[]> {
    const params = fundId === null ? {year} : {year, fundId}
    const res = await client.get<FinanceChange[]>(`/finance/accounts/${accountId}/deleted-bookings`, {params})
    return res.data
}
