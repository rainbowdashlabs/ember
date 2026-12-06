/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceHolder, HolderDraft} from '@/api/generated/schema'

/** A holder as its dialog edits it: every field as text, an empty one meaning it is not given. */
export interface HolderFormDraft {
    name: string
    address: string
    taxNumber: string
    taxOffice: string
    /** The day of the exemption notice as an ISO date, or empty. */
    exemptionNoticeDate: string
    exemptPurposes: string
    signatory: string
    vatNote: string
    /** The template members draw their own donation receipts from, or nothing for none yet. */
    receiptTemplateId: number | null
}

/**
 * The draft a dialog opens with: the holder's own values, or empty fields for a new one.
 *
 * @param holder the holder to change, or nothing for a new one
 */
export function holderDraft(holder?: FinanceHolder | null): HolderFormDraft {
    return {
        name: holder?.name ?? '',
        address: holder?.address ?? '',
        taxNumber: holder?.taxNumber ?? '',
        taxOffice: holder?.taxOffice ?? '',
        exemptionNoticeDate: holder?.exemptionNoticeDate ?? '',
        exemptPurposes: holder?.exemptPurposes ?? '',
        signatory: holder?.signatory ?? '',
        vatNote: holder?.vatNote ?? '',
        receiptTemplateId: holder?.receiptTemplateId ?? null,
    }
}

function given(value: string): string | null {
    const trimmed = value.trim()
    return trimmed === '' ? null : trimmed
}

/**
 * What is sent for a draft: every field trimmed, and a field left empty sent as not given. The receipt template is
 * sent only where another one than the holder's was picked; otherwise nothing is sent, which keeps the holder's, so a
 * holder whose template has since been archived can still be saved.
 *
 * @param draft  the draft as the dialog holds it
 * @param holder the holder being changed, or nothing for a new one
 */
export function holderRequest(draft: HolderFormDraft, holder?: FinanceHolder | null): HolderDraft {
    return {
        name: draft.name.trim(),
        address: given(draft.address),
        taxNumber: given(draft.taxNumber),
        taxOffice: given(draft.taxOffice),
        exemptionNoticeDate: given(draft.exemptionNoticeDate),
        exemptPurposes: given(draft.exemptPurposes),
        signatory: given(draft.signatory),
        vatNote: given(draft.vatNote),
        receiptTemplateId: draft.receiptTemplateId === (holder?.receiptTemplateId ?? null) ? null : draft.receiptTemplateId,
    }
}
