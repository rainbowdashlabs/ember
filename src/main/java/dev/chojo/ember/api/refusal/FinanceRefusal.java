/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.api.refusal;

import io.javalin.http.HttpStatus;

/**
 * The named refusals of {@link Refusal.Area#FINANCE}: holders, accounts, bookings and invoices.
 *
 * <p>A new refusal of this area goes at the end with the next free number, which is one above
 * the highest number here and in {@link RetiredRefusals}.
 */
public enum FinanceRefusal implements Refusal {
    /** A holder that is not at this station, or not at all. */
    HOLDER_NOT_HERE(1, HttpStatus.NOT_FOUND, "That holder is not here"),

    /** A holder saved without a name. */
    HOLDER_NAME_MISSING(2, HttpStatus.BAD_REQUEST, "A holder needs a name"),

    /** A holder removed while accounts still belong to it. */
    HOLDER_STILL_HOLDS_ACCOUNTS(3, HttpStatus.CONFLICT, "Accounts still belong to this holder, so it was not removed"),

    /** An account that is not at this station, or that the reader may not see. */
    ACCOUNT_NOT_HERE(4, HttpStatus.NOT_FOUND, "That account is not here"),

    /** An account saved without a name. */
    ACCOUNT_NAME_MISSING(5, HttpStatus.BAD_REQUEST, "An account needs a name"),

    /** An account given a holder of another station, or one that does not exist. */
    ACCOUNT_HOLDER_NOT_HERE(6, HttpStatus.BAD_REQUEST, "The holder chosen for the account is not here"),

    /** An IBAN that is not one, or whose check digits do not fit. */
    IBAN_NOT_VALID(7, HttpStatus.BAD_REQUEST, "That is not a valid IBAN"),

    /** Bookkeepers or viewers naming a group, tag or member of another station. */
    ACCOUNT_AUDIENCE_ELSEWHERE(
            8, HttpStatus.BAD_REQUEST, "The people chosen for the account are not all of this station"),

    /** A booking or payment on an account the reader only reads. */
    ACCOUNT_NOT_BOOKED_BY_YOU(9, HttpStatus.FORBIDDEN, "You read this account but do not keep its books"),

    /** An account saved without saying what kind of account it is. */
    ACCOUNT_KIND_MISSING(10, HttpStatus.BAD_REQUEST, "An account needs a kind"),

    /** A category that is not at this station, or not at all. */
    CATEGORY_NOT_HERE(11, HttpStatus.NOT_FOUND, "That category is not here"),

    /** A category saved without a name. */
    CATEGORY_NAME_MISSING(12, HttpStatus.BAD_REQUEST, "A category needs a name"),

    /** A category named like another one below the same parent. */
    CATEGORY_NAME_TAKEN(13, HttpStatus.CONFLICT, "A category of that name is already there"),

    /** A category placed below a category of another station, or one that does not exist. */
    CATEGORY_PARENT_NOT_HERE(14, HttpStatus.BAD_REQUEST, "The category chosen above it is not here"),

    /** A category placed more than one level deep, or below itself. */
    CATEGORY_TOO_DEEP(15, HttpStatus.BAD_REQUEST, "Categories go one level deep, so this one cannot sit there"),

    /** A category removed while categories still sit below it. */
    CATEGORY_HAS_CHILDREN(16, HttpStatus.CONFLICT, "Categories still sit below this one, so it was not removed"),

    /** A financial year set to start in a month that does not exist. */
    YEAR_START_MONTH_INVALID(17, HttpStatus.BAD_REQUEST, "The financial year has to start in a month from 1 to 12"),

    /** A budget that is not at this station, or not at all. */
    BUDGET_NOT_HERE(18, HttpStatus.NOT_FOUND, "That budget is not here"),

    /** A budget without the financial year it is for, or with one before 2000 or more than ten years ahead. */
    BUDGET_YEAR_INVALID(19, HttpStatus.BAD_REQUEST, "A budget needs a financial year from 2000 up to ten years ahead"),

    /** A budget planned with a negative amount. */
    BUDGET_AMOUNT_NEGATIVE(20, HttpStatus.BAD_REQUEST, "A budget cannot be below zero"),

    /** A budget planned for an account of another station, or one that does not exist. */
    BUDGET_ACCOUNT_NOT_HERE(21, HttpStatus.BAD_REQUEST, "The account chosen for the budget is not here"),

    /** A category saved without saying which money it takes. */
    CATEGORY_DIRECTION_MISSING(22, HttpStatus.BAD_REQUEST, "A category needs a direction"),

    /** A part of a budget that is not at this station, or not at all. */
    BUDGET_PARENT_NOT_HERE(23, HttpStatus.BAD_REQUEST, "The budget this one is meant to be a part of is not here"),

    /** A part whose category or account lies outside the budget it is split from. */
    BUDGET_PART_OUTSIDE_FRAME(
            24,
            HttpStatus.BAD_REQUEST,
            "A part takes the category of its budget or one below it, and the account of its budget if it has one"),

    /** A budget split into parts moved to another category, account or year. */
    BUDGET_HAS_PARTS(
            25,
            HttpStatus.CONFLICT,
            "This budget is split into parts, so its category, account and year stay as they are"),

    /** A budget changed by somebody who neither manages finances nor owns a budget above it. */
    BUDGET_NOT_YOURS(26, HttpStatus.FORBIDDEN, "This budget is not yours to change"),

    /** Parts set aside by an owner that would take more than their budget holds. */
    BUDGET_PARTS_EXCEED(27, HttpStatus.CONFLICT, "The parts would take more than the budget holds"),

    /** Owners naming a group, tag or member of another station. */
    BUDGET_OWNERS_ELSEWHERE(28, HttpStatus.BAD_REQUEST, "The owners chosen for the budget are not all of this station"),

    /** A category moved away from the category above it while parts of a budget there use it. */
    CATEGORY_USED_BY_PARTS(
            29,
            HttpStatus.CONFLICT,
            "Parts of a budget of the category above use this category, so it stays where it is"),

