/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    AccountKind,
    CategoryDirection,
    ReceiptKind,
    DuesJoinRule,
    DuesStatus,
    InvoiceDirection,
    InvoiceOrigin,
    InvoiceStatus,
    ReimbursementStatus,
    RestrictionMode,
    SidebarMode,
    TagVisibility,
    type AccountInfo,
    type AccountSetup,
    type BookingLine,
    type BudgetSide, type BudgetView,
    type FinanceBooking,
    type FinanceFund,
    type FinanceBudget,
    type FinanceCategory,
    type FinanceAccount,
    type FinanceDuesEntry,
    type FinanceDuesFee,
    type FinanceDuesPlan,
    type FinanceHolder,
    type Counterparty,
    type FinanceInvoice,
    type FinanceReimbursement,
    type InvoiceView,
    type MemberGroup,
    type MemberIdentity,
    type MemberWithName,
    type RestrictionAudience,
    type SessionInfo,
    type UserTag,
} from '@/api/generated/schema'

/**
 * Typed test data with sensible defaults, so a test states only what it cares about and the rest
 * stays out of the way. Each factory takes an override object shaped like the type it builds.
 *
 * A factory for a feature's own type belongs to that feature's api module by the type co-location
 * rule; only the cross-feature shapes live here.
 */
let nextId = 1

export function resetFactories() {
    nextId = 1
}

export function createIdentity(overrides: Partial<MemberIdentity> = {}): MemberIdentity {
    const id = nextId++
    return {
        stationUid: 'station-uid',
        memberUid: `member-uid-${id}`,
        name: `Member ${id}`,
        stationName: 'Test Station',
        nameColor: null,
        displayTag: null,
        ...overrides,
    }
}

export function createMember(overrides: Partial<MemberWithName> = {}): MemberWithName {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        accountId: id,
        name: `Member ${id}`,
        firstName: 'Member',
        lastName: String(id),
        nickname: null,
        email: `member${id}@example.com`,
        username: null,
        userType: 'MEMBER',
        profileComplete: true,
        formerAt: null,
        joinDate: '2020-01-01',
        identity: {
            stationUid: 'station-uid',
            memberUid: `member-uid-${id}`,
            name: `Member ${id}`,
            stationName: 'Test Station',
            nameColor: null,
            displayTag: null,
        },
        ...overrides,
    }
}

export function createGroup(overrides: Partial<MemberGroup> = {}): MemberGroup {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        name: `Group ${id}`,
        color: null,
        position: id,
        groupSetId: null,
        userTypes: [],
        ...overrides,
    }
}

/**
 * Somebody signed in at a station as a plain member with no permissions beyond signing in, on an
 * instance that can send mail. A test overrides the account and whatever else its case is about.
 */
export function createSessionInfo(
    overrides: Partial<Omit<SessionInfo, 'account'>> & {account?: Partial<AccountInfo>} = {},
): SessionInfo {
    const id = nextId++
    const {account, ...rest} = overrides
    return {
        account: {
            id,
            uid: `account-uid-${id}`,
            email: `account${id}@example.com`,
            username: null,
            firstName: 'Account',
            lastName: String(id),
            sidebar: SidebarMode.SECTIONS,
            ...account,
        },
        stationId: 'test-station',
        member: null,
        permissions: ['LOGIN'],
        userType: 'MEMBER',
        instanceUserType: 'USER',
        managedMembers: [],
        groups: [],
        tags: [],
        roleIds: [],
        groupIds: [],
        tagIds: [],
        profileComplete: true,
        disabledModules: [],
        theme: {
            instanceDefaultTheme: 'ember',
            instanceDefaultFeel: 'ROUNDED',
            instanceLockFeel: false,
            defaultTheme: 'ember',
            defaultFeel: 'ROUNDED',
            allowUserTheme: true,
            allowUserFeel: true,
            customThemeColors: null,
            userTheme: null,
            userDarkMode: null,
            userFeel: null,
        },
        publicKbMode: null,
        setupCompletedAt: null,
        clusterId: null,
        clusterUserType: null,
        clusterPermissions: [],
        ownStationPermissions: [],
        canSendMail: true,
        messagesEnabled: true,
        managedEventCategoryIds: [],
        finance: null,
        pdfHidesInstanceUrl: false,
        stationTimezone: 'UTC',
        ...rest,
    }
}

