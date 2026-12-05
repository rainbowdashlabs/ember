/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {MemberBankDetails, MemberCompletion} from '@/api/generated/schema'
import {formatIban} from '@/components/finance/accounts'
import {ColumnTypes, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/** A member of the station with the bank details stored for them, if any. */
export interface MemberBankRow {
    member: MemberCompletion
    bank: MemberBankDetails | null
}

/**
 * Every member with their bank details, in the order the members came in.
 *
 * @param members the station's members
 * @param banks   the bank details stored at the station
 */
export function memberBankRows(members: readonly MemberCompletion[], banks: readonly MemberBankDetails[]): MemberBankRow[] {
    return members.map(member => ({member, bank: banks.find(bank => bank.memberId === member.id) ?? null}))
}

/**
 * The columns of the members' bank details: the member, the account holder, and the IBAN in blocks of
 * four or that none is stored.
 *
 * @param t translates the labels
 */
export function memberBankColumns(t: Translate): TableColumn<MemberBankRow>[] {
    const none = t('finance.memberBanks.none')
    return [
        {key: 'member', label: t('finance.memberBanks.member'), type: ColumnTypes.TEXT, value: row => row.member.name, pinned: true},
        {key: 'holder', label: t('finance.ownBank.accountHolder'), type: ColumnTypes.TEXT, value: row => row.bank?.accountHolder ?? ''},
        {key: 'iban', label: t('finance.account.iban'), type: ColumnTypes.TEXT, value: row => row.bank ? formatIban(row.bank.iban) : none},
    ]
}