    /** A part put on an account its owner does not read. */
    BUDGET_ACCOUNT_NOT_YOURS(30, HttpStatus.FORBIDDEN, "A part can only go on an account you read"),

    /** A counterparty that is not at this station, or not at all. */
    COUNTERPARTY_NOT_HERE(31, HttpStatus.NOT_FOUND, "That entry of the address book is not here"),

    /** A counterparty saved without a name. */
    COUNTERPARTY_NAME_MISSING(32, HttpStatus.BAD_REQUEST, "An entry of the address book needs a name"),

    /** A payment code asked for somebody whose IBAN is not known. */
    PAYEE_WITHOUT_IBAN(33, HttpStatus.BAD_REQUEST, "No IBAN is known for the payee, so there is no payment code"),

    /** Bank details saved without the name the account is held in. */
    BANK_HOLDER_MISSING(34, HttpStatus.BAD_REQUEST, "The bank details need the name the account is held in"),

    /** A member that is not at this station. */
    MEMBER_NOT_HERE(35, HttpStatus.NOT_FOUND, Sentences.MEMBER_NOT_HERE),

    /** A payment code asked for with an amount of zero or less. */
    PAYMENT_AMOUNT_NOT_POSITIVE(36, HttpStatus.BAD_REQUEST, "A payment needs an amount above zero"),

    /** A payment code that could not be drawn. */
    PAYMENT_CODE_NOT_DRAWN(37, HttpStatus.INTERNAL_SERVER_ERROR, "The payment code could not be drawn"),

    /** The address book or bank details asked for by somebody who keeps no account's books. */
    KEEPS_NO_BOOKS(38, HttpStatus.FORBIDDEN, "This is for the people who keep the books of an account"),

    /** A name or account holder longer than any bank takes. */
    FINANCE_TEXT_TOO_LONG(39, HttpStatus.BAD_REQUEST, "That name is longer than a bank takes"),

    /** A BIC that is not shaped like one. */
    BIC_NOT_VALID(40, HttpStatus.BAD_REQUEST, "That is not a valid BIC"),

    /** A payment code asked for with more than a transfer can carry. */
    PAYMENT_AMOUNT_TOO_HIGH(41, HttpStatus.BAD_REQUEST, "That amount is more than a transfer can carry"),

    /** A booking that is not on an account the reader reads, or not at all. */
    BOOKING_NOT_HERE(42, HttpStatus.NOT_FOUND, "That booking is not here"),

    /** A booking of nothing. */
    BOOKING_AMOUNT_ZERO(43, HttpStatus.BAD_REQUEST, "A booking needs an amount other than zero"),

    /** A booking without the day the money moved. */
    BOOKING_DATE_MISSING(44, HttpStatus.BAD_REQUEST, "A booking needs the day the money moved"),

    /** A booking without a category for what the money was for. */
    BOOKING_CATEGORY_MISSING(45, HttpStatus.BAD_REQUEST, "A booking needs a category"),

    /** Income booked on a category for spending, or the other way round. */
    BOOKING_CATEGORY_DIRECTION(46, HttpStatus.BAD_REQUEST, "That category takes money in the other direction"),

    /** A new booking on a category that is archived. */
    BOOKING_CATEGORY_ARCHIVED(47, HttpStatus.BAD_REQUEST, "That category is archived and takes no new bookings"),

    /** A new booking on an account that is archived. */
    ACCOUNT_ARCHIVED(48, HttpStatus.BAD_REQUEST, "That account is archived and takes no new bookings"),

    /** A booking in, or out of, a financial year that is closed or lies before one that is. */
    YEAR_CLOSED(
            49,
            HttpStatus.CONFLICT,
            "That financial year is closed, or lies before a closed one, and takes no changes"),

    /** A booking before the day an account's books start. */
    BOOKING_BEFORE_OPENING(50, HttpStatus.BAD_REQUEST, "The account's books start later than that day"),

    /** A booking naming both an address book entry and a member. */
    BOOKING_TWO_PAYEES(
            51, HttpStatus.BAD_REQUEST, "A booking names an entry of the address book or a member, not both"),

    /** A transfer from an account to itself. */
    TRANSFER_SAME_ACCOUNT(52, HttpStatus.BAD_REQUEST, "A transfer needs two different accounts"),

    /** A transfer of nothing, or of less than nothing. */
    TRANSFER_AMOUNT_NOT_POSITIVE(53, HttpStatus.BAD_REQUEST, "A transfer needs an amount above zero"),

    /** A category removed while bookings use it. */
    CATEGORY_IN_USE(54, HttpStatus.CONFLICT, "Bookings use this category, so it was not removed; archive it instead"),

    /** The financial year moved to another month while bookings are numbered by it. */
    YEAR_START_LOCKED(
            55, HttpStatus.CONFLICT, "Bookings are numbered by the financial year, so its start stays as it is"),

    /** A transfer changed as if it were a booking of its own. */
    BOOKING_IS_TRANSFER(56, HttpStatus.BAD_REQUEST, "That booking is part of a transfer; change the transfer instead"),

    /** A purpose longer than a statement shows. */
    BOOKING_PURPOSE_TOO_LONG(57, HttpStatus.BAD_REQUEST, "That purpose is longer than a statement shows"),

    /** An opening day moved after bookings already made, or past a closed year. */
    OPENING_AFTER_BOOKINGS(
            58, HttpStatus.CONFLICT, "Bookings or a closed year lie before that day, so the books cannot start later"),

    /** A financial year asked for that is not a year. */
    FINANCIAL_YEAR_INVALID(59, HttpStatus.BAD_REQUEST, "That is not a financial year"),

    /** An account removed while bookings or a closed year are recorded on it. */
    ACCOUNT_HAS_RECORDS(
            60,
            HttpStatus.CONFLICT,
            "Bookings are recorded on this account, so it was not removed; archive it instead"),

    /** A booking or a start of the books on a day far outside any kept financial year. */
    BOOKING_DATE_OUT_OF_RANGE(61, HttpStatus.BAD_REQUEST, "That day lies outside the years the books are kept for"),

