/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    AccountAccess,
    AccountKind,
    RestrictionMode,
    TagVisibility,
    type AccountSetup,
    type FinanceAccount,
    type FinanceHolder,
    type MemberGroup,
    type ReadableAccount,
    type RestrictionAudience,
    type UserTag,
} from '@/api/generated/schema'

const STATION = '00000000-0000-0000-0000-000000000000'
const CREATED = '2026-01-15T10:00:00Z'

/** An audience as the samples name it: nobody unless the parts given say otherwise. */
function audience(parts: Partial<RestrictionAudience> = {}): RestrictionAudience {
    return {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: RestrictionMode.OR, ...parts}
}

/** The support association, with the tax details its donation receipts need, and the youth group with only its name and address. */
export const SAMPLE_HOLDERS: readonly FinanceHolder[] = [
    {
        id: 1, stationId: STATION, name: 'Förderverein der Feuerwehr Musterstadt e.V.', address: 'Wachstraße 12\n12345 Musterstadt',
        taxNumber: '12/345/67890', taxOffice: 'Finanzamt Musterstadt', exemptionNoticeDate: '2025-03-14',
        exemptPurposes: 'Förderung des Feuerschutzes', signatory: 'Sabine Hoffmann', vatNote: null,
        createdAt: CREATED,
    },
    {
        id: 2, stationId: STATION, name: 'Jugendfeuerwehr Musterstadt', address: 'Wachstraße 12\n12345 Musterstadt',
        taxNumber: null, taxOffice: null, exemptionNoticeDate: null, exemptPurposes: null, signatory: null, vatNote: null,
        createdAt: CREATED,
    },
]

function account(id: number, holderId: number, name: string, kind: AccountKind, parts: Partial<FinanceAccount> = {}): FinanceAccount {
    return {id, stationId: STATION, holderId, name, kind, iban: null, bic: null, bankName: null, archived: false, createdAt: CREATED, ...parts}
}

const CURRENT = account(1, 1, 'Girokonto Förderverein', AccountKind.BANK, {iban: 'DE89370400440532013000', bic: 'COBADEFFXXX', bankName: 'Sparkasse Musterstadt'})
const CASH_BOX = account(2, 1, 'Kasse Getränke', AccountKind.CASH)
const YOUTH = account(3, 2, 'Konto Jugendfeuerwehr', AccountKind.BANK, {iban: 'DE02120300000000202051', bankName: 'Volksbank Musterstadt'})
const OLD = account(4, 1, 'Sparbuch Fahrzeughalle', AccountKind.BANK, {archived: true, iban: 'DE02500105170137075030'})

/** The accounts a treasurer reaches: two whose books they keep, one they only read and one archived. */
export const SAMPLE_READABLE: readonly ReadableAccount[] = [
    {account: CURRENT, access: AccountAccess.BOOKKEEPER},
    {account: CASH_BOX, access: AccountAccess.BOOKKEEPER},
    {account: YOUTH, access: AccountAccess.VIEWER},
    {account: OLD, access: AccountAccess.VIEWER},
]

/** The group of the board and the tag of the cash auditors the sample audiences name. */
export const SAMPLE_GROUPS: MemberGroup[] = [{id: 1, stationId: STATION, name: 'Vorstand Förderverein', color: null, position: 1, groupSetId: null, userTypes: []}]
export const SAMPLE_TAGS: UserTag[] = [{id: 1, stationId: STATION, name: 'Kassenprüfer', color: null, visibility: TagVisibility.BADGE, position: 1}]

/** The station's accounts as their setup lists them, one of them naming nobody yet. */
export const SAMPLE_SETUPS: readonly AccountSetup[] = [
    {account: CURRENT, bookkeepers: audience({groupIds: [1]}), viewers: audience({tagIds: [1]})},
    {account: CASH_BOX, bookkeepers: audience({groupIds: [1]}), viewers: audience()},
    {account: YOUTH, bookkeepers: audience(), viewers: audience()},
    {account: OLD, bookkeepers: audience(), viewers: audience({tagIds: [1]})},
]
