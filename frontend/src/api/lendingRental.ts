/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {FieldChange, RentalField, SettingsChange, SettingsView} from './generated/schema'

/** How the station rents gear out to the public, and whether it can open the rental now. */
export async function getRentalSettings(): Promise<SettingsView> {
    return (await client.get<SettingsView>('/lending/rental/settings')).data
}

/** Writes every setting of the public rental at once; what is left out takes its default. */
export async function saveRentalSettings(change: SettingsChange): Promise<SettingsView> {
    return (await client.put<SettingsView>('/lending/rental/settings', change)).data
}

/** The questions the station asks every guest, in their order. */
export async function listRentalFields(): Promise<RentalField[]> {
    return (await client.get<RentalField[]>('/lending/rental/fields')).data
}

export async function createRentalField(change: FieldChange): Promise<RentalField> {
    return (await client.post<RentalField>('/lending/rental/fields', change)).data
}

export async function updateRentalField(fieldId: number, change: FieldChange): Promise<void> {
    await client.put(`/lending/rental/fields/${fieldId}`, change)
}

export async function deleteRentalField(fieldId: number): Promise<void> {
    await client.delete(`/lending/rental/fields/${fieldId}`)
}

/** Puts the questions in the order given. */
export async function orderRentalFields(fieldIds: number[]): Promise<void> {
    await client.put('/lending/rental/fields/order', {fieldIds})
}
