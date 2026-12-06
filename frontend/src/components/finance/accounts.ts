/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {formatIban} from './iban'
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
 * The name of a fund as it is shown beside its account: "account · fund", or the account's name alone for the fund that
 * carries it, such as an account's first fund, so no name is shown twice.
 *
 * @param accountName the account's name
 * @param fundName    the fund's name
 */
export function fundLabel(accountName: string, fundName: string): string {
    return accountName.trim().toLowerCase() === fundName.trim().toLowerCase() ? accountName : `${accountName} · ${fundName}`
}

/** The IBAN of a bank account in blocks of four, or nothing for a cash box, a clearing account or a bank account without one. */
export function shownIban(account: Pick<FinanceAccount, 'kind' | 'iban'>): string {
    if (account.kind !== AccountKind.BANK || !account.iban) return ''
    return formatIban(account.iban)
}
