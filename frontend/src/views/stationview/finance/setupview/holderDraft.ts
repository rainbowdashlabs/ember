/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceHolder, HolderRequest} from '@/api/generated/schema'

/** A holder as its dialog edits it: every field as text, an empty one meaning it is not given. */
export interface HolderDraft {
    name: string
    address: string
    taxNumber: string
    taxOffice: string
    /** The day of the exemption notice as an ISO date, or empty. */
    exemptionNoticeDate: string
    exemptPurposes: string
    signatory: string
    vatNote: string
}

/**
 * The draft a dialog opens with: the holder's own values, or empty fields for a new one.
 *
 * @param holder the holder to change, or nothing for a new one
 */
export function holderDraft(holder?: FinanceHolder | null): HolderDraft {
    return {
        name: holder?.name ?? '',
        address: holder?.address ?? '',
        taxNumber: holder?.taxNumber ?? '',
        taxOffice: holder?.taxOffice ?? '',
        exemptionNoticeDate: holder?.exemptionNoticeDate ?? '',
        exemptPurposes: holder?.exemptPurposes ?? '',
        signatory: holder?.signatory ?? '',
        vatNote: holder?.vatNote ?? '',
    }
}

function given(value: string): string | null {
    const trimmed = value.trim()
    return trimmed === '' ? null : trimmed
}

/**
 * What is sent for a draft: every field trimmed, and a field left empty sent as not given.
 *
 * @param draft the draft as the dialog holds it
 */
export function holderRequest(draft: HolderDraft): HolderRequest {
    return {
        name: draft.name.trim(),
        address: given(draft.address),
        taxNumber: given(draft.taxNumber),
        taxOffice: given(draft.taxOffice),
        exemptionNoticeDate: given(draft.exemptionNoticeDate),
        exemptPurposes: given(draft.exemptPurposes),
        signatory: given(draft.signatory),
        vatNote: given(draft.vatNote),
    }
}
