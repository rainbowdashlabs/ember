/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
import {
    AccountAccess,
    AccountKind,
    ExemptionKind,
    CategoryDirection,
    ClaimDirection,
    ClaimKind,
    ClaimState,
    ReceiptKind,
    DuesJoinRule,
    DuesEntryAction,
    DuesStatus,
    FinanceDocumentKind,
    FinanceReceiptBlocker,
    InvoiceDirection,
    InvoiceOrigin,
    InvoiceStatus,
    type IssuedDocument,
    ReadingSource,
    ReimbursementAction,
    ReimbursementStatus,
    StatementAction,
    StatementOutcome,
    RestrictionMode,
    TagVisibility,
    type AccountSetup,
    type AccountSummary,
    type BookingLine,
    type BudgetSide,
    type BudgetView,
    type ClaimView,
    type Counterparty,
    type FinancePartyBooking,
    type FinanceAccount,
    type FinanceBudget,
    type FinanceCategory,
    type FinanceDocument,
    type FinanceDuesEntry,
    type FinanceDuesFee,
    type FinanceDuesPlan,
    type FinanceHolder,
    type FinanceInvoice,
    type FinanceInvoicePosition,
    type FinanceYearState,
    type FinanceOverview,
    type InvoiceReading,
    type FinanceOwnDonations,
    type FinanceOwnDues,
    type FinanceOwnReceipt,
    type FinanceReimbursement,
    type FinanceStatementLineView,
    type InvoiceView,
    type MemberBankDetails,
    type MemberGroup,
    type ReadableAccount,
    type RestrictionAudience,
    type StatementClaim,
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
        taxNumber: '12/345/67890', taxOffice: 'Musterstadt', exemptionKind: ExemptionKind.EXEMPTION_NOTICE, exemptionNoticeDate: '2025-03-14',
        exemptionPeriodFrom: 2021, exemptionPeriodTo: 2023,
        exemptPurposes: 'Förderung des Feuerschutzes', signatory: 'Sabine Hoffmann', vatNote: null, vatLiable: true,
        createdAt: CREATED,
    },
    {
        id: 2, stationId: STATION, name: 'Jugendfeuerwehr Musterstadt', address: 'Wachstraße 12\n12345 Musterstadt',
        taxNumber: null, taxOffice: null, exemptionKind: null, exemptionNoticeDate: null, exemptionPeriodFrom: null, exemptionPeriodTo: null, exemptPurposes: null, signatory: null, vatNote: 'Gemäß § 19 UStG wird keine Umsatzsteuer berechnet.', vatLiable: false,
        createdAt: CREATED,
    },
]

function account(id: number, holderId: number, name: string, kind: AccountKind, parts: Partial<FinanceAccount> = {}): FinanceAccount {
    return {id, stationId: STATION, holderId, name, kind, iban: null, bic: null, bankName: null, archived: false, openToMembers: false, createdAt: CREATED, ...parts}
}

const CURRENT = account(1, 1, 'Girokonto Förderverein', AccountKind.BANK, {iban: 'DE89370400440532013000', bic: 'COBADEFFXXX', bankName: 'Sparkasse Musterstadt'})
const CASH_BOX = account(2, 1, 'Kasse Getränke', AccountKind.CASH)
const YOUTH = account(3, 2, 'Konto Jugendfeuerwehr', AccountKind.BANK, {iban: 'DE02120300000000202051', bankName: 'Volksbank Musterstadt'})
const OLD = account(4, 1, 'Sparbuch Fahrzeughalle', AccountKind.BANK, {archived: true, iban: 'DE02500105170137075030'})

