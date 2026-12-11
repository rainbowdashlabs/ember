/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {ShareTarget} from './lending'
import type {BulkTermsChange, LendingAudience, LendingSettingsChange, LendingSettingsView, LendingTerms, TermsChange} from './generated/schema'

/** The terms of members or the public lending gear: price, unit, note and maximum per request, per row of the offer. */
export async function listTerms(audience: LendingAudience): Promise<LendingTerms[]> {
    const res = await client.get<LendingTerms[]>('/lending/terms', {params: {audience}})
    return res.data
}

/**
 * Sets the terms of one inventory, kind or piece. Terms with neither price, note nor maximum remove the row, and
 * the answer is then empty.
 */
export async function setTerms(target: ShareTarget, id: number, audience: LendingAudience, change: TermsChange): Promise<LendingTerms | null> {
    const res = await client.put<LendingTerms | ''>(`/lending/terms/${target}/${id}`, change, {params: {audience}})
    return res.data || null
}

export async function removeTerms(target: ShareTarget, id: number, audience: LendingAudience): Promise<void> {
    await client.delete(`/lending/terms/${target}/${id}`, {params: {audience}})
}

/** Several terms in one call: a field left empty keeps what is stored, and a change marked to remove deletes the row. */
export async function setTermsInBulk(audience: LendingAudience, changes: BulkTermsChange[]): Promise<void> {
    await client.put('/lending/terms/bulk', {changes}, {params: {audience}})
}

/** The station's lending settings: the longest a loan lasts where an offer sets no period of its own. */
export async function getLendingSettings(): Promise<LendingSettingsView> {
    const res = await client.get<LendingSettingsView>('/lending/settings')
    return res.data
}

export async function saveLendingSettings(change: LendingSettingsChange): Promise<LendingSettingsView> {
    const res = await client.put<LendingSettingsView>('/lending/settings', change)
    return res.data
}