    /** A transfer changed through a booking that is not part of one. */
    BOOKING_NOT_A_TRANSFER(62, HttpStatus.BAD_REQUEST, "That booking is not part of a transfer"),

    /** An invoice that is not one the reader reads, or not at all. */
    INVOICE_NOT_HERE(63, HttpStatus.NOT_FOUND, "That invoice is not here"),

    /** An invoice put in or sorted by somebody who neither sets up the finances nor keeps any books. */
    INVOICE_NOT_YOURS(
            64, HttpStatus.FORBIDDEN, "Invoices are for the people who keep the books or set up the finances"),

    /** An invoice checked while its account, amount or category is still missing. */
    INVOICE_INCOMPLETE(65, HttpStatus.BAD_REQUEST, "The invoice needs an account, an amount and a category first"),

    /** An invoice whose category takes money in the other direction. */
    INVOICE_CATEGORY_DIRECTION(66, HttpStatus.BAD_REQUEST, "That category takes money in the other direction"),

    /** An invoice changed in a way its state does not allow, such as a paid one. */
    INVOICE_STATE_LOCKED(67, HttpStatus.CONFLICT, "The invoice is paid, so it stays as it is"),

    /** VAT entered that is larger than the invoice, or a rate beyond 100 percent. */
    INVOICE_VAT_INVALID(68, HttpStatus.BAD_REQUEST, "The VAT does not fit the invoice"),

    /** An invoice removed while the law asks it to be kept. */
    INVOICE_RETAINED(69, HttpStatus.CONFLICT, "The invoice is part of the books and has to be kept"),

    /** A category removed while invoices use it. */
    CATEGORY_USED_BY_INVOICES(
            70, HttpStatus.CONFLICT, "Invoices use this category, so it was not removed; archive it instead"),

    /** An invoice put in with a direction that is neither incoming nor outgoing. */
    INVOICE_DIRECTION_INVALID(71, HttpStatus.BAD_REQUEST, "An invoice is either incoming or outgoing"),

    /** An invoice entered with an amount of zero or less. */
    INVOICE_AMOUNT_NOT_POSITIVE(72, HttpStatus.BAD_REQUEST, "An invoice needs an amount above zero"),

    /** A booking changed or removed that paid an invoice; that happens through the invoice. */
    BOOKING_PAYS_INVOICE(
            73, HttpStatus.CONFLICT, "This booking paid an invoice; undo the payment on the invoice instead"),

    /** An invoice paid that is not open, or a payment undone on one that is not paid. */
    INVOICE_NOT_PAYABLE(
            74, HttpStatus.CONFLICT, "Only an open invoice is paid, and only a paid one has its payment undone"),

    /** A reimbursement that is not at this station, or one the reader may not see. */
    REIMBURSEMENT_NOT_HERE(75, HttpStatus.NOT_FOUND, "That reimbursement is not here"),

    /** A reimbursement filed without saying what the money was laid out for. */
    REIMBURSEMENT_DESCRIPTION_MISSING(
            76, HttpStatus.BAD_REQUEST, "A reimbursement needs to say what the money was laid out for"),

    /** A reimbursement changed, withdrawn, approved, rejected or paid in a state that does not allow it. */
    REIMBURSEMENT_STATE_LOCKED(
            77, HttpStatus.CONFLICT, "The reimbursement has moved on, so that is no longer possible"),

    /** A reimbursement rejected without a reason for the member. */
    REJECT_REASON_MISSING(78, HttpStatus.BAD_REQUEST, "A rejection needs a reason the member can read"),

    /**
     * The receipt of a reimbursement changed, approved, cancelled or removed as an invoice; that happens through the
     * reimbursement.
     */
    INVOICE_IS_RECEIPT(
            79,
            HttpStatus.CONFLICT,
            "This invoice is the receipt of a reimbursement and moves only through the reimbursement"),

    /** A reimbursement changed by somebody other than the member who filed it. */
    REIMBURSEMENT_NOT_YOURS(80, HttpStatus.FORBIDDEN, "Only the member who filed a reimbursement changes it"),

    /** A member approving, paying or rejecting their own reimbursement, which takes a second person. */
    REIMBURSEMENT_OWN(
            81,
            HttpStatus.FORBIDDEN,
            "Another person assigns, returns, approves, pays or rejects a reimbursement, not its member"),

    /** A dues plan that is not at this station, or not on an account the reader reads. */
    DUES_PLAN_NOT_HERE(82, HttpStatus.NOT_FOUND, "That dues plan is not here"),

    /** Dues that are not at this station, or that the reader may not see. */
    DUES_ENTRY_NOT_HERE(83, HttpStatus.NOT_FOUND, "Those dues are not here"),

    /** A dues plan saved without a name. */
    DUES_NAME_MISSING(84, HttpStatus.BAD_REQUEST, "A dues plan needs a name"),

    /** A dues plan saved without the day the dues are due. */
    DUES_DUE_DATE_MISSING(85, HttpStatus.BAD_REQUEST, "A dues plan needs a due date"),

    /** A dues plan or entry removed after something was paid on it. */
    DUES_HAVE_PAYMENTS(86, HttpStatus.CONFLICT, "Dues were paid on this, so it was not removed"),

    /** Dues paid or let go that are not open, or let go again. */
    DUES_NOT_OPEN(87, HttpStatus.CONFLICT, "Only open dues are paid or let go"),

    /** A payment of more than is still owed. */
    DUES_OVERPAID(88, HttpStatus.BAD_REQUEST, "That is more than is still owed"),

    /** Rates or members of a dues plan naming a group or member of another station. */
    DUES_PEOPLE_ELSEWHERE(
            89, HttpStatus.BAD_REQUEST, "The groups or members chosen for the dues are not all of this station"),

    /** A category removed that a dues plan books its payments on, or archived while that plan has open dues. */
    CATEGORY_USED_BY_DUES(90, HttpStatus.CONFLICT, "A dues plan books on this category, so it stays as it is"),

    /** A booking changed or removed that paid dues; that happens through the dues. */
    BOOKING_PAYS_DUES(91, HttpStatus.CONFLICT, "This booking paid dues; take the payment back at the dues instead"),

