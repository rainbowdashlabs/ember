/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {describe, expect, it} from 'vitest'
import {NotificationType, StationModule, WaitingListAnswer} from '@/api/generated/schema'
import {notificationMessage} from './notificationMessage'

const LABELS: Record<string, string> = {
    'notification.waitlistAnswer.COMING': 'Ich komme',
    'stationManage.moduleLostAndFound': 'Fundbüro',
    'dashboard.registrationStatus.QUEUED': 'Nachrückliste',
    'dashboard.registrationStatus.ACCEPTED': 'Bestätigt',
    'notification.registrationMovedUp': 'Nachgerückt',
    'notification.registrationShortNotice': 'kurzfristig',
    'finance.dues.kind.MEMBERSHIP_FEE': 'Mitgliedsbeitrag',
    'finance.dues.kind.COLLECTION': 'Sammlung',
    'finance.dues.kind.DUES': 'Beitrag',
}

/** Answers a label where one is known and otherwise the key with what it was handed, so a test sees both. */
function t(key: string, params?: Record<string, string>): string {
    return LABELS[key] ?? `${key} ${JSON.stringify(params ?? {})}`
}

/**
 * How a notification reads in the app: the enum values its parameters carry are written as words.
 */
describe('notificationMessage', () => {
    it('writes the answer to a waiting-list invitation as a word', () => {
        const message = notificationMessage(t, {
            type: NotificationType.WAITLIST_INVITATION_ANSWERED,
            localeKey: 'notification.waitlistInvitationAnswered',
            params: {childName: 'Mara Seeger', listName: 'Jugendfeuerwehr', answer: WaitingListAnswer.COMING},
        })
        expect(message).toContain('"answer":"Ich komme"')
        expect(message).not.toContain(WaitingListAnswer.COMING)
    })

    it('writes the module a cluster switched off by its name', () => {
        const message = notificationMessage(t, {
            type: NotificationType.CLUSTER_MODULE_DENIED,
            localeKey: 'notification.clusterModuleDenied',
            params: {clusterName: 'Kreis', module: StationModule.LOST_AND_FOUND},
        })
        expect(message).toContain('"module":"Fundbüro"')
    })

    it('words a whole event group called off as an event group', () => {
        const message = notificationMessage(t, {
            type: NotificationType.EVENT_CANCELLED,
            localeKey: 'notification.eventCancelled',
            params: {eventName: 'Jugendflamme 1', eventGroup: 'true'},
        })
        expect(message.startsWith('notification.eventGroupCancelled')).toBe(true)
    })

    it('shows owed dues with the amount in euros and the transfer details', () => {
        const message = notificationMessage(t, {
            type: NotificationType.FINANCE_DUES_OWED,
            localeKey: 'notification.financeDuesOwed',
            params: {planName: 'Mitgliedsbeitrag 2027', amount: '6000', payee: 'Förderverein', iban: 'DE89370400440532013000', purpose: 'B7K3F9Q Mitgliedsbeitrag 2027 Anna'},
        })
        expect(message.startsWith('notification.financeDuesOwedTransfer')).toBe(true)
        expect(message).toContain('60,00')
        expect(message).toContain('B7K3F9Q')
    })

    it('shows owed dues without an IBAN with the payee and the purpose', () => {
        const message = notificationMessage(t, {
            type: NotificationType.FINANCE_DUES_OWED,
            localeKey: 'notification.financeDuesOwed',
            params: {planName: 'Zeltlager', amount: '4000', payee: 'Kasse', purpose: 'B4MX2PH Zeltlager Anna'},
        })
        expect(message.startsWith('notification.financeDuesOwedPayee')).toBe(true)
    })

    it('shows overdue dues with the amount in euros and the transfer details', () => {
        const message = notificationMessage(t, {
            type: NotificationType.FINANCE_DUES_OVERDUE,
            localeKey: 'notification.financeDuesOverdue',
            params: {planName: 'Mitgliedsbeitrag 2027', amount: '2500', payee: 'Förderverein', iban: 'DE89370400440532013000', purpose: 'B7K3F9Q Mitgliedsbeitrag 2027 Anna'},
        })
        expect(message.startsWith('notification.financeDuesOverdueTransfer')).toBe(true)
        expect(message).toContain('25,00')
    })

    it('shows a changed bank detail with the masked IBAN and a removed one without', () => {
        const changed = notificationMessage(t, {
            type: NotificationType.FINANCE_BANK_CHANGED,
            localeKey: 'notification.financeBankChanged',
            params: {memberName: 'Mia', actorName: 'Kurt', iban: '…3000'},
        })
        const removed = notificationMessage(t, {
            type: NotificationType.FINANCE_BANK_CHANGED,
            localeKey: 'notification.financeBankChanged',
            params: {memberName: 'Mia', actorName: 'Kurt'},
        })
        expect(changed.startsWith('notification.financeBankChanged')).toBe(true)
        expect(changed.startsWith('notification.financeBankChangedRemoved')).toBe(false)
        expect(removed.startsWith('notification.financeBankChangedRemoved')).toBe(true)
    })

    it('shows of a member who left only what of the finances is open', () => {
        const message = (params: Record<string, string>) => notificationMessage(t, {
            type: NotificationType.FINANCE_MEMBER_LEFT,
            localeKey: 'notification.financeMemberLeft',
            params: {memberName: 'Lea', ...params},
        })
        expect(message({claims: '1'}).startsWith('notification.financeMemberLeftClaims ')).toBe(true)
        expect(message({reimbursements: '2', soleOf: 'Girokonto'}).startsWith('notification.financeMemberLeftReimbursementsSole ')).toBe(true)
        expect(message({claims: '1', reimbursements: '1', soleOf: 'Girokonto'}).startsWith('notification.financeMemberLeftClaimsReimbursementsSole ')).toBe(true)
    })

    it('words an invoice coming due by whether the station pays it and whether it has a name', () => {
        const message = (params: Record<string, string>) => notificationMessage(t, {
            type: NotificationType.FINANCE_INVOICE_DUE,
            localeKey: 'notification.financeInvoiceDue',
            params: {dueOn: '2026-12-12', ...params},
        })
        expect(message({name: 'RE-1', incoming: 'true'}).startsWith('notification.financeInvoiceDueIncoming ')).toBe(true)
        expect(message({name: '', incoming: 'true'}).startsWith('notification.financeInvoiceDueIncomingUnnamed ')).toBe(true)
        expect(message({name: 'RE-2', incoming: 'false'}).startsWith('notification.financeInvoiceDueOutgoing ')).toBe(true)
        expect(message({name: '', incoming: 'false'}).startsWith('notification.financeInvoiceDueOutgoingUnnamed ')).toBe(true)
    })

    it('shows an older owed dues notice by the plan only, with the plain word for dues as its kind', () => {
        const message = notificationMessage(t, {
            type: NotificationType.FINANCE_DUES_OWED,
            localeKey: 'notification.financeDuesOwed',
            params: {planName: 'Beitrag 2026'},
        })
        expect(message).toBe('notification.financeDuesOwed {"planName":"Beitrag 2026","kind":"Beitrag"}')
    })

    it('writes the kind of owed and paid dues as a word', () => {
        const owed = notificationMessage(t, {
            type: NotificationType.FINANCE_DUES_OWED,
            localeKey: 'notification.financeDuesOwed',
            params: {planName: 'Mitgliedsbeitrag 2027', kind: 'MEMBERSHIP_FEE'},
        })
        const paid = notificationMessage(t, {
            type: NotificationType.FINANCE_DUES_PAID,
            localeKey: 'notification.financeDuesPaid',
            params: {planName: 'Sammlung Jugend', kind: 'COLLECTION'},
        })
        expect(owed).toContain('"kind":"Mitgliedsbeitrag"')
        expect(paid).toContain('"kind":"Sammlung"')
    })

    it('writes the last day of an overdue loan the way the product writes a day', () => {
        const message = notificationMessage(t, {
            type: NotificationType.LENDING_MEMBER_LOAN_OVERDUE,
            localeKey: 'notification.lendingMemberLoanOverdue',
            params: {memberName: 'Mia', until: '2030-06-12'},
        })
        expect(message).toContain('"until":"12.06.2030"')
        expect(message).toContain('"memberName":"Mia"')
    })

    it('leaves the parameters of other types as they arrived', () => {
        const message = notificationMessage(t, {
            type: NotificationType.WAITLIST_NEW_ENTRY,
            localeKey: 'notification.waitlistNewEntry',
            params: {childName: 'Mara Seeger', listName: 'Jugendfeuerwehr'},
        })
        expect(message).toBe('notification.waitlistNewEntry {"childName":"Mara Seeger","listName":"Jugendfeuerwehr"}')
    })

    it('tells whoever waits their place in line', () => {
        const message = notificationMessage(t, {
            type: NotificationType.EVENT_REGISTRATION_STATUS,
            localeKey: 'dashboard.eventRegistrationStatus',
            params: {memberName: 'Mara', eventName: 'Atemschutz', status: 'QUEUED', queuePosition: '3'},
        })
        expect(message).toContain('Nachrückliste (notification.registrationQueuePlace {\\"position\\":\\"3\\"})')
    })

    it('tells whoever moved up so, plainly at short notice', () => {
        const moved = notificationMessage(t, {
            type: NotificationType.EVENT_REGISTRATION_STATUS,
            localeKey: 'dashboard.eventRegistrationStatus',
            params: {memberName: 'Mara', eventName: 'Atemschutz', status: 'ACCEPTED', movedUp: 'true', shortNotice: 'true'},
        })
        expect(moved).toContain('"status":"Nachgerückt, kurzfristig"')

        const plain = notificationMessage(t, {
            type: NotificationType.EVENT_REGISTRATION_STATUS,
            localeKey: 'dashboard.eventRegistrationStatus',
            params: {memberName: 'Mara', eventName: 'Atemschutz', status: 'ACCEPTED'},
        })
        expect(plain).toContain('"status":"Bestätigt"')
    })
})
