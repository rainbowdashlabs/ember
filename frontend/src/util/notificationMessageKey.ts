/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {NotificationType} from '@/api/generated/schema'
import {expiryReminderKey} from './expiry'

/**
 * The message key one notification is worded by.
 *
 * <p>Most types have one sentence and it is the key they arrive with. A few read differently
 * depending on what they carry: an expiry reminder counts days or members, a date an appointment
 * moved off names the next date only where one is left, a signed document names its member only
 * where somebody else signed it, a withdrawal at a partner station names the member only where
 * the partner shares the name, the notice about a member who left shows only the open items, running
 * reimbursements and accounts left without a treasurer there are, and an invoice coming due reads by whether the
 * station pays it and whether it has a name. Every list of notifications asks here, so
 * a type that gains a second sentence gains it everywhere at once.
 *
 * @param type      the notification's type
 * @param localeKey the key the type arrives with
 * @param params    what the notification carries
 */
export function notificationMessageKey(type: string, localeKey: string, params: Record<string, string>): string {
    if (type === 'EXPIRY_REMINDER') return expiryReminderKey(params)
    if (type === 'EVENT_DATE_DROPPED' && !params.nextDate) return 'notification.eventDateDroppedLast'
    if (type === 'EVENT_CHANGED') return eventChangedKey(params)
    if (type === 'EVENT_CANCELLED') return eventCancelledKey(localeKey, params)
    if (type === 'NAME_CHANGE_DENIED' && params.reason) return 'notification.nameChangeDeniedWithReason'
    if (type === 'FIELD_SUGGESTION_DENIED' && params.reason) return 'notification.fieldSuggestionDeniedWithReason'
    if (type === 'DOCUMENT_SIGNED' && params.memberName) return 'notification.documentSignedForMember'
    if (type === 'PARTNER_SIGNATURE_WITHDRAWN' && params.memberName) return 'notification.partnerSignatureWithdrawnNamed'
    if (type === NotificationType.FINANCE_DUES_OWED && params.amount && params.payee && params.purpose) {
        return params.iban ? 'notification.financeDuesOwedTransfer' : 'notification.financeDuesOwedPayee'
    }
    if (type === NotificationType.FINANCE_DUES_OVERDUE && params.amount && params.payee && params.purpose) {
        return params.iban ? 'notification.financeDuesOverdueTransfer' : 'notification.financeDuesOverduePayee'
    }
    if (type === NotificationType.FINANCE_BANK_CHANGED && !params.iban) return 'notification.financeBankChangedRemoved'
    if (type === NotificationType.FINANCE_MEMBER_LEFT) return memberLeftKey(params)
    if (type === NotificationType.FINANCE_INVOICE_DUE) return invoiceDueKey(params)
    return localeKey
}

/** The sentence a notice about a member who left is worded by: with what of the finances is open, and only that. */
function memberLeftKey(params: Record<string, string>): string {
    const claims = params.claims ? 'Claims' : ''
    const reimbursements = params.reimbursements ? 'Reimbursements' : ''
    const sole = params.soleOf ? 'Sole' : ''
    return `notification.financeMemberLeft${claims}${reimbursements}${sole}`
}

/** The sentence an invoice coming due is worded by: paid or to be paid by the station, with its name where it has one. */
function invoiceDueKey(params: Record<string, string>): string {
    const side = params.incoming === 'true' ? 'Incoming' : 'Outgoing'
    return `notification.financeInvoiceDue${side}${params.name ? '' : 'Unnamed'}`
}

/** The sentence a change notice is worded by: with the new start where it moved, with the note where one was written. */
function eventChangedKey(params: Record<string, string>): string {
    const moved = params.startTime ? 'Moved' : ''
    const noted = params.note ? 'Note' : ''
    return `notification.eventChanged${moved}${noted}`
}

/**
 * The sentence a cancellation is worded by: a whole event group, called off for too few sign-ups or by
 * a manager, one date called off for too few registrations, one date called off by a manager, or the
 * whole appointment.
 */
function eventCancelledKey(localeKey: string, params: Record<string, string>): string {
    if (params.eventGroup === 'true') {
        return params.cause === 'THRESHOLD' ? 'notification.eventGroupCancelledTooFew' : 'notification.eventGroupCancelled'
    }
    if (params.cause === 'THRESHOLD') return 'notification.eventDateCancelledTooFew'
    if (params.eventDate) return 'notification.eventDateCancelled'
    return localeKey
}