    /** Dues set to less than was already paid on them. */
    DUES_BELOW_PAID(92, HttpStatus.BAD_REQUEST, "That is less than was already paid on these dues"),

    /** A statement uploaded without a file. */
    STATEMENT_FILE_MISSING(100, HttpStatus.BAD_REQUEST, "Choose the statement file to read"),

    /** A statement file larger than a statement ever is. */
    STATEMENT_FILE_TOO_LARGE(101, HttpStatus.CONTENT_TOO_LARGE, "A statement file may be at most 5 MB"),

    /** A file that is neither a CAMT.053 statement nor a table of values. */
    STATEMENT_UNREADABLE(102, HttpStatus.BAD_REQUEST, "The file could not be read as a CAMT.053 or CSV statement"),

    /** A statement with more lines than one file is read with. */
    STATEMENT_TOO_MANY_LINES(103, HttpStatus.BAD_REQUEST, "A statement file may hold at most 5000 lines"),

    /** A CAMT.053 statement of an account with another IBAN. */
    STATEMENT_OTHER_ACCOUNT(104, HttpStatus.CONFLICT, "This statement belongs to an account with another IBAN"),

    /** A statement with money in another currency than the euro. */
    STATEMENT_CURRENCY(105, HttpStatus.BAD_REQUEST, "Only statements in euros are read"),

    /** A CSV statement whose columns fit no known layout and were not named. */
    STATEMENT_COLUMNS_UNKNOWN(
            106, HttpStatus.BAD_REQUEST, "The columns of this file are not known; name the columns to read"),

    /** A line of a CSV statement whose day or amount cannot be read; the detail names the line. */
    STATEMENT_ROW_UNREADABLE(107, HttpStatus.BAD_REQUEST, "The day or the amount of a line cannot be read"),

    /** A statement of another station, or one the caller does not keep the books for. */
    STATEMENT_NOT_HERE(108, HttpStatus.NOT_FOUND, "This statement is not here"),

    /** A statement changed once every line is confirmed. */
    STATEMENT_DONE(109, HttpStatus.CONFLICT, "Every line of this statement is confirmed already"),

    /** A decision for a line that is not open in the statement. */
    STATEMENT_LINE_NOT_OPEN(110, HttpStatus.CONFLICT, "A line of this decision is confirmed already or not part of it"),

    /** A decision that lacks what it needs. */
    STATEMENT_DECISION_INCOMPLETE(
            111,
            HttpStatus.BAD_REQUEST,
            "A line needs a category to be booked, a booking to be matched, an invoice or dues to be paid"),

    /** A line matched to a booking that does not fit it. */
    STATEMENT_BOOKING_MISMATCH(
            112,
            HttpStatus.CONFLICT,
            "The booking does not fit the line: it is on another account, over another amount, or matched already"),

    /** Named columns that cannot be read. */
    STATEMENT_MAPPING_INVALID(114, HttpStatus.BAD_REQUEST, "The named columns need at least the day and the amount"),

    /** A line paying dues that do not fit it. */
    STATEMENT_DUES_MISMATCH(
            115,
            HttpStatus.CONFLICT,
            "The dues do not fit the line: they are paid into another account or the line is no income"),

    /** A statement thrown away after some of its lines were confirmed, which keep it as their record. */
    STATEMENT_PARTLY_CONFIRMED(
            116,
            HttpStatus.CONFLICT,
            "Lines of this statement are confirmed already, so it is kept; leave out the rest instead"),

    /** A financial year closed a second time. */
    YEAR_ALREADY_CLOSED(120, HttpStatus.CONFLICT, "That financial year is closed already"),

    /** A financial year closed before its last day has passed. */
    YEAR_NOT_OVER(121, HttpStatus.CONFLICT, "That financial year has not ended yet, so it cannot be closed"),

    /** A financial year closed while an earlier year with bookings is still open; the detail is that year. */
    EARLIER_YEAR_OPEN(122, HttpStatus.CONFLICT, "An earlier financial year of this account is still open"),

    /** A financial year closed while invoices of it still wait in the inbox; the detail is how many. */
    YEAR_INBOX_NOT_EMPTY(
            123,
            HttpStatus.CONFLICT,
            "Invoices or reimbursement receipts of that year still wait in the inbox, so it cannot be closed"),

    /** A financial year closed with a counted balance the ledger does not show. */
    YEAR_BALANCE_DIFFERS(
            124,
            HttpStatus.CONFLICT,
            "The balance entered differs from what the bookings show, so the year was not closed"),

    /** A financial year reopened that is not closed. */
    YEAR_NOT_CLOSED(125, HttpStatus.CONFLICT, "That financial year is not closed"),

    /** A financial year reopened while a later year of the account is closed. */
    LATER_YEAR_CLOSED(
            126, HttpStatus.CONFLICT, "A later financial year of this account is closed; reopen that one first"),

    /** A financial year reopened without saying why. */
    REOPEN_REASON_MISSING(127, HttpStatus.BAD_REQUEST, "Reopening a year needs a reason"),

    /** The year report of an account could not be produced. */
    YEAR_REPORT_NOT_MADE(128, HttpStatus.INTERNAL_SERVER_ERROR, "The year report could not be produced"),

    /** The year report of an account was still being produced when the work was cut short. */
    YEAR_REPORT_INTERRUPTED(129, HttpStatus.INTERNAL_SERVER_ERROR, "The year report could not be produced"),

    /** A financial year closed without the balance counted at its end. */
    YEAR_COUNT_MISSING(130, HttpStatus.BAD_REQUEST, "Closing a year needs the balance counted at its end"),

    /** A financial year closed that ends before the account's books start. */
    YEAR_BEFORE_BOOKS(
            131,
            HttpStatus.CONFLICT,
            "That financial year ends before the account's books start, so there is nothing to close"),

    /** A template of an association made to draw invoices or donation receipts. */
    FINANCE_TEMPLATE_OF_ASSOCIATION(
            140, HttpStatus.BAD_REQUEST, "Only a station's own template draws invoices and donation receipts"),

