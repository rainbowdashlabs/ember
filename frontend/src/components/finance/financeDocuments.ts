/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {FinanceDocumentKind, type FinanceDocumentRecipient} from '@/api/generated/schema'
import type {PayeeDraft} from './payee'

/** The kinds of finance document in the order the page offers them. */
export const FINANCE_DOCUMENT_KINDS: readonly FinanceDocumentKind[] = [
    FinanceDocumentKind.INVOICE, FinanceDocumentKind.DONATION_RECEIPT, FinanceDocumentKind.COLLECTIVE_RECEIPT,
]

/** Whom a document goes to as the dialogs edit it: the payee fields, and an address and e-mail to print and mail. */
export interface RecipientDraft extends PayeeDraft {
    address: string
    email: string
}

/** A recipient with nothing chosen yet: a name to type, no address. */
export function emptyRecipient(): RecipientDraft {
    return {payeeKind: 'MEMBER', memberId: null, counterpartyId: null, payeeName: '', address: '', email: ''}
}

/**
 * The recipient as the server takes it: only the kind chosen, and an address or e-mail left empty as not given, so
 * the member's or the address book's own is taken.
 *
 * @param draft the recipient as the dialog holds it
 */
export function recipientRequest(draft: RecipientDraft): FinanceDocumentRecipient {
    return {
        memberId: draft.payeeKind === 'MEMBER' ? draft.memberId : null,
        counterpartyId: draft.payeeKind === 'COUNTERPARTY' ? draft.counterpartyId : null,
        name: draft.payeeKind === 'TEXT' ? draft.payeeName.trim() || null : null,
        address: draft.address.trim() || null,
        email: draft.email.trim() || null,
    }
}

/**
 * Whether a recipient is chosen: a member, an address book entry or a typed name.
 *
 * @param draft the recipient as the dialog holds it
 */
export function recipientChosen(draft: RecipientDraft): boolean {
    if (draft.payeeKind === 'MEMBER') return draft.memberId !== null
    if (draft.payeeKind === 'COUNTERPARTY') return draft.counterpartyId !== null
    return draft.payeeName.trim() !== ''
}
