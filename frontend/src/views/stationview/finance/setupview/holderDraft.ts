/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import type {FinanceHolder, HolderDraft} from '@/api/generated/schema'

/** A holder as its dialog edits it: every field as text, an empty one meaning it is not given. */
export interface HolderFormDraft {
    name: string
    address: string
    taxNumber: string
    taxOffice: string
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
        exemptionNoticeDate: given(draft.exemptionNoticeDate),
        exemptionPeriodFrom: draft.exemptionPeriodFrom,
        exemptionPeriodTo: draft.exemptionPeriodTo,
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

/** How fresh an exemption notice is: it carries donation receipts for five years, and runs out soon after four and a half. */
export type ExemptionAge = 'none' | 'current' | 'expiring' | 'expired'

/**
 * How fresh a holder's exemption notice is on a day: a notice carries donation receipts for five years, so one more
 * than four and a half years old runs out soon and one more than five years old carries none.
 *
 * @param noticeDate the day of the notice as an ISO date, or nothing
 * @param today      the day to judge on as an ISO date
 */
export function exemptionAge(noticeDate: string | null | undefined, today: string): ExemptionAge {
    if (!noticeDate) return 'none'
    if (today > shifted(noticeDate, 60)) return 'expired'
    if (today > shifted(noticeDate, 54)) return 'expiring'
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