    /** A template drawing invoices or donation receipts offered for self service or appointments. */
    FINANCE_TEMPLATE_FOR_MEMBERS(
            141,
            HttpStatus.BAD_REQUEST,
            "A template for invoices or donation receipts is not offered for self service or appointments"),

    /** A template's finance kind set or changed by somebody who does not set up the finances. */
    FINANCE_TEMPLATE_KIND_NOT_YOURS(
            142,
            HttpStatus.FORBIDDEN,
            "Only whoever sets up the finances makes a template draw invoices or donation receipts"),

    /** A template using the values of a finance document without drawing one. */
    FINANCE_VALUES_OUTSIDE(
            143, HttpStatus.BAD_REQUEST, "Only a template for invoices or donation receipts can use finance values"),

    /** An issued invoice or receipt that is not at this station, or that the reader may not see. */
    FINANCE_DOCUMENT_NOT_HERE(144, HttpStatus.NOT_FOUND, "That document is not here"),

    /** A finance document whose template uses values the document does not have. */
    FINANCE_DOCUMENT_INCOMPLETE(146, HttpStatus.BAD_REQUEST, "Values the template uses are missing"),

    /** A finance document issued to nobody. */
    FINANCE_RECIPIENT_MISSING(147, HttpStatus.BAD_REQUEST, "A document needs a recipient"),

    /** A donation receipt of a holder that has no exemption notice on record. */
    DONATION_RECEIPTS_NOT_ALLOWED(148, HttpStatus.BAD_REQUEST, "This holder issues no donation receipts"),

    /** A donation receipt for a booking that is no income in a category of donations. */
    BOOKING_NOT_A_DONATION(149, HttpStatus.BAD_REQUEST, "That booking is no donation"),

    /** A donation receipt for a donation another receipt already confirms. */
    DONATION_ALREADY_CONFIRMED(150, HttpStatus.CONFLICT, "A receipt already confirms that donation"),

    /** A collective receipt for a donor and year without a donation no receipt confirms yet. */
    NO_DONATIONS_TO_CONFIRM(
            151, HttpStatus.BAD_REQUEST, "There is no donation of theirs in that year that a receipt still lacks"),

    /** A booking changed or removed that a donation receipt confirms. */
    BOOKING_CONFIRMED_BY_RECEIPT(
            152, HttpStatus.CONFLICT, "A donation receipt confirms this booking, so it stays as it is"),

    /** An invoice issued for dues that already have one. */
    DUES_INVOICE_EXISTS(153, HttpStatus.CONFLICT, "An invoice was already issued for these dues"),

    /** A finance document mailed without an address. */
    FINANCE_MAIL_ADDRESS_MISSING(155, HttpStatus.BAD_REQUEST, "There is no e-mail address to send to"),

    /** A finance document mailed by a station that sends no mail. */
    STATION_SENDS_NO_MAIL(156, HttpStatus.CONFLICT, "The station sends no mail"),

    /** A holder removed that issued documents. */
    HOLDER_HAS_DOCUMENTS(157, HttpStatus.CONFLICT, "This holder issued documents, so it was not removed"),

    /** A category of spending marked as one of donations. */
    CATEGORY_DONATION_EXPENSE(158, HttpStatus.BAD_REQUEST, "A category of spending takes no donations"),

    /** An issued invoice changed, removed or taken back after it was cancelled; it can only be cancelled. */
    INVOICE_ISSUED(159, HttpStatus.CONFLICT, "An issued invoice stays as it was issued; it can only be cancelled"),

    /** A template drawing invoices or donation receipts changed, archived or removed by somebody who does not set up the finances. */
    FINANCE_TEMPLATE_LOCKED(
            160,
            HttpStatus.FORBIDDEN,
            "Only whoever sets up the finances changes a template for invoices or donation receipts"),

    /** A partner station asking for the finances while the pair does not share them. */
    FINANCE_NOT_SHARED(170, HttpStatus.FORBIDDEN, "This station shares no finances with your station"),

    /** An account a partner station asks for that is not shared with it. */
    SHARED_ACCOUNT_NOT_HERE(171, HttpStatus.NOT_FOUND, "This shared account is not here"),

    /** A partner station writing to an account shared with it to be read only. */
    SHARED_ACCOUNT_READ_ONLY(172, HttpStatus.FORBIDDEN, "This account is shared to be read, not to keep its books"),

    /** A file across federation above the limit files travel with. */
    PARTNER_FILE_TOO_LARGE(
            173, HttpStatus.CONTENT_TOO_LARGE, "A file shared with a partner station may be at most 10 MB"),

    /** A file across federation that is not readable. */
    PARTNER_FILE_UNREADABLE(174, HttpStatus.BAD_REQUEST, "The file could not be read"),

    /** The station keeping a shared account did not answer. */
    PARTNER_DID_NOT_ANSWER(
            175, HttpStatus.BAD_GATEWAY, "The station keeping this account did not answer; try again later"),

    /** An account shared with a partner station that is not a partner of the station. */
    SHARE_PARTNER_NOT_HERE(176, HttpStatus.NOT_FOUND, "This partner station is not here"),

    /** An account shared with a partner station the pair does not share finances with. */
    SHARE_CAPABILITY_OFF(177, HttpStatus.CONFLICT, "Switch on sharing the finances with this partner station first"),

    /** A budget given to the station by a partner that is not known here. */
    PARTNER_BUDGET_NOT_HERE(178, HttpStatus.NOT_FOUND, "This budget of a partner station is not here"),

    /**
     * An invoice a procurement is to name that is not an incoming invoice waiting for payment or paid, or that is the
     * receipt of a reimbursement.
     */
    INVOICE_NOT_LINKABLE(
            179,
            HttpStatus.CONFLICT,
            "A procurement can name only an incoming invoice that is open or paid and is no reimbursement receipt"),

    /** A budget planning neither spending nor income. */
    BUDGET_AMOUNT_EMPTY(180, HttpStatus.BAD_REQUEST, "A budget plans spending, income or both"),

    /** Spending planned on a category that only takes money in, or income on one that only pays out. */
    BUDGET_SIDE_NOT_FOR_CATEGORY(
            181, HttpStatus.BAD_REQUEST, "The category takes money one way only, so the budget plans only that side"),