export function createTag(overrides: Partial<UserTag> = {}): UserTag {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        name: `Tag ${id}`,
        color: null,
        visibility: TagVisibility.BADGE,
        position: id,
        ...overrides,
    }
}

/** The party money belongs to, with nothing but its name and address filled in. */
export function createFinanceHolder(overrides: Partial<FinanceHolder> = {}): FinanceHolder {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        name: `Holder ${id}`,
        address: 'Hauptstraße 1, 12345 Musterstadt',
        taxNumber: null,
        taxOffice: null,
        exemptionKind: null,
        exemptionNoticeDate: null,
        exemptionPeriodFrom: null,
        exemptionPeriodTo: null,
        exemptPurposes: null,
        signatory: null,
        vatNote: null,
        vatLiable: false,
        createdAt: '2026-01-01T00:00:00Z',
        ...overrides,
    }
}

/** A cash box of the first holder, in use. */
export function createFinanceAccount(overrides: Partial<FinanceAccount> = {}): FinanceAccount {
    const id = nextId++
    return {
        id,
        stationId: 'test-station',
        holderId: 1,
        name: `Account ${id}`,
        kind: AccountKind.CASH,
        iban: null,
        bic: null,
        bankName: null,
        archived: false,
        openToMembers: false,
        createdAt: '2026-01-01T00:00:00Z',
        ...overrides,
    }
}

/** An audience naming nobody, which on a finance account means nobody reaches it. */
export function createAudience(overrides: Partial<RestrictionAudience> = {}): RestrictionAudience {
    return {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: RestrictionMode.AND, ...overrides}
}

/** An account as its setup lists it, naming no bookkeeper and no viewer unless told to. */
export function createAccountSetup(overrides: Partial<AccountSetup> = {}): AccountSetup {
    return {
        account: createFinanceAccount(),
        bookkeepers: createAudience(),
        viewers: createAudience(),
        ...overrides,
    }
}

/** A top-level expense category in use. */
export function createFinanceCategory(overrides: Partial<FinanceCategory> = {}): FinanceCategory {
    const id = nextId++
    return {id, stationId: 'test-station', parentId: null, name: `Category ${id}`, direction: CategoryDirection.EXPENSE, archived: false, donation: false, receiptKind: ReceiptKind.DONATION, ...overrides}
}

/** A station-wide budget of one hundred euros spending for the first category in 2026. */
export function createFinanceBudget(overrides: Partial<FinanceBudget> = {}): FinanceBudget {
    const id = nextId++
    return {
        id, stationId: 'test-station', categoryId: 1, accountId: null, fundId: null, parentId: null, name: '', year: 2026, spendingCents: 10000,
        incomeCents: 0, ...overrides,
    }
}

/** One side of a budget with nothing set aside for parts and nothing used yet. */
export function createBudgetSide(plannedCents: number, overrides: Partial<BudgetSide> = {}): BudgetSide {
    return {plannedCents, reservedCents: 0, freeCents: plannedCents, usedCents: 0, leftCents: plannedCents, otherPartsCents: 0, orderedCents: 0, ...overrides}
}

/**
 * A budget as the plan lists it, for 2026 with nothing set aside for parts or used, for the whole station, owned by
 * nobody, and changeable and splittable by its reader.
 */
export function createBudgetView(budget: Partial<FinanceBudget> = {}, overrides: Partial<Omit<BudgetView, 'budget'>> = {}): BudgetView {
    const created = createFinanceBudget(budget)
    return {
        budget: created,
        year: {year: created.year, start: `${created.year}-01-01`, end: `${created.year + 1}-01-01`},
        spending: createBudgetSide(created.spendingCents),
        income: createBudgetSide(created.incomeCents),
        accountName: null,
        owners: createAudience(),
        mayChange: true,
        maySplit: true,
        ...overrides,
    }
}

