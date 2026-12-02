/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {AccountKind, type AccountRequest, type AccountSetup, type FinanceHolder, type MemberCompletion, type MemberGroup, type UserTag} from '@/api/generated/schema'
import type {RestrictionSelection} from '@/api/types'
import {emptyRestriction, namesSomebody, toRestriction} from '@/components/input/restriction'

/** The people an account's bookkeepers and viewers are picked from. */
export interface AudienceChoices {
    groups: MemberGroup[]
    tags: UserTag[]
    members: MemberCompletion[]
}

/** An account as its dialog edits it. */
export interface AccountDraft {
    /** The holder the account belongs to, or nothing while none is picked. */
    holderId: number | null
    name: string
    kind: AccountKind
    iban: string
    bic: string
    bankName: string
    bookkeepers: RestrictionSelection
    viewers: RestrictionSelection
}

/**
 * The draft a dialog opens with: the account as it is set up, or a new bank account of the only
 * holder there is, naming nobody yet.
 *
 * @param setup   the account to change, or nothing for a new one
 * @param holders the station's holders
 */
export function accountDraft(setup: AccountSetup | null | undefined, holders: readonly FinanceHolder[]): AccountDraft {
    if (!setup) {
        return {
            holderId: holders.length === 1 ? holders[0]?.id ?? null : null,
            name: '',
            kind: AccountKind.BANK,
            iban: '',
            bic: '',
            bankName: '',
            bookkeepers: emptyRestriction(),
            viewers: emptyRestriction(),
        }
    }
    const {account} = setup
    return {
        holderId: account.holderId,
        name: account.name,
        kind: account.kind,
        iban: account.iban ?? '',
        bic: account.bic ?? '',
        bankName: account.bankName ?? '',
        bookkeepers: toRestriction(setup.bookkeepers),
        viewers: toRestriction(setup.viewers),
    }
}

function given(value: string): string | null {
    const trimmed = value.trim()
    return trimmed === '' ? null : trimmed
}

/**
 * What is sent for a draft. The bank details go along only for a bank account, a cash box and a
 * clearing account have none, and an IBAN or BIC is sent without spaces and in upper case, the way
 * it is checked.
 *
 * @param draft the draft as the dialog holds it, with a holder picked
 */
export function accountRequest(draft: AccountDraft & {holderId: number}): AccountRequest {
    const bank = draft.kind === AccountKind.BANK
    return {
        holderId: draft.holderId,
        name: draft.name.trim(),
        kind: draft.kind,
        iban: bank ? given(draft.iban.replace(/\s+/g, '').toUpperCase()) : null,
        bic: bank ? given(draft.bic.replace(/\s+/g, '').toUpperCase()) : null,
        bankName: bank ? given(draft.bankName) : null,
        bookkeepers: draft.bookkeepers,
        viewers: draft.viewers,
    }
}

/**
 * Whether an account names nobody at all, neither to keep its books nor to read it. Nobody reaches
 * such an account, the person setting it up included.
 *
 * @param audiences the account's bookkeepers and viewers
 */
export function namesNobody(audiences: {bookkeepers: RestrictionSelection, viewers: RestrictionSelection}): boolean {
    return !namesSomebody(audiences.bookkeepers) && !namesSomebody(audiences.viewers)
}
