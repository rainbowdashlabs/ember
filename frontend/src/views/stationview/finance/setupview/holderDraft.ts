/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {ExemptionKind, type FinanceHolder, type HolderDraft} from '@/api/generated/schema'

/** A holder as its dialog edits it: every field as text, an empty one meaning it is not given. */
export interface HolderFormDraft {
    name: string
    address: string
    taxNumber: string
    taxOffice: string
    /** What kind of notice the tax privilege rests on, or nothing while there is no notice. */
    exemptionKind: ExemptionKind | null
    /** The day of the exemption notice as an ISO date, or empty. */
    exemptionNoticeDate: string
    /** The first year of the assessment period the notice covers, or nothing. */
    exemptionPeriodFrom: number | null
    /** The last year of that period, or nothing. */
    exemptionPeriodTo: number | null
    exemptPurposes: string
    signatory: string
    vatNote: string
    /** The template members draw their own donation receipts from, or nothing for none yet. */
    receiptTemplateId: number | null
}

/**
 * The draft a dialog opens with: the holder's own values, or empty fields for a new one.
 *
 * @param holder the holder to change, or nothing for a new one
 */
export function holderDraft(holder?: FinanceHolder | null): HolderFormDraft {
    return {
        name: holder?.name ?? '',
        address: holder?.address ?? '',
        taxNumber: holder?.taxNumber ?? '',
        taxOffice: holder?.taxOffice ?? '',
        exemptionKind: holder?.exemptionKind ?? null,
        exemptionNoticeDate: holder?.exemptionNoticeDate ?? '',
        exemptionPeriodFrom: holder?.exemptionPeriodFrom ?? null,
        exemptionPeriodTo: holder?.exemptionPeriodTo ?? null,
        exemptPurposes: holder?.exemptPurposes ?? '',
        signatory: holder?.signatory ?? '',
        vatNote: holder?.vatNote ?? '',
        receiptTemplateId: holder?.receiptTemplateId ?? null,
    }
}

function given(value: string): string | null {
    const trimmed = value.trim()
    return trimmed === '' ? null : trimmed
}

/**
 * What is sent for a draft: every field trimmed, and a field left empty sent as not given. The receipt template is
 * sent only where another one than the holder's was picked; otherwise nothing is sent, which keeps the holder's, so a
 * holder whose template has since been archived can still be saved.
 *
 * @param draft  the draft as the dialog holds it
 * @param holder the holder being changed, or nothing for a new one
 */
export function holderRequest(draft: HolderFormDraft, holder?: FinanceHolder | null): HolderDraft {
    return {
        name: draft.name.trim(),
        address: given(draft.address),
        taxNumber: given(draft.taxNumber),
        taxOffice: given(draft.taxOffice),
        exemptionKind: draft.exemptionKind,
        exemptionNoticeDate: given(draft.exemptionNoticeDate),
        exemptionPeriodFrom: coversPeriod(draft.exemptionKind) ? draft.exemptionPeriodFrom : null,
        exemptionPeriodTo: coversPeriod(draft.exemptionKind) ? draft.exemptionPeriodTo : null,
        exemptPurposes: given(draft.exemptPurposes),
        signatory: given(draft.signatory),
        vatNote: given(draft.vatNote),
        receiptTemplateId: draft.receiptTemplateId === (holder?.receiptTemplateId ?? null) ? null : draft.receiptTemplateId,
    }
}

/**
 * A year as a year input hands it over: a whole number, or nothing where the box is empty or holds no number.
 *
 * @param value what the input holds
 */
export function yearOf(value: number | string | null | undefined): number | null {
    if (value === null || value === undefined || value === '') return null
    const year = Number(value)
    return Number.isInteger(year) ? year : null
}

/**
 * Whether a kind of notice covers an assessment period: a finding under § 60a AO covers none, and nothing chosen yet
 * offers the period as the first kind does.
 *
 * @param kind the kind of notice, or nothing
 */
export function coversPeriod(kind: ExemptionKind | null | undefined): boolean {
    return kind !== ExemptionKind.SEPARATE_FINDING_60A
}

/** How fresh an exemption notice is: it carries donation receipts for its years, and runs out soon half a year before. */
export type ExemptionAge = 'none' | 'current' | 'expiring' | 'expired'

/** How many months a kind of notice carries donation receipts: five years, three for a finding under § 60a AO. */
function monthsOf(kind: ExemptionKind | null | undefined): number {
    return kind === ExemptionKind.SEPARATE_FINDING_60A ? 36 : 60
}

/**
 * How fresh a holder's notice is on a day: it carries donation receipts for five years, three for a finding under
 * § 60a AO, so one in the last half year runs out soon and one past its years carries none.
 *
 * @param noticeDate the day of the notice as an ISO date, or nothing
 * @param kind       the kind of notice, or nothing
 * @param today      the day to judge on as an ISO date
 */
export function exemptionAge(noticeDate: string | null | undefined, kind: ExemptionKind | null | undefined, today: string): ExemptionAge {
    if (!noticeDate) return 'none'
    const months = monthsOf(kind)
    if (today > shifted(noticeDate, months)) return 'expired'
    if (today > shifted(noticeDate, months - 6)) return 'expiring'
    return 'current'
}

/** An ISO date moved on by whole months, the day kept where the month has it and the month's last day otherwise. */
function shifted(isoDate: string, months: number): string {
    const [year = 0, month = 1, day = 1] = isoDate.split('-').map(Number)
    const total = year * 12 + (month - 1) + months
    const targetYear = Math.floor(total / 12)
    const targetMonth = total % 12
    const lastDay = new Date(Date.UTC(targetYear, targetMonth + 1, 0)).getUTCDate()
    const pad = (value: number) => String(value).padStart(2, '0')
    return `${targetYear}-${pad(targetMonth + 1)}-${pad(Math.min(day, lastDay))}`
}
