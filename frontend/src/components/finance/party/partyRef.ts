/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinancePartyPanel, FinanceRoles} from '@/api/generated/schema'
import {getCounterpartyFinance, getMemberFinance} from '@/api/finance'

/** A member or an address book entry whose finances a panel shows. */
export interface FinancePartyRef {
    kind: 'member' | 'counterparty'
    id: number
}

/** One line of opened bank details: its label, its value, and whether it reads in a fixed-width font. */
export interface BankField {
    label: string
    value: string
    mono: boolean
}

/**
 * The finance panel of a party, as the reader may see it.
 *
 * @param party the member or the address book entry
 */
export function loadPartyFinance(party: FinancePartyRef): Promise<FinancePartyPanel> {
    return party.kind === 'member' ? getMemberFinance(party.id) : getCounterpartyFinance(party.id)
}

/**
 * Where the finance page of a party named on a claim, a booking or a reimbursement is: a member's or an address book
 * entry's, or none where the record names neither.
 *
 * @param memberId       the member, or null
 * @param counterpartyId the address book entry, or null
 */
export function partyFinanceHref(memberId: number | null | undefined, counterpartyId?: number | null): string | null {
    if (memberId !== null && memberId !== undefined) return `/station/finance/members/${memberId}`
    if (counterpartyId !== null && counterpartyId !== undefined) return `/station/finance/address-book/${counterpartyId}`
    return null
}

/**
 * Whether a reader opens the finance page of a member or an address book entry: they keep the books of an account or a
 * fund, or they sort the reimbursements. A reader of accounts only is refused there, so no link leads them to it.
 *
 * @param roles the reader's finance roles, null or missing without any
 */
export function opensPartyFinances(roles: FinanceRoles | null | undefined): boolean {
    return !!roles && (roles.keepsBooks || roles.keepsFundBooks || roles.sortsInbox)
}
