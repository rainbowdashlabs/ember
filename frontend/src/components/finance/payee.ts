/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
/** Who a booking or an invoice names: a member, an entry of the address book, or a name typed in. */
export type PayeeKind = 'MEMBER' | 'COUNTERPARTY' | 'TEXT'

/** The payee of a draft, as the payee fields edit it. */
export interface PayeeDraft {
    payeeKind: PayeeKind
    memberId: number | null
    counterpartyId: number | null
    payeeName: string
}

/** The kind of payee a stored record names: a member before an entry of the address book, a typed name otherwise. */
export function payeeKindOf(record: {memberId: number | null, counterpartyId: number | null}): PayeeKind {
    if (record.memberId !== null) return 'MEMBER'
    return record.counterpartyId !== null ? 'COUNTERPARTY' : 'TEXT'
}

/**
 * The payee as it is sent: only the kind chosen, never a member and an entry at once, and a typed name
 * left empty as not given.
 *
 * @param draft the payee as the fields hold it
 */
export function payeeRequest(draft: PayeeDraft): {memberId: number | null, counterpartyId: number | null, counterpartyName: string | null} {
    return {
        memberId: draft.payeeKind === 'MEMBER' ? draft.memberId : null,
        counterpartyId: draft.payeeKind === 'COUNTERPARTY' ? draft.counterpartyId : null,
        counterpartyName: draft.payeeKind === 'TEXT' ? draft.payeeName.trim() || null : null,
    }
}