/** The first fund of the first account, belonging to the first holder, with nothing at its start. */
export function createFinanceFund(overrides: Partial<FinanceFund> = {}): FinanceFund {
    const id = nextId++
    return {id, accountId: 1, holderId: 1, name: `Topf ${id}`, openingBalanceCents: 0, archived: false, createdAt: '2026-01-01T00:00:00Z', ...overrides}
}

/** A booking of fifty euros going out of the first account in 2026, to a name typed in. */
export function createFinanceBooking(overrides: Partial<FinanceBooking> = {}): FinanceBooking {
    const id = nextId++
    return {
        id, stationId: 'test-station', accountId: 1, fundId: null, year: 2026, number: id, bookedOn: '2026-03-01', amountCents: -5000,
        categoryId: 1, counterpartyId: null, memberId: null, counterpartyName: 'Bäckerei Schmidt', purpose: '',
        transfer: false, transferId: null, createdBy: null, createdAt: '2026-03-01T10:00:00Z', updatedAt: '2026-03-01T10:00:00Z',
        ...overrides,
    }
}

/** A booking as an account lists it, with no other account unless it is part of a transfer. */
export function createBookingLine(booking: Partial<FinanceBooking> = {}, overrides: Partial<Omit<BookingLine, 'booking'>> = {}): BookingLine {
    const created = createFinanceBooking(booking)
    return {booking: created, reference: `${created.year}-${String(created.number).padStart(4, '0')}`, otherAccountId: null, otherAccountName: null, otherFundId: null, invoiceId: null, confirmedBy: null, claimId: null, duesPlanId: null, statementId: null, statementLineId: null, statementAt: null, actions: [], ...overrides}
}

/** A received invoice fresh in the inbox, with nothing known about it yet. */
export function createFinanceInvoice(overrides: Partial<FinanceInvoice> = {}): FinanceInvoice {
    const id = nextId++
    return {
        id, stationId: 'test-station', documentId: id, direction: InvoiceDirection.INCOMING, status: InvoiceStatus.INBOX,
        accountId: null, fundId: null, categoryId: null, counterpartyId: null, memberId: null, counterpartyName: '', invoiceNumber: '',
        invoiceDate: null, dueDate: null, amountCents: null, vatRatePermille: null, vatCents: null, note: '', bookingId: null, paidOn: null, paidCopy: false,
        createdBy: null, createdAt: '2026-06-01T10:00:00Z', updatedAt: '2026-06-01T10:00:00Z', claimId: id, paidCents: 0, billsDues: false,
        ...overrides,
    }
}

/** An address book entry in use, without bank details unless told otherwise. */
export function createCounterparty(overrides: Partial<Counterparty> = {}): Counterparty {
    const id = nextId++
    return {
        id, stationId: 'test-station', name: `Entry ${id}`, iban: null, bic: null, address: '', email: null, note: '',
        archived: false, createdAt: '2026-01-01T00:00:00Z', ...overrides,
    }
}

/** An invoice as the list shows it, a PDF named after its id. */
export function createInvoiceView(invoice: Partial<FinanceInvoice> = {}, overrides: Partial<Omit<InvoiceView, 'invoice'>> = {}): InvoiceView {
    const created = createFinanceInvoice(invoice)
    return {
        invoice: created, title: `Rechnung ${created.id}`, fileName: `rechnung-${created.id}.pdf`, mimeType: 'application/pdf', sizeBytes: 20480,
        bookingYear: null, bookingNumber: null, bookingReference: null, reading: null, ownReceipt: false, fileWithheld: false, origin: InvoiceOrigin.UPLOADED, issued: null, payments: [], actions: [], uploadedBy: null, ...overrides,
    }
}

