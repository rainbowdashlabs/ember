/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {AccountSetup, FinanceHolder, MemberGroup, UserTag} from '@/api/generated/schema'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import {ACCOUNT_KIND_ORDER, shownIban} from '@/components/finance/accounts'
import {audienceWords} from '@/components/input/restriction'

/** What the columns of the account setup read besides the accounts: who the holders, groups and tags are. */
export interface AccountSetupContext {
    /** Translates plain, interpolated and counted texts, which the audience words need all of. */
    t: (key: string, arg?: number | Record<string, unknown>) => string
    holders: readonly FinanceHolder[]
    groups: readonly MemberGroup[]
    tags: readonly UserTag[]
}

/**
 * The columns of the station's accounts as their setup lists them: name, holder, kind, the IBAN of a
 * bank account, who keeps the books, who reads it, and whether it is archived. An audience naming
 * nobody reads as nobody, which is what it means on an account.
 *
 * @param context the translator and the holders, groups and tags to name
 */
export function accountSetupColumns({t, holders, groups, tags}: AccountSetupContext): TableColumn<AccountSetup>[] {
    const nobody = t('finance.setup.accounts.nobody')
    const holderName = (id: number) => holders.find(holder => holder.id === id)?.name ?? `#${id}`
    return [
        {key: 'name', label: t('finance.account.name'), type: ColumnTypes.TEXT, value: row => row.account.name, pinned: true},
        {key: 'holder', label: t('finance.account.holder'), type: ColumnTypes.TEXT, value: row => holderName(row.account.holderId)},
        {
            key: 'kind',
            label: t('finance.account.kind'),
            type: ColumnTypes.ENUM,
            value: row => row.account.kind,
            options: enumOptions(ACCOUNT_KIND_ORDER, kind => t(`finance.kind.${kind}`)),
        },
        {key: 'iban', label: t('finance.account.iban'), type: ColumnTypes.TEXT, value: row => shownIban(row.account), defaultVisible: false},
        {key: 'bookkeepers', label: t('finance.setup.accounts.bookkeepers'), type: ColumnTypes.TEXT, value: row => audienceWords(row.bookkeepers, groups, tags, t) || nobody},
        {key: 'viewers', label: t('finance.setup.accounts.viewers'), type: ColumnTypes.TEXT, value: row => audienceWords(row.viewers, groups, tags, t) || nobody},
        {
            key: 'archived',
            label: t('finance.account.archived'),
            type: ColumnTypes.BOOLEAN,
            value: row => row.account.archived,
            booleanLabels: {yes: t('finance.account.archived'), no: t('finance.account.inUse')},
        },
    ]
}
