/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import client from './client'
import {createCrudResource} from './crud'
import type {
    AccountRequest,
    AccountSetup,
    FinanceHolder,
    HolderRequest,
    ReadableAccount,
} from './generated/schema'

const holders = createCrudResource<FinanceHolder, HolderRequest>('/finance/holders')

/** The parties the station's money belongs to. */
export const listHolders = holders.list
export const createHolder = holders.create
export const updateHolder = holders.update
/** Removes a holder; the server refuses while accounts still belong to it. */
export const removeHolder = holders.remove

const accountSetups = createCrudResource<AccountSetup, AccountRequest, AccountRequest, AccountSetup, AccountSetup, AccountSetup>(
    '/finance/setup/accounts',
)

/** Every account of the station with who keeps its books and who reads it, for setting them up. */
export const listAccountSetups = accountSetups.list
export const createAccount = accountSetups.create
export const updateAccount = accountSetups.update
/** Removes an account with everything recorded on it. */
export const removeAccount = accountSetups.remove

/** Archives an account, or takes an archived one back into use. */
export async function setAccountArchived(id: number, archived: boolean): Promise<AccountSetup> {
    const res = await client.put<AccountSetup>(`/finance/setup/accounts/${id}/archived`, {archived})
    return res.data
}

/** The accounts the reader keeps the books of or reads, each with which of the two it is. */
export async function listReadableAccounts(): Promise<ReadableAccount[]> {
    const res = await client.get<ReadableAccount[]>('/finance/accounts')
    return res.data
}