    /** Budgets copied into a financial year that already has some. */
    BUDGET_YEAR_NOT_EMPTY(
            182, HttpStatus.CONFLICT, "This financial year already has budgets, so nothing is copied into it"),

    /** A category turned to take money one way only while budgets on it plan the other way. */
    CATEGORY_SIDE_USED_BY_BUDGETS(
            183,
            HttpStatus.CONFLICT,
            "Budgets on this category plan money the other way, so it keeps taking money that way"),

    /** A member setting their own dues under a plan that does not let members choose. */
    DUES_RAISE_NOT_OFFERED(184, HttpStatus.FORBIDDEN, "This plan does not let members set their own dues"),

    /** A member setting their own dues below what the plan asks of them. */
    DUES_BELOW_PLAN(185, HttpStatus.BAD_REQUEST, "Dues cannot go below the least the member owes"),

    /** A member setting their own dues while an invoice issued for them is open and keeps the old amount. */
    DUES_INVOICED(186, HttpStatus.CONFLICT, "These dues were invoiced, so their amount stays as invoiced"),

    /** A donation receipt naming as donor somebody who does not look after the member who donated. */
    RECEIPT_DONOR_NOT_GUARDIAN(
            187, HttpStatus.BAD_REQUEST, "Only a guardian of the member who donated is named in their place"),

    /** Asking a fee for an appointment without running appointments. */
    DUES_EVENT_NOT_RUN(188, HttpStatus.FORBIDDEN, "Only whoever runs appointments asks a fee for one"),

    /** A fee asked for an appointment that is not at this station. */
    DUES_EVENT_NOT_HERE(189, HttpStatus.NOT_FOUND, "That appointment is not here"),

    /** A fee asked for a date the appointment does not fall on, or for no date at all. */
    DUES_EVENT_DATE_INVALID(190, HttpStatus.BAD_REQUEST, "The appointment does not take place on that date"),

    /** A fund that is not part of the account named, or not there at all. */
    FUND_NOT_HERE(191, HttpStatus.NOT_FOUND, "That fund is not part of this account"),

    /** A new booking on a fund no longer in use. */
    FUND_ARCHIVED(192, HttpStatus.CONFLICT, "That fund is archived and takes no new bookings"),

    /** A fund without a name, or with the name of another fund of the same account. */
    FUND_NAME_INVALID(193, HttpStatus.BAD_REQUEST, "A fund needs a name no other fund of the account carries"),

    /** A fund with bookings, or the first fund of an account, removed. */
    FUND_IN_USE(194, HttpStatus.CONFLICT, "A fund with bookings, and the first fund of an account, stay"),

    /** Bookings moved between funds by someone who keeps the books of one fund only, or in a closed year. */
    FUND_MOVE_REFUSED(
            195,
            HttpStatus.FORBIDDEN,
            "Only whoever keeps the books of the whole account moves bookings between funds of an open year"),

    /** Something only a whole shared account takes, asked of a fund shared on its own. */
    SHARED_FUND_ONLY(
            198, HttpStatus.FORBIDDEN, "Only a fund of this account is shared, and this belongs to the whole account"),

    /** A payment a partner station expects that is not on this account, or not expected at all. */
    EXPECTED_PAYMENT_NOT_HERE(199, HttpStatus.NOT_FOUND, "A partner station collects no such dues on this account"),

    /** A booking that took a payment a partner station expects, which changes and goes with that payment only. */
    BOOKING_PAYS_EXPECTED(
            200,
            HttpStatus.CONFLICT,
            "This booking paid a partner station's dues; take the payment back in the statement review or at the partner station"),

    /** A sync of expected payments that names an entry or reference which cannot be expected. */
    EXPECTED_PAYMENT_INVALID(
            201, HttpStatus.BAD_REQUEST, "Dues of a partner station need a valid reference and an amount"),

    /** Dues collected on a partner's account whose partnership ended or whose account is no longer shared. */
    DUES_TARGET_GONE(
            202,
            HttpStatus.CONFLICT,
            "The partner account these dues are collected on is no longer shared with this station"),

    /** A partner station reported a payment for dues it does not collect for this station. */
    COLLECTED_PAYMENT_NOT_HERE(203, HttpStatus.NOT_FOUND, "Those dues are not collected on that partner's account"),

    /** An invoice for dues collected on a partner's account, whose holder belongs to the partner. */
    DUES_INVOICE_PARTNER(
            204, HttpStatus.CONFLICT, "Dues collected on a partner's account take no invoice from this station"),

    /** A fund's opening share larger than what the first fund of its account holds at the start. */
    FUND_SHARE_BEYOND_FIRST(
            205, HttpStatus.CONFLICT, "The first fund does not hold that much at the start of the books"),

    /** A profile field for addresses that is not one of the station's own text fields. */
    ADDRESS_FIELD_NOT_HERE(
            206, HttpStatus.BAD_REQUEST, "Addresses are read only from the station's own text profile fields"),

    /** A donation receipt a member draws themselves while no profile field is set for addresses. */
    ADDRESS_FIELDS_NOT_SET(
            208, HttpStatus.CONFLICT, "No profile field is set for the donor's address in the finance settings"),

    /** A donation receipt a member draws themselves while every profile field for the address is empty. */
    DONOR_ADDRESS_MISSING(
            209, HttpStatus.CONFLICT, "The profile holds no address yet; these fields need an answer first"),

    /** A rate of dues for no group and no tag, or for both at once. */
    DUES_RATE_ONE_GROUP_OR_TAG(211, HttpStatus.BAD_REQUEST, "A rate is for exactly one group or one tag"),

    /** A standing fee that is not at this station, or not on an account the reader reads. */
    DUES_FEE_NOT_HERE(212, HttpStatus.NOT_FOUND, "That fee is not here"),

    /** A request or due date of a standing fee on a day that not every year has, or on none at all. */
    DUES_FEE_DATE_INVALID(
            213, HttpStatus.BAD_REQUEST, "A fee's dates need a day every year has, so the 29th of February is out"),

