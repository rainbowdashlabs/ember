/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MemberBankDetails, MemberBankRequest} from '@/api/generated/schema'
import {formatIban} from './accounts'
import {compactIban} from './iban'

/** Bank details as their form edits them. */
export interface BankDraft {
    accountHolder: string
    iban: string
    bic: string
}

/**
 * The form that opens: the stored details, or the member's name as the account holder and nothing
 * else.
 *
 * @param stored the stored details, or nothing
 * @param name   the member's name
 */
export function bankDraft(stored: MemberBankDetails | null, name: string): BankDraft {
    return {
        accountHolder: stored?.accountHolder ?? name,
        iban: stored ? formatIban(stored.iban) : '',
        bic: stored?.bic ?? '',
    }
}

/**
 * What is sent for a form: the holder trimmed, the IBAN and the BIC compact, and a BIC left empty as
 * not given.
 *
 * @param draft the form as it was filled
 */
export function bankRequest(draft: BankDraft): MemberBankRequest {
    const bic = compactIban(draft.bic)
    return {accountHolder: draft.accountHolder.trim(), iban: compactIban(draft.iban), bic: bic === '' ? null : bic}
}
