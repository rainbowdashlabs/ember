/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {ReadableAccount} from '@/api/generated/schema'
import {ColumnTypes, enumOptions, type TableColumn} from '@/components/table/tableColumn'
import {ACCOUNT_ACCESS_ORDER, ACCOUNT_KIND_ORDER, shownIban} from '@/components/finance/accounts'
import type {Translate} from '@/util/failure'

/**
 * The columns of the accounts a reader reaches: the account's name, its kind, the IBAN of a bank
 * account, whether it is archived, and whether the reader keeps its books or only reads it.
 *
 * @param t translates the labels
 */
export function accountColumns(t: Translate): TableColumn<ReadableAccount>[] {
    return [
        {key: 'name', label: t('finance.account.name'), type: ColumnTypes.TEXT, value: row => row.account.name, pinned: true},
        {
            key: 'kind',
            label: t('finance.account.kind'),
            type: ColumnTypes.ENUM,
            value: row => row.account.kind,
            options: enumOptions(ACCOUNT_KIND_ORDER, kind => t(`finance.kind.${kind}`)),
        },
        {key: 'iban', label: t('finance.account.iban'), type: ColumnTypes.TEXT, value: row => shownIban(row.account)},
        {
            key: 'archived',
            label: t('finance.account.archived'),
            type: ColumnTypes.BOOLEAN,
            value: row => row.account.archived,
            booleanLabels: {yes: t('finance.account.archived'), no: t('finance.account.inUse')},
        },
        {
            key: 'access',
            label: t('finance.accounts.access'),
            type: ColumnTypes.ENUM,
            value: row => row.access,
            options: enumOptions(ACCOUNT_ACCESS_ORDER, access => t(`finance.access.${access}`)),
        },
    ]
}
