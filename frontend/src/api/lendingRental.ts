/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import type {
    AgreementSettingsChange,
    AgreementSettingsView,
    FieldChange,
    InvoicingChange,
    InvoicingView,
    RentalField,
    SettingsChange,
    SettingsView,
} from './generated/schema'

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

/** Where the invoices of the station's loans are booked, with the funds and categories the caller may choose. */
export async function getLendingInvoicing(): Promise<InvoicingView> {
    return (await client.get<InvoicingView>('/lending/invoicing')).data
}

/** Books the invoices of the station's loans on a fund the caller keeps the books of and an income category. */
export async function saveLendingInvoicing(change: InvoicingChange): Promise<InvoicingView> {
    return (await client.put<InvoicingView>('/lending/invoicing', change)).data
}

/** Stops invoicing the station's loans; invoices already issued stay with the finances. */
export async function clearLendingInvoicing(): Promise<InvoicingView> {
    return (await client.delete<InvoicingView>('/lending/invoicing')).data
}

/** Which template the rental agreements of guest loans are drawn from, with the templates to choose from. */
export async function getRentalAgreementSettings(): Promise<AgreementSettingsView> {
    return (await client.get<AgreementSettingsView>('/lending/rental/agreement')).data
}

/** Sets the rental agreement template and whether a guest loan is handed out only once its agreement is signed. */
export async function saveRentalAgreementSettings(change: AgreementSettingsChange): Promise<AgreementSettingsView> {
    return (await client.put<AgreementSettingsView>('/lending/rental/agreement', change)).data
}