/** A plan of sixty euros for 2026, paid into account 1, due at the end of March, with nobody under it yet. */
export function createFinanceDuesPlan(overrides: Partial<FinanceDuesPlan> = {}): FinanceDuesPlan {
    return {
        id: nextId++, stationId: 'test-station', accountId: 1, fundId: null, categoryId: 1, name: 'Beitrag 2026', year: 2026, amountCents: 6000,
        dueOn: '2026-03-31', membersRaise: false, sourceEventId: null, sourceEventDate: null, rates: [], entryCount: 0, openCount: 0, paidCount: 0, missingCents: 0, paidCents: 0,
        createdAt: '2026-01-15T10:00:00Z', updatedAt: '2026-01-15T10:00:00Z', partnerAccountId: null, partnerCategoryId: null, feeId: null, overdueSentAt: null, requestedFrom: null, requestedSentAt: null, sourceGroupId: null, ...overrides,
    }
}

/**
 * A standing membership fee of sixty euros on account 1, requested on the 15th of January and due at the end of
 * March, every member paying, with this year's period of plan 1 and last year's of plan 2.
 */
export function createFinanceDuesFee(overrides: Partial<FinanceDuesFee> = {}): FinanceDuesFee {
    return {
        id: nextId++, stationId: 'test-station', accountId: 1, fundId: 1, categoryId: 1, partnerAccountId: null, partnerCategoryId: null,
        name: 'Mitgliedsbeitrag', amountCents: 6000, requestMonth: 1, requestDay: 15, dueMonth: 3, dueDay: 31, firstYear: 2025,
        joinRule: DuesJoinRule.DUE_DATE_CUTS_OFF, membersRaise: false, active: true, reactivatedOn: null, rates: [],
        payers: {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: RestrictionMode.AND},
        periods: [
            {planId: 1, year: 2026, dueOn: '2026-03-31', entryCount: 3, openCount: 1, paidCount: 2, missingCents: 6000, paidCents: 12000},
            {planId: 2, year: 2025, dueOn: '2025-03-31', entryCount: 3, openCount: 0, paidCount: 3, missingCents: 0, paidCents: 18000},
        ],
        createdAt: '2025-01-02T10:00:00Z', updatedAt: '2025-01-02T10:00:00Z', ...overrides,
    }
}

/** A member's open dues of sixty euros under a plan on account 1, nothing paid yet. */
export function createFinanceDuesEntry(overrides: Partial<FinanceDuesEntry> = {}): FinanceDuesEntry {
    return {
        id: nextId++, planId: 1, stationId: 'test-station', memberId: 7, memberName: 'Paul Becker', amountCents: 6000, minimumCents: 6000, reference: 'B7K3F9Q', paidCents: 0,
        status: DuesStatus.OPEN, waiveReason: '', unregistered: false, amountSet: false, planName: 'Beitrag 2026', year: 2026, dueOn: '2026-03-31', accountId: 1, fundId: null, sourceEventId: null, sourceEventDate: null, documentId: null, documentReference: null,
        createdAt: '2026-01-15T10:00:00Z', updatedAt: '2026-01-15T10:00:00Z', partnerAccountId: null, leftOn: null, claimId: 1000, actions: [], requestedFrom: null, reportedPaidAt: null, sourceGroupId: null, ...overrides,
    }
}

/** A member's reimbursement of fifty euros, filed with a receipt and waiting to be sorted, the reader acting on none of it. */
export function createFinanceReimbursement(overrides: Partial<FinanceReimbursement> = {}): FinanceReimbursement {
    const id = nextId++
    return {
        id, stationId: 'test-station', memberId: 7, memberName: 'Paul Becker', description: 'Getränke', amountCents: 5000,
        status: ReimbursementStatus.SUBMITTED, rejectReason: '', invoiceId: 100 + id, accountId: null, fundId: null, assignedAt: null, categoryId: null,
        paidOn: null, bookingId: null, bookingYear: null, bookingNumber: null, bookingReference: null, fileName: 'beleg.pdf', mimeType: 'application/pdf',
        createdAt: '2026-06-01T10:00:00Z', updatedAt: '2026-06-01T10:00:00Z', paidCents: 0, partnerAccountId: null, partnerId: null, remoteState: null, formerPartner: false, originPartnerId: null, originRef: null,
        eventId: null, eventName: null, budgetHint: null, sorts: false, handles: false, actions: [], ...overrides,
    }
}
