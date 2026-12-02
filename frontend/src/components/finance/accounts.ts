/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AccountAccess, AccountKind, type FinanceAccount} from '@/api/generated/schema'

/** The kinds of account in the order every list and choice offers them: the bank first, the clearing account last. */
export const ACCOUNT_KIND_ORDER: readonly AccountKind[] = [AccountKind.BANK, AccountKind.CASH, AccountKind.CLEARING]

/** The icon each kind of account is shown with. */
export const ACCOUNT_KIND_ICONS: Readonly<Record<AccountKind, string[]>> = {
    [AccountKind.BANK]: ['fas', 'building-columns'],
    [AccountKind.CASH]: ['fas', 'cash-register'],
    [AccountKind.CLEARING]: ['fas', 'right-left'],
}

/** The ways a reader reaches an account, the stronger first. Nobody is listed with no access at all. */
export const ACCOUNT_ACCESS_ORDER: readonly AccountAccess[] = [AccountAccess.BOOKKEEPER, AccountAccess.VIEWER]

/**
 * An IBAN the way it is printed on a card or a letter: in blocks of four, upper case, with whatever
 * spacing it was typed with dropped first.
 *
 * @param iban the IBAN as stored or typed
 */
export function formatIban(iban: string): string {
    return iban.replace(/\s+/g, '').toUpperCase().replace(/(.{4})(?=.)/g, '$1 ')
}

/** The IBAN of a bank account in blocks of four, or nothing for a cash box, a clearing account or a bank account without one. */
export function shownIban(account: Pick<FinanceAccount, 'kind' | 'iban'>): string {
    if (account.kind !== AccountKind.BANK || !account.iban) return ''
    return formatIban(account.iban)
}
