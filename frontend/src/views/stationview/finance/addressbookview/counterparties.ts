/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {Counterparty, FinanceCounterpartyRequest} from '@/api/generated/schema'
import {formatIban} from '@/components/finance/accounts'
import {compactIban} from '@/components/finance/iban'
import {ColumnTypes, type TableColumn} from '@/components/table/tableColumn'
import type {Translate} from '@/util/failure'

/**
 * The columns of the address book: the name, the IBAN in blocks of four, the e-mail address, and
 * whether the entry is archived.
 *
 * @param t translates the labels
 */
export function counterpartyColumns(t: Translate): TableColumn<Counterparty>[] {
    return [
        {key: 'name', label: t('finance.counterparty.name'), type: ColumnTypes.TEXT, value: entry => entry.name, pinned: true},
        {key: 'iban', label: t('finance.account.iban'), type: ColumnTypes.TEXT, value: entry => entry.iban ? formatIban(entry.iban) : ''},
        {key: 'email', label: t('finance.counterparty.email'), type: ColumnTypes.TEXT, value: entry => entry.email ?? ''},
        {
            key: 'archived',
            label: t('finance.account.archived'),
            type: ColumnTypes.BOOLEAN,
            value: entry => entry.archived,
            booleanLabels: {yes: t('finance.account.archived'), no: t('finance.account.inUse')},
        },
    ]
}

/** An entry of the address book as its dialog edits it, every field as text. */
export interface CounterpartyDraft {
    name: string
    iban: string
    bic: string
    address: string
    email: string
    note: string
}

/**
 * The draft a dialog opens with: the entry as it is, or empty fields for a new one.
 *
 * @param entry the entry to change, or nothing
 */
export function counterpartyDraft(entry: Counterparty | null): CounterpartyDraft {
    return {
        name: entry?.name ?? '',
        iban: entry?.iban ? formatIban(entry.iban) : '',
        bic: entry?.bic ?? '',
        address: entry?.address ?? '',
        email: entry?.email ?? '',
        note: entry?.note ?? '',
    }
}

function given(value: string): string | null {
    const trimmed = value.trim()
    return trimmed === '' ? null : trimmed
}

/**
 * What is sent for a draft: every field trimmed, one left empty as not given, the IBAN and the BIC
 * compact.
 *
 * @param draft the draft as the dialog holds it
 */
export function counterpartyRequest(draft: CounterpartyDraft): FinanceCounterpartyRequest {
    return {
        name: draft.name.trim(),
        iban: given(compactIban(draft.iban)),
        bic: given(compactIban(draft.bic)),
        address: given(draft.address),
        email: given(draft.email),
        note: given(draft.note),
    }
}
