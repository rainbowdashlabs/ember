/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {uploadFile} from './upload'
import {documentFrom, type DocumentFile} from '@/util/documentFile'
import type {FieldSuggestionView} from './generated/schema'

/**
 * What a member or whoever acts for them sends with a suggested answer.
 *
 * @param value the answer as the profile form sends one, a JSON document
 * @param note  a note for the people deciding
 * @param file  the document handed in with it
 */
export interface SuggestionRequest {
    value: string
    note?: string | null
    file?: File | null
}

/** The open suggestions for one member's answers that the caller reaches. */
export async function listOpenOf(memberId: number): Promise<FieldSuggestionView[]> {
    const res = await client.get<FieldSuggestionView[]>(`/station-members/${memberId}/field-suggestions`)
    return res.data
}

/** Suggests a new answer, replacing the open suggestion for the same answer. */
export async function suggest(memberId: number, fieldId: number, request: SuggestionRequest): Promise<void> {
    await uploadFile(`/station-members/${memberId}/fields/${fieldId}/suggestion`, {
        value: request.value,
        note: request.note?.trim() || null,
        file: request.file ?? null,
    })
}

/** Takes back the open suggestion for one answer. */
export async function withdraw(memberId: number, fieldId: number): Promise<void> {
    await client.delete(`/station-members/${memberId}/fields/${fieldId}/suggestion`)
}

/** The open suggestions the caller may decide. */
export async function listDecidable(): Promise<FieldSuggestionView[]> {
    const res = await client.get<FieldSuggestionView[]>('/field-suggestions')
    return res.data
}

/** Approves a suggestion; the answer takes the suggested value. */
export async function approve(suggestionId: number): Promise<void> {
    await client.post(`/field-suggestions/${suggestionId}/approve`)
}

/** Denies a suggestion, with an optional reason the member is shown. */
export async function deny(suggestionId: number, reason: string | null): Promise<void> {
    await client.post(`/field-suggestions/${suggestionId}/deny`, {reason})
}

/** The document handed in with a suggestion, fetched with the session so it can be handed to the reader. */
export async function downloadDocument(suggestionId: number): Promise<DocumentFile> {
    const res = await client.get(`/field-suggestions/${suggestionId}/file`, {responseType: 'blob'})
    return documentFrom(res, 'Dokument')
}