    /** A standing fee due before the day each year it asks for its payments. */
    DUES_FEE_DUE_BEFORE_REQUEST(214, HttpStatus.BAD_REQUEST, "A fee falls due on or after the day it is requested"),

    /** A change of a standing fee that is archived. */
    DUES_FEE_ARCHIVED(215, HttpStatus.CONFLICT, "This fee is archived; take it back into use to change it"),

    /** A standing fee removed after it opened a period, which keeps it; archiving it stops it instead. */
    DUES_FEE_HAS_PERIODS(
            216, HttpStatus.CONFLICT, "This fee has opened a period, so it stays; archive it to stop it instead"),

    /** A change of the year of a standing fee's period, which would let the fee open that year again. */
    DUES_PERIOD_YEAR_FIXED(217, HttpStatus.CONFLICT, "A period of a standing fee keeps its year"),

    /** A period of a standing fee removed, which would let the fee open it again. */
    DUES_PERIOD_STAYS(
            218, HttpStatus.CONFLICT, "A period of a standing fee stays; let single dues go instead of removing it"),

    /** A standing fee starting in a year gone, or later than the next year. */
    DUES_FEE_FIRST_YEAR_OUT_OF_RANGE(219, HttpStatus.BAD_REQUEST, "A fee starts in this year or the next"),

    /** A change of the first year of a standing fee that opened a period already. */
    DUES_FEE_FIRST_YEAR_FIXED(220, HttpStatus.CONFLICT, "A fee that opened a period keeps its first year"),

    /** Members added to or removed from a period of a standing fee by hand, whose payers decide who owes. */
    DUES_PERIOD_PAYERS_FROM_FEE(
            221,
            HttpStatus.CONFLICT,
            "Who owes under a period follows the fee's payers; change them there, or let a member's dues go"),

    /** An assessment period of an exemption notice with one year only, or a last year before the first. */
    EXEMPTION_PERIOD_INVALID(
            222,
            HttpStatus.BAD_REQUEST,
            "An assessment period needs a first and a last year, the last not before the first"),

    /**
     * A donation receipt of a holder whose notice is older than its kind allows on the day of issue: five years, three
     * for a finding under § 60a AO.
     */
    EXEMPTION_NOTICE_EXPIRED(
            223,
            HttpStatus.CONFLICT,
            "The holder's notice is older than allowed (five years, three for a finding under § 60a AO); "
                    + "receipts need a newer one"),

    /** A holder with a notice date but no kind of notice. */
    EXEMPTION_KIND_MISSING(224, HttpStatus.BAD_REQUEST, "A notice date needs the kind of notice it belongs to"),

    /** An assessment period on a finding under § 60a AO, which covers none. */
    EXEMPTION_PERIOD_NOT_FOR_FINDING(
            225, HttpStatus.BAD_REQUEST, "A finding under § 60a AO covers no assessment period"),

    /** A template in use given a finance kind another template of the station in use already draws. */
    FINANCE_TEMPLATE_KIND_TAKEN(
            226,
            HttpStatus.CONFLICT,
            "Another template in use already draws this kind of document; archive that one first"),

    /** An invoice issued while the station has no invoice template in use. */
    INVOICE_TEMPLATE_MISSING(227, HttpStatus.CONFLICT, "No template for invoices is set up"),

    /** A donation receipt issued while the station has no donation receipt template in use. */
    DONATION_RECEIPT_TEMPLATE_MISSING(228, HttpStatus.CONFLICT, "No template for donation receipts is set up"),

    /** A collective donation receipt issued while the station has no collective receipt template in use. */
    COLLECTIVE_RECEIPT_TEMPLATE_MISSING(
            229, HttpStatus.CONFLICT, "No template for collective donation receipts is set up"),

    /** A finance template with signature lines or fields, while finance documents are issued and never signed. */
    FINANCE_TEMPLATE_SIGNING(
            230, HttpStatus.BAD_REQUEST, "A template for invoices or donation receipts carries no signature lines"),

    /** An invoice issued without a position. */
    INVOICE_POSITIONS_MISSING(231, HttpStatus.BAD_REQUEST, "An invoice needs at least one position"),

    /** An invoice issued with more positions than one invoice holds. */
    INVOICE_POSITIONS_TOO_MANY(232, HttpStatus.BAD_REQUEST, "An invoice holds at most 100 positions"),

    /** A position without a text, or with a text longer than a position holds. */
    INVOICE_POSITION_TEXT(233, HttpStatus.BAD_REQUEST, "Every position needs a text of at most 200 characters"),

    /** A quantity at or below zero, above the limit, or with more than three decimals. */
    INVOICE_POSITION_QUANTITY(
            234,
            HttpStatus.BAD_REQUEST,
            "A quantity is above zero, at most one million, and has at most three decimals"),

    /** A unit longer than a position holds. */
    INVOICE_POSITION_UNIT(235, HttpStatus.BAD_REQUEST, "A unit is at most 30 characters long"),

    /** A unit price below zero or above the largest amount. */
    INVOICE_POSITION_PRICE(236, HttpStatus.BAD_REQUEST, "A unit price is zero or more and within the largest amount"),

    /** A VAT rate other than 0, 7 or 19 percent. */
    INVOICE_POSITION_VAT_RATE(237, HttpStatus.BAD_REQUEST, "A VAT rate is 0, 7 or 19 percent"),

    /** Positions that add up to nothing, so the invoice would ask for no money. */
    INVOICE_TOTAL_NOT_POSITIVE(238, HttpStatus.BAD_REQUEST, "The positions of an invoice add up to more than zero"),

    /** A position charging VAT on an invoice of a holder not liable to VAT, which would make the VAT owed. */
    INVOICE_VAT_NOT_LIABLE(
            239,
            HttpStatus.BAD_REQUEST,
            "This holder is not liable to VAT, so every position of its invoices is charged at 0 percent"),

    /** An invoice of a holder not liable to VAT whose VAT note is not entered, which the invoice has to print. */
    INVOICE_VAT_NOTE_MISSING(
            240,
            HttpStatus.CONFLICT,
            "A holder not liable to VAT prints its VAT note on every invoice; enter it on the holder first"),