/** The accounts a treasurer reaches: two whose books they keep, one they only read and one archived. */
export const SAMPLE_READABLE: readonly ReadableAccount[] = [
    {account: CURRENT, access: AccountAccess.BOOKKEEPER, fundId: null},
    {account: CASH_BOX, access: AccountAccess.BOOKKEEPER, fundId: null},
    {account: YOUTH, access: AccountAccess.VIEWER, fundId: null},
    {account: OLD, access: AccountAccess.VIEWER, fundId: null},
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

function category(id: number, name: string, direction: CategoryDirection, parentId: number | null = null): FinanceCategory {
    return {id, stationId: STATION, parentId, name, direction, archived: false, donation: false, receiptKind: ReceiptKind.DONATION}
}

/** Dues coming in, gear and its boots going out, and the summer festival taking money both ways. */
export const SAMPLE_CATEGORIES: readonly FinanceCategory[] = [
    category(1, 'Mitgliedsbeiträge', CategoryDirection.INCOME),
    category(2, 'Ausrüstung', CategoryDirection.EXPENSE),
    category(3, 'Stiefel', CategoryDirection.EXPENSE, 2),
    category(4, 'Sommerfest', CategoryDirection.BOTH),
]

/** The day the samples are shown on, so their dates read the same whenever the help is opened. */
export const SAMPLE_TODAY = '2026-06-15'

/** The financial year the budget samples are planned for. */
export const SAMPLE_YEAR = 2026

interface SampleBudget {
    id: number
    categoryId: number
    spendingCents?: number
    incomeCents?: number
    parentId?: number | null
    accountId?: number | null
    name?: string
}

interface SampleView {
    reservedSpending?: number
    reservedIncome?: number
    spent?: number
    received?: number
    /** What procurements ordered against the spending and is not paid yet. */
    ordered?: number
    accountName?: string | null
    owners?: RestrictionAudience
    mayChange?: boolean
    maySplit?: boolean
}

function side(planned: number, reserved: number, used: number, ordered = 0): BudgetSide {
    return {plannedCents: planned, reservedCents: reserved, freeCents: planned - reserved, usedCents: used, leftCents: planned - used - ordered, otherPartsCents: 0, orderedCents: ordered}
}

function budget(sample: SampleBudget, view: SampleView = {}): BudgetView {
    const planned: FinanceBudget = {
        stationId: STATION, parentId: null, accountId: null, fundId: null, name: '', year: SAMPLE_YEAR, spendingCents: 0, incomeCents: 0, ...sample,
    }
    const {reservedSpending = 0, reservedIncome = 0, spent = 0, received = 0, ordered = 0, ...rest} = view
    return {
        budget: planned,
        year: {year: SAMPLE_YEAR, start: `${SAMPLE_YEAR}-01-01`, end: `${SAMPLE_YEAR + 1}-01-01`},
        spending: side(planned.spendingCents, reservedSpending, spent, ordered),
        income: side(planned.incomeCents, reservedIncome, received),
        accountName: null, owners: audience(), mayChange: true, maySplit: true, ...rest,
    }
}

/**
 * A year's plan as a station keeps it: the dues expected, a frame for gear owned by the board with the boots split
 * off and already overspent and a part for the cash box, and the summer festival, whose ticket sales cover part of
 * what it costs. Every budget may be changed and split, as a finance manager sees them.
 */
export const SAMPLE_BUDGETS: readonly BudgetView[] = [
    budget({id: 1, categoryId: 1, incomeCents: 420000}, {received: 310000}),
    budget({id: 2, categoryId: 2, spendingCents: 250000}, {reservedSpending: 65000, spent: 215200, ordered: 18900, owners: audience({groupIds: [1]})}),
    budget({id: 3, categoryId: 3, spendingCents: 60000, parentId: 2, name: 'Neue Stiefel'}, {spent: 72000}),
    budget({id: 4, categoryId: 2, spendingCents: 5000, parentId: 2, accountId: 2}, {spent: 3200, accountName: 'Kasse Getränke'}),
    budget({id: 5, categoryId: 4, spendingCents: 150000, incomeCents: 90000, accountId: 1, name: 'Sommerfest'},
        {spent: 48000, received: 30000, accountName: 'Girokonto Förderverein'}),
]

/**
 * The same plan as the board's treasurer sees it, who owns the gear: the gear and its parts may be
 * split, the parts changed, the gear itself not; everything else only shows.
 */
export const SAMPLE_OWNER_BUDGETS: readonly BudgetView[] = SAMPLE_BUDGETS.map(view => {
    const belowGear = view.budget.parentId === 2
    return {...view, mayChange: belowGear, maySplit: belowGear || view.budget.id === 2}
})

/** The bank details a member stored to be paid back to. */
export const SAMPLE_BANK: MemberBankDetails = {
    memberId: 1, accountHolder: 'Sabine Hoffmann', iban: 'DE02120300000000202051', bic: 'BYLADEM1001', updatedAt: '2026-10-07T17:42:00Z',
}

function counterparty(id: number, name: string, parts: Partial<Counterparty> = {}): Counterparty {
    return {id, stationId: STATION, name, iban: null, bic: null, address: '', email: null, note: '', archived: false, createdAt: CREATED, ...parts}
}

/** An outfitter and the town hall with bank details, a bakery without, and a former supplier archived. */
export const SAMPLE_COUNTERPARTIES: readonly Counterparty[] = [
    counterparty(1, 'Feuerwehrbedarf Müller GmbH', {iban: 'DE89370400440532013000', email: 'rechnung@mueller-feuerwehr.de'}),
    counterparty(2, 'Gemeinde Musterstadt', {iban: 'DE02500105170137075030'}),
    counterparty(3, 'Bäckerei Schmidt'),
    counterparty(4, 'Getränke Weber', {iban: 'DE02120300000000202051', archived: true}),
]

/** The current account of the support association in 2026, as its summary shows it. */
export const SAMPLE_SUMMARY: AccountSummary = {
    year: 2026, start: '2026-01-01', end: '2027-01-01', openingCents: 812450, incomeCents: 465000, expenseCents: 189990,
    transferCents: -30000, closingCents: 1057460, balanceCents: 1057460, closed: false, openingOn: '2025-01-01', openingBalanceCents: 512450,
}

function line(id: number, number: number, bookedOn: string, amountCents: number, categoryId: number | null, counterpartyName: string, purpose: string,
    other: {id: number, name: string} | null = null): BookingLine {
    return {
        booking: {
            id, stationId: STATION, accountId: 1, fundId: 1, year: 2026, number, bookedOn, amountCents, categoryId, counterpartyId: null, memberId: null,
            counterpartyName, purpose, transfer: other !== null, transferId: other ? '00000000-0000-0000-0000-000000000001' : null,
            createdBy: null, createdAt: CREATED, updatedAt: CREATED,
        },
        reference: `2026-${String(number).padStart(4, '0')}`,
        actions: [],
        otherAccountId: other?.id ?? null,
        otherFundId: other?.id ?? null,
        otherAccountName: other?.name ?? null,
        invoiceId: null,
        confirmedBy: null,
        claimId: null,
        duesPlanId: null,
        statementId: null,
        statementLineId: null,
        statementAt: null,
    }
}

/** A few bookings of that account: dues coming in, boots paid, money moved to the cash box, and an invoice paid. */
export const SAMPLE_BOOKINGS: readonly BookingLine[] = [
    line(1, 1, '2026-02-03', 420000, 1, 'Mitgliedsbeiträge 2026', 'Beiträge laut Liste'),
    line(2, 2, '2026-03-12', -59990, 3, 'Feuerwehrbedarf Müller GmbH', 'Rechnung 2026-117, Stiefel'),
    line(3, 3, '2026-04-01', -30000, null, '', 'Wechselgeld Sommerfest', {id: 2, name: 'Kasse Getränke'}),
    {...line(4, 4, '2026-04-28', -12000, 2, 'Gemeinde Musterstadt', 'G-4411'), invoiceId: 3},
]

function invoice(id: number, status: InvoiceStatus, parts: Partial<FinanceInvoice>, title: string, booking: {year: number, number: number, reference: string} | null = null,
    issued: IssuedDocument | null = null): InvoiceView {
    return {
        invoice: {
            id, stationId: STATION, documentId: id, direction: InvoiceDirection.INCOMING, status, accountId: null, fundId: null, categoryId: null,
            counterpartyId: null, memberId: null, counterpartyName: '', invoiceNumber: '', invoiceDate: null, dueDate: null,
            amountCents: null, vatRatePermille: null, vatCents: null, note: '', bookingId: null, paidOn: null, paidCopy: false,
            createdBy: null, createdAt: CREATED, updatedAt: CREATED, claimId: id, billsDues: false,
            paidCents: status === InvoiceStatus.PAID ? (parts.amountCents ?? 0) : 0,
            ...parts,
        },
        title, fileName: `${title}.pdf`, mimeType: 'application/pdf', sizeBytes: 48213,
        bookingYear: booking?.year ?? null, bookingNumber: booking?.number ?? null, bookingReference: booking?.reference ?? null, reading: null, ownReceipt: false, fileWithheld: false,
        origin: issued ? InvoiceOrigin.ISSUED : InvoiceOrigin.UPLOADED, issued, payments: [], actions: [], uploadedBy: issued ? null : 'Karla Kasse',
    }
}

/** What the outfitter's e-invoice carried as it arrived; the amount was corrected by hand since. */
export const SAMPLE_READING: InvoiceReading = {
    source: ReadingSource.E_INVOICE, invoiceNumber: '2026-117', invoiceDate: '2026-05-20', dueDate: '2026-06-03',
    amountCents: 61990, vatCents: 9578, vatRatePermille: 190, partyName: 'Feuerwehrbedarf Müller GmbH',
    iban: 'DE89370400440532013000', bic: 'COBADEFFXXX',
    lines: [
        {name: 'Feuerwehrhelm F1', quantity: '2', unit: 'C62', unitPriceCents: 21900, netCents: 43800, vatRatePermille: 190},
        {name: 'Helmlampe', quantity: '2', unit: 'C62', unitPriceCents: 3806, netCents: 7612, vatRatePermille: 190},
    ],
}

/** The document the sample invoice to the shooting club was issued as, mailed once. */
export const SAMPLE_ISSUED: IssuedDocument = {documentId: 1, reference: 'RE-2026-0003', lastSentAt: '2026-06-01T10:00:00Z'}

/**
 * A fresh scan in the inbox, the outfitter's invoice for boots waiting and overdue, the town hall's paid, an invoice
 * issued to the shooting club, paid in part, and a member's paid invoice for dues.
 */
export const SAMPLE_INVOICES: readonly InvoiceView[] = [
    invoice(1, InvoiceStatus.INBOX, {}, 'Scan 2026-06-12'),
    invoice(2, InvoiceStatus.OPEN, {
        accountId: 1, categoryId: 3, counterpartyId: 1, counterpartyName: 'Feuerwehrbedarf Müller GmbH', invoiceNumber: '2026-117',
        invoiceDate: '2026-05-20', dueDate: '2026-06-03', amountCents: 59990, vatRatePermille: 190, vatCents: 9578,
    }, 'Rechnung Müller'),
    invoice(3, InvoiceStatus.PAID, {
        accountId: 1, categoryId: 2, counterpartyName: 'Gemeinde Musterstadt', invoiceNumber: 'G-4411', dueDate: '2026-04-30', amountCents: 12000,
        bookingId: 4, paidOn: '2026-04-28', paidCopy: true,
    }, 'Gebührenbescheid', {year: 2026, number: 4, reference: '2026-0004'}),
    invoice(4, InvoiceStatus.OPEN, {
        direction: InvoiceDirection.OUTGOING, accountId: 1, categoryId: 4, counterpartyName: 'Schützenverein Musterstadt', invoiceNumber: 'RE-2026-0003',
        dueDate: '2026-06-30', amountCents: 15000, paidCents: 5000,
    }, 'RE-2026-0003', null, SAMPLE_ISSUED),
    {
        ...invoice(5, InvoiceStatus.PAID, {
            direction: InvoiceDirection.OUTGOING, accountId: 1, categoryId: 1, counterpartyName: 'Paul Becker', invoiceNumber: 'RE-2026-0002',
            dueDate: '2026-03-31', amountCents: 6000, billsDues: true, paidOn: '2026-03-20',
        }, 'RE-2026-0002', {year: 2026, number: 3, reference: '2026-0003'}),
        origin: InvoiceOrigin.DUES,
    },
]

/**
 * The overview a treasurer sees on their own finance page: the association's giro account and the
 * drinks cash box, three invoices still waiting (one of them in the inbox and not checked yet), the
 * running gear and festival budgets and what was booked per category this year.
 */
export const SAMPLE_OVERVIEW: FinanceOverview = {
    year: 2026, yearStart: '2026-01-01', yearEnd: '2027-01-01', ownBank: true,
    accounts: [
        {id: 1, name: 'Girokonto Förderverein', kind: AccountKind.BANK, archived: false, access: AccountAccess.BOOKKEEPER,
            balanceCents: 1234567, incomeCents: 820000, expenseCents: 560000},
        {id: 2, name: 'Kasse Getränke', kind: AccountKind.CASH, archived: false, access: AccountAccess.VIEWER,
            balanceCents: 42050, incomeCents: 180000, expenseCents: 165000},
    ],
    missingDues: {
        count: 2, leftCents: 10000,
        first: [
            dues(2, 'Paul Becker', DuesStatus.OPEN, 6000, 2000),
            dues(4, 'Jonas Klein', DuesStatus.OPEN, 6000, 0),
        ],
    },
    sortReimbursements: {
        count: 1, totalCents: 4590,
        first: [
            reimbursement(1, ReimbursementStatus.SUBMITTED, 'Getränke Übung 12. Juni', 4590, {accountId: null, fundId: null, assignedAt: null, sorts: true}),
        ],
    },
    handleReimbursements: {
        count: 1, totalCents: 2380,
        first: [
            reimbursement(2, ReimbursementStatus.APPROVED, 'Arbeitshandschuhe', 2380),
        ],
    },
    openInvoices: {
        count: 3, payableCents: 59500, receivableCents: 25000,
        next: [
            {id: 11, direction: InvoiceDirection.INCOMING, status: InvoiceStatus.OPEN, counterpartyName: 'Feuerwehrausstatter Müller',
                dueDate: '2026-06-20', amountCents: 59500, accountId: 1},
            {id: 12, direction: InvoiceDirection.OUTGOING, status: InvoiceStatus.OPEN, counterpartyName: 'Gemeinde Musterstadt',
                dueDate: '2026-06-30', amountCents: 25000, accountId: 1},
            {id: 13, direction: InvoiceDirection.INCOMING, status: InvoiceStatus.INBOX, counterpartyName: '',
                dueDate: null, amountCents: null, accountId: null},
        ],
    },
    categories: [
        {categoryId: 1, parentId: null, name: 'Mitgliedsbeiträge', incomeCents: 310000, expenseCents: 0},
        {categoryId: 2, parentId: null, name: 'Ausrüstung', incomeCents: 0, expenseCents: 68000},
        {categoryId: 3, parentId: 2, name: 'Stiefel', incomeCents: 0, expenseCents: 72000},
        {categoryId: 4, parentId: null, name: 'Sommerfest', incomeCents: 112000, expenseCents: 48000},
    ],
    budgets: [
        {id: 2, categoryId: 2, categoryName: 'Ausrüstung', name: '', accountName: null, spending: side(250000, 65000, 140000),
            income: side(0, 0, 0), yearStart: '2026-01-01', yearEnd: '2027-01-01'},
        {id: 5, categoryId: 4, categoryName: 'Sommerfest', name: 'Sommerfest', accountName: 'Girokonto Förderverein',
            spending: side(150000, 0, 48000), income: side(90000, 0, 30000), yearStart: '2026-01-01', yearEnd: '2027-01-01'},
    ],
}

/** What a keeper of the books may do with a reimbursement of somebody else in each state, as the samples show it. */
const SAMPLE_REIMBURSEMENT_ACTIONS: Partial<Record<ReimbursementStatus, ReimbursementAction[]>> = {
    [ReimbursementStatus.ASSIGNED]: [ReimbursementAction.APPROVE, ReimbursementAction.RETURN, ReimbursementAction.REJECT],
    [ReimbursementStatus.APPROVED]: [ReimbursementAction.PAY, ReimbursementAction.REJECT],
}

function reimbursement(id: number, status: ReimbursementStatus, description: string, amountCents: number, parts: Partial<FinanceReimbursement> = {}): FinanceReimbursement {
    return {
        id, stationId: STATION, memberId: 7, memberName: 'Paul Becker', description, amountCents, status, rejectReason: '',
        invoiceId: 10 + id, accountId: 2, fundId: 2, assignedAt: CREATED, categoryId: 3, paidOn: null, bookingId: null, bookingYear: null, bookingNumber: null, bookingReference: null,
        fileName: 'beleg.jpg', mimeType: 'image/jpeg', createdAt: CREATED, updatedAt: CREATED,
        paidCents: status === ReimbursementStatus.PAID ? amountCents : 0, partnerAccountId: null, partnerId: null, remoteState: null, formerPartner: false, originPartnerId: null, originRef: null,
        eventId: null, eventName: null, budgetHint: null, sorts: false, handles: true, actions: SAMPLE_REIMBURSEMENT_ACTIONS[status] ?? [], ...parts,
    }
}

/**
 * A member's drinks for a drill waiting to be sorted, batteries assigned and waiting for approval, gloves approved, a
 * first aid kit paid, and a doubled receipt rejected.
 */
export const SAMPLE_REIMBURSEMENTS: readonly FinanceReimbursement[] = [
    reimbursement(1, ReimbursementStatus.SUBMITTED, 'Getränke Übung 12. Juni', 4590, {accountId: null, fundId: null, assignedAt: null, sorts: true, handles: false}),
    reimbursement(5, ReimbursementStatus.ASSIGNED, 'Batterien Funkgeräte', 1290),
    reimbursement(2, ReimbursementStatus.APPROVED, 'Arbeitshandschuhe', 2380),
    reimbursement(3, ReimbursementStatus.PAID, 'Verbandkasten', 3199, {paidOn: '2026-05-04', bookingYear: 2026, bookingNumber: 12, bookingReference: '2026-0012'}),
    reimbursement(4, ReimbursementStatus.REJECTED, 'Getränke Übung 12. Juni', 4590, {invoiceId: null, rejectReason: 'Schon einmal eingereicht'}),
]

/** The summer camp, a fee asked once, paid into the current account, with a different amount for the members of one group. */
export const SAMPLE_DUES_PLANS: readonly FinanceDuesPlan[] = [
    {
        id: 3, stationId: STATION, accountId: 1, fundId: 1, categoryId: 1, name: 'Zeltlager 2026', year: 2026, amountCents: 8000, dueOn: '2026-06-30', membersRaise: false, sourceEventId: null, sourceEventDate: null,
        rates: [{groupId: 1, tagId: null, amountCents: 6000}], entryCount: 4, openCount: 1, paidCount: 3, missingCents: 8000, paidCents: 22000,
        createdAt: CREATED, updatedAt: CREATED, partnerAccountId: null, partnerCategoryId: null, feeId: null, overdueSentAt: null, requestedFrom: null, requestedSentAt: null, sourceGroupId: null,
    },
]

/** The membership fee, asked every year in the middle of January and due at the end of March, with its last two years. */
export const SAMPLE_DUES_FEES: readonly FinanceDuesFee[] = [
    {
        id: 1, stationId: STATION, accountId: 1, fundId: 1, categoryId: 1, partnerAccountId: null, partnerCategoryId: null, name: 'Mitgliedsbeitrag', amountCents: 6000,
        requestMonth: 1, requestDay: 15, dueMonth: 3, dueDay: 31, firstYear: 2025, joinRule: DuesJoinRule.DUE_DATE_CUTS_OFF, membersRaise: true, active: true,
        reactivatedOn: null,
        rates: [{groupId: 1, tagId: null, amountCents: 2400}, {groupId: null, tagId: 1, amountCents: 3000}],
        payers: {userTypes: [], groupIds: [], tagIds: [], memberIds: [], mode: RestrictionMode.AND},
        periods: [
            {planId: 1, year: 2026, dueOn: '2026-03-31', entryCount: 5, openCount: 2, paidCount: 3, missingCents: 10000, paidCents: 10400},
            {planId: 2, year: 2025, dueOn: '2025-03-31', entryCount: 5, openCount: 0, paidCount: 5, missingCents: 0, paidCents: 26400},
        ],
        createdAt: CREATED, updatedAt: CREATED,
    },
]

/** This year's period of the membership fee, as its page shows it, reminded the day after it fell due. */
export const SAMPLE_DUES_PERIOD: FinanceDuesPlan = {
    id: 1, stationId: STATION, accountId: 1, fundId: 1, categoryId: 1, name: 'Mitgliedsbeitrag 2026', year: 2026, amountCents: 6000, dueOn: '2026-03-31', membersRaise: true,
    sourceEventId: null, sourceEventDate: null, rates: [{groupId: 1, tagId: null, amountCents: 2400}], entryCount: 5, openCount: 2, paidCount: 3, missingCents: 10000,
    paidCents: 10400, createdAt: CREATED, updatedAt: CREATED, partnerAccountId: null, partnerCategoryId: null, feeId: 1, overdueSentAt: '2026-04-01T06:00:00Z', requestedFrom: null, requestedSentAt: null, sourceGroupId: null,
}

/** References as the dues of the samples carry them, each with a fitting check character. */
const SAMPLE_REFERENCES = ['B7K3F9Q', 'B4MX2PH', 'B8HR5TY', 'B2WD6NH', 'B9QA3K5', 'B5TC7JV', 'B3NE8VM']

/** What a keeper of the books may do with dues in each state, as the samples show it. */
const SAMPLE_DUES_ACTIONS: Partial<Record<DuesStatus, DuesEntryAction[]>> = {
    [DuesStatus.OPEN]: [DuesEntryAction.PAY, DuesEntryAction.ISSUE_INVOICE, DuesEntryAction.CHANGE_AMOUNT, DuesEntryAction.RELEASE],
    [DuesStatus.WAIVED]: [DuesEntryAction.REOPEN],
}

function dues(id: number, memberName: string, status: DuesStatus, amountCents: number, paidCents: number, parts: Partial<FinanceDuesEntry> = {}): FinanceDuesEntry {
    return {
        id, planId: 1, stationId: STATION, memberId: id, memberName, amountCents, minimumCents: amountCents, reference: SAMPLE_REFERENCES[id % SAMPLE_REFERENCES.length] ?? 'B7K3F9Q', paidCents, status, waiveReason: '', unregistered: false, amountSet: false,
        planName: 'Mitgliedsbeitrag 2026', year: 2026, dueOn: '2026-03-31', accountId: 1, fundId: 1, sourceEventId: null, sourceEventDate: null, documentId: null, documentReference: null, createdAt: CREATED, updatedAt: CREATED, partnerAccountId: null, leftOn: null, claimId: 100 + id, actions: SAMPLE_DUES_ACTIONS[status] ?? [], requestedFrom: null, reportedPaidAt: null, sourceGroupId: null, ...parts,
    }
}

/** Two members paid, one paid half and is overdue, one open in full, and an honorary member let go. */
export const SAMPLE_DUES_ENTRIES: readonly FinanceDuesEntry[] = [
    dues(1, 'Anna Schmidt', DuesStatus.PAID, 6000, 6000),
    dues(2, 'Paul Becker', DuesStatus.OPEN, 6000, 2000),
    dues(3, 'Lena Wolf', DuesStatus.PAID, 2400, 2400),
    dues(4, 'Jonas Klein', DuesStatus.OPEN, 6000, 0),
    dues(5, 'Erika Braun', DuesStatus.WAIVED, 6000, 0, {waiveReason: 'Ehrenmitglied'}),
]

/** This year's dues of the membership fee, the member who paid half no longer among its payers since May. */
export const SAMPLE_PERIOD_ENTRIES: readonly FinanceDuesEntry[] = SAMPLE_DUES_ENTRIES.map(entry => entry.id === 2 ? {...entry, leftOn: '2026-05-02'} : entry)

/** A member's dues as they read them: this year's still partly open, last year's paid. */
export const SAMPLE_OWN_DUES: readonly FinanceOwnDues[] = [
    {entry: dues(2, 'Paul Becker', DuesStatus.OPEN, 6000, 2000), payee: 'Förderverein der Feuerwehr Musterstadt e.V.', iban: 'DE89370400440532013000', bic: null,
        purpose: 'B8HR5TY Mitgliedsbeitrag 2026 Paul Becker', minimumCents: 6000, mayRaise: true, ward: false,
        invoice: {documentId: 31, reference: 'RE-2026-0031'}},
    {entry: dues(6, 'Paul Becker', DuesStatus.PAID, 6000, 6000, {planName: 'Mitgliedsbeitrag 2025', year: 2025, dueOn: '2025-03-31'}),
        payee: 'Förderverein der Feuerwehr Musterstadt e.V.', iban: 'DE89370400440532013000', bic: null, purpose: 'B3NE8VM Mitgliedsbeitrag 2025 Paul Becker',
        minimumCents: 6000, mayRaise: false, ward: false, invoice: null},
]

function ownReceipt(id: number, reference: string, amountCents: number, donationYear: number, issuedOn: string): FinanceOwnReceipt {
    return {id, reference, amountCents, donationYear, issuedOn, holderId: 1, kind: FinanceDocumentKind.COLLECTIVE_RECEIPT}
}

/**
 * A member's donations as they read them: this year their own and their daughter's, partly confirmed, and last
 * year's own, confirmed in full.
 */
export const SAMPLE_OWN_DONATIONS: FinanceOwnDonations = {
    addressFields: ['Straße', 'Ort'],
    missingAddressFields: [],
    years: [
        {holderId: 1, holderName: 'Förderverein der Feuerwehr Musterstadt e.V.', year: 2026, totalCents: 17500, unconfirmedCents: 7500,
            shares: [
                {memberId: 1, name: 'Paul Becker', ward: false, totalCents: 15000, unconfirmedCents: 5000},
                {memberId: 2, name: 'Mia Becker', ward: true, totalCents: 2500, unconfirmedCents: 2500},
            ],
            receipts: [ownReceipt(1, 'SP-2026-0004', 10000, 2026, '2026-05-12')], canIssue: true, blocker: null},
        {holderId: 1, holderName: 'Förderverein der Feuerwehr Musterstadt e.V.', year: 2025, totalCents: 12000, unconfirmedCents: 0,
            shares: [{memberId: 1, name: 'Paul Becker', ward: false, totalCents: 12000, unconfirmedCents: 0}],
            receipts: [ownReceipt(2, 'SP-2025-0011', 12000, 2025, '2026-01-20')], canIssue: false, blocker: FinanceReceiptBlocker.NOTHING_TO_CONFIRM},
    ],
}

/** The text fields of the sample profile, which the address on a receipt is read from. */
export const SAMPLE_ADDRESS_FIELDS = [{id: 1, name: 'Straße'}, {id: 2, name: 'Ort'}, {id: 3, name: 'Telefon'}]

/** Last year of the sample account, over and ready to be closed. */
export const SAMPLE_YEAR_STATE: FinanceYearState = {
    year: 2025, start: '2025-01-01', end: '2026-01-01', over: true, closed: false, closedAt: null, closedBy: null,
    countedCents: null, closingCents: 381240, inboxInvoices: 0, earlierOpenYear: null, laterClosed: false, reopenings: [],
}

function statementLine(
    id: number, day: string, amountCents: number, name: string, purpose: string, parts: Partial<FinanceStatementLineView['line']> = {},
): FinanceStatementLineView['line'] {
    return {
        id, statementId: 1, accountId: 1, position: id, bookedOn: day, amountCents, purpose, counterpartyName: name,
        counterpartyIban: null, bankReference: '', fingerprint: '', outcome: null, bookingId: null, byReference: false, ...parts,
    }
}

const NO_SUGGESTION = {
    claimId: null, claimLabel: null, bookingId: null, bookingYear: null, bookingNumber: null, bookingReference: null, categoryId: null,
    counterpartyId: null, memberId: null, counterpartyName: '', byReference: false, fundId: null,
} as const

const NOTHING_PAID = {claimId: null, duesEntryId: null, invoiceId: null, bookingYear: null, duesPlanId: null} as const

/** The open claim of the outfitter's invoice, which the statement review offers to its transfer. */
export const SAMPLE_STATEMENT_CLAIMS: readonly StatementClaim[] = [
    {claimId: 2, invoiceId: 2, duesEntryId: null, direction: ClaimDirection.PAYABLE, label: '2026-117', partyName: 'Feuerwehrbedarf Müller GmbH',
        reference: null, openCents: 59990, dueOn: '2026-06-03'},
]

/**
 * A statement under review: the open invoice of the outfitter paid by its transfer, a cash deposit already
 * booked by hand, a donation from an address book entry with the category of its last booking, a bank fee
 * without a category yet, and an interest line left out before.
 */
export const SAMPLE_STATEMENT_LINES: readonly FinanceStatementLineView[] = [
    {line: statementLine(1, '2026-06-02', -59990, 'Feuerwehrbedarf Müller GmbH', 'Rechnung 2026-117'),
        suggestion: {...NO_SUGGESTION, action: StatementAction.SETTLE, claimId: 2, claimLabel: '2026-117', categoryId: 3,
            counterpartyId: 1, counterpartyName: 'Feuerwehrbedarf Müller GmbH'}, ...NOTHING_PAID},
    {line: statementLine(2, '2026-06-03', 30000, 'Kasse Getränke', 'Einzahlung Wechselgeld'),
        suggestion: {...NO_SUGGESTION, action: StatementAction.LINK, bookingId: 5, bookingYear: 2026, bookingNumber: 5, bookingReference: '2026-0005',
            counterpartyName: 'Kasse Getränke'}, ...NOTHING_PAID},
    {line: statementLine(3, '2026-06-05', 5000, 'Autohaus Lange', 'Spende Jugendfeuerwehr', {counterpartyIban: 'DE02120300000000202051'}),
        suggestion: {...NO_SUGGESTION, action: StatementAction.BOOK, categoryId: 1, counterpartyId: 2, counterpartyName: 'Autohaus Lange'}, ...NOTHING_PAID},
    {line: statementLine(4, '2026-06-30', -790, 'Sparkasse', 'Kontoführung Juni'),
        suggestion: {...NO_SUGGESTION, action: StatementAction.BOOK, counterpartyName: 'Sparkasse'}, ...NOTHING_PAID},
    {line: statementLine(5, '2026-06-30', 12, 'Sparkasse', 'Zinsen', {outcome: StatementOutcome.IGNORED}), suggestion: null, ...NOTHING_PAID},
    {line: statementLine(6, '2026-06-08', 3000, 'Petra Becker', 'B7K3F9Q Jahresbeitrag 2026 Mia Becker',
        {outcome: StatementOutcome.SETTLED, bookingId: 41, byReference: true}), suggestion: null, claimId: 7, duesEntryId: 1, invoiceId: null,
        bookingYear: 2026, duesPlanId: 1},
]

function financeDocument(id: number, kind: FinanceDocumentKind, reference: string, recipientName: string, amountCents: number, parts: Partial<FinanceDocument> = {}): FinanceDocument {
    return {
        id, stationId: STATION, holderId: 1, kind, year: 2026, number: id, reference, documentId: 100 + id, invoiceId: null, invoiceStatus: null,
        accountId: null, memberId: null, counterpartyId: null, recipientName, recipientAddress: '', recipientEmail: '', amountCents,
        issuedOn: '2026-06-01', purpose: '', fileName: `${reference}.pdf`, lastSentTo: null, lastSentAt: null, createdAt: CREATED, bookings: [], ...parts,
    }
}

/** An invoice for hiring the hall waiting for payment and mailed, a donation receipt, and a collective receipt for last year. */
export const SAMPLE_DOCUMENTS: readonly FinanceDocument[] = [
    financeDocument(2, FinanceDocumentKind.DONATION_RECEIPT, 'SP-2026-0007', 'Bäckerei Korn', 25000, {
        lastSentTo: 'info@baeckerei-korn.example', lastSentAt: '2026-06-01T10:00:00Z',
        bookings: [{id: 23, accountId: 1, year: 2026, reference: '2026-0023'}],
    }),
    financeDocument(3, FinanceDocumentKind.COLLECTIVE_RECEIPT, 'SP-2026-0001', 'Paul Becker', 12000, {issuedOn: '2026-01-20'}),
]

/** The positions of an invoice for renting the hall to a club, one taxed at 19 % and one at 7 %. */
export const SAMPLE_INVOICE_POSITIONS: readonly FinanceInvoicePosition[] = [
    {text: 'Saalmiete Gerätehaus', quantity: 2.5, unit: 'Tag', unitPriceCents: 4000, vatRate: 19},
    {text: 'Getränke', quantity: 12, unit: 'Kiste', unitPriceCents: 1450, vatRate: 7},
]

/** One claim of a member as the finance panel lists it, without payments or actions. */
function partyClaim(claimId: number, label: string, state: ClaimState, paidCents: number, dueOn: string): ClaimView {
    return {
        claimId, kind: ClaimKind.DUES, invoiceId: null, duesEntryId: 70 + claimId, duesPlanId: 1, direction: ClaimDirection.RECEIVABLE,
        accountId: 1, fundId: 1, label, partyName: 'Paul Becker', memberId: 2, counterpartyId: null, reference: null, purpose: '',
        amountCents: 6000, paidCents, dueOn, state, payments: [], actions: [],
    }
}

/** A member's claims in their finance panel: this year's membership fee partly paid, last year's settled. */
export const SAMPLE_PARTY_CLAIMS: readonly ClaimView[] = [
    partyClaim(1, 'Mitgliedsbeitrag 2026', ClaimState.OPEN, 2000, '2026-03-31'),
    partyClaim(2, 'Mitgliedsbeitrag 2025', ClaimState.SETTLED, 6000, '2025-03-31'),
]

/** The latest bookings naming the equipment dealer of the address book. */
export const SAMPLE_PARTY_BOOKINGS: readonly FinancePartyBooking[] = [
    {id: 21, accountId: 1, fundId: 1, accountName: 'Girokonto', year: 2026, reference: '2026-0021', bookedOn: '2026-04-14', amountCents: -48990, purpose: 'Atemschutzmasken'},
    {id: 9, accountId: 1, fundId: 1, accountName: 'Girokonto', year: 2026, reference: '2026-0009', bookedOn: '2026-02-03', amountCents: -12500, purpose: 'Handschuhe'},
]