    /** The positions block outside the body of an invoice template, the one document that has positions. */
    FINANCE_POSITIONS_OUTSIDE_INVOICE(
            241, HttpStatus.BAD_REQUEST, "The positions block belongs in the body of an invoice template"),

    /**
     * A change to what money was already paid on: its account, fund, category or direction, an amount not above what
     * was paid, or turning down a reimbursement partly paid out.
     */
    CLAIM_HAS_PAYMENTS(
            242,
            HttpStatus.CONFLICT,
            "Money was already paid on it, so its account, fund, category and direction stay, and its amount stays above what was paid"),

    /** A booking paying an invoice or dues moved to another fund, which would leave its payment on the wrong fund. */
    BOOKING_PAYS_CLAIM(243, HttpStatus.CONFLICT, "This booking pays an invoice or dues, so it stays on its fund"),

    /** A statement line paying a claim of another account, one no longer open, going the other way or over its rest. */
    STATEMENT_CLAIM_MISMATCH(
            244,
            HttpStatus.CONFLICT,
            "This line does not fit that claim: it is on another account, no longer open, goes the other way or is more than is left"),

    /** Two lines of one confirmation paying the same claim, which a review settles one line at a time. */
    STATEMENT_CLAIM_TWICE(245, HttpStatus.CONFLICT, "Two lines pay the same claim; confirm one of them first"),

    /** A claim that is not on the account, out of the caller's reach, or not there at all. */
    CLAIM_NOT_HERE(246, HttpStatus.NOT_FOUND, "There is no such open item on this account"),

    /** A donation receipt would confirm a donation booked after today, the day every receipt is issued on. */
    DONATION_AFTER_TODAY(
            247,
            HttpStatus.CONFLICT,
            "A donation booked after today cannot be confirmed yet; issue the receipt once it has arrived"),

    /** A change of the amount or the day of a booking a bank statement line is matched to, which the line sets. */
    BOOKING_MATCHED_TO_STATEMENT(
            260,
            HttpStatus.CONFLICT,
            "Amount and day of this booking come from a bank statement; undo its match in the statement first"),

    /** Undoing the match of a statement line that still waits for review and so has none. */
    STATEMENT_LINE_NOT_CONFIRMED(261, HttpStatus.CONFLICT, "This line is not confirmed, so there is no match to undo"),

    /** A reimbursement assigned or turned down before it is sorted by somebody who does not sort reimbursements. */
    REIMBURSEMENT_NOT_SORTED_BY_YOU(
            280,
            HttpStatus.FORBIDDEN,
            "Reimbursements are sorted by the people who set up the finances or keep the books of an account"),

    /** A reimbursement acted on by somebody who keeps the books of neither its fund nor its account. */
    REIMBURSEMENT_NOT_HANDLED_BY_YOU(
            281,
            HttpStatus.FORBIDDEN,
            "This reimbursement is handled by the people who keep the books of its account or fund"),

    /** Mailing an issued invoice that was cancelled, which is no longer owed. */
    INVOICE_CANCELLED_NOT_SENT(300, HttpStatus.CONFLICT, "A cancelled invoice is not mailed any more"),

    /** The year report of a holder asked for by somebody who does not read every account and fund it holds. */
    HOLDER_REPORT_NOT_YOURS(
            301,
            HttpStatus.FORBIDDEN,
            "The year report of a holder is drawn for whoever reads every account and fund it holds"),

    /** A collective invoice naming a sign-up that is not an accepted sign-up of the partner station, or one billed already. */
    COLLECTIVE_SIGNUP_NOT_OPEN(
            302,
            HttpStatus.CONFLICT,
            "A collective invoice bills accepted sign-ups of the partner station that no invoice bills yet"),

    /** Choosing the budget of an appointment or event group without editing appointments. */
    EVENT_BUDGET_NOT_YOURS(
            380, HttpStatus.FORBIDDEN, "The budget of an appointment is chosen by whoever edits appointments"),

    /** A budget chosen for an appointment or event group that belongs to another financial year. */
    BUDGET_NOT_OF_EVENT_YEAR(
            381, HttpStatus.CONFLICT, "An appointment spends a budget of the financial year it takes place in"),

    /** Naming a reimbursement that is not paid as what paid for the gear of a procurement. */
    REIMBURSEMENT_NOT_PAID(400, HttpStatus.CONFLICT, "Only a paid reimbursement can pay for the gear of a procurement"),

    /** Naming a reimbursement as what paid for gear without handling it or keeping the books of its whole account. */
    GEAR_REIMBURSEMENT_NOT_YOURS(
            401,
            HttpStatus.FORBIDDEN,
            "Gear is linked to a reimbursement by whoever handles it or keeps the books of its whole account"),

    /**
     * Keeping a fee owed for a member whose sign-up the organisers did not turn down: a member who withdrew
     * themselves owes nothing more, as the withdrawal decided.
     */
    FEE_KEPT_ONLY_AFTER_DENIAL(
            402,
            HttpStatus.CONFLICT,
            "A fee stays owed only for a sign-up the organisers turned down, so nothing was changed"),

    /** A fee asked from a day after the day it is due. */
    DUES_REQUESTED_AFTER_DUE(
            403, HttpStatus.BAD_REQUEST, "A fee is asked from a day on or before its due date, so nothing was saved"),

    /** A payment code for a fee that is not asked yet, which cannot be paid before it is. */
    DUES_NOT_ASKED_YET(404, HttpStatus.CONFLICT, "This fee is not asked yet, so there is nothing to pay"),

    /** A day still to come for a fee whose payers were already notified that it is asked. */
    DUES_ALREADY_ASKED(
            405,
            HttpStatus.CONFLICT,
            "This fee is already asked of its payers, so it cannot be asked from a later day; nothing was saved");

    private final Definition definition;

    FinanceRefusal(int number, HttpStatus status, String message) {
        this.definition = new Definition(Area.FINANCE, number, status, message);
    }

    @Override
    public Definition definition() {
        return definition;
    }
}
