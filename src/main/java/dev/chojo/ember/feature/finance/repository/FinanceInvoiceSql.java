/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

/** The SQL that reads invoices together with the claim holding their money, shared by the finance repositories. */
public final class FinanceInvoiceSql {
    /**
     * Each invoice with the money of its claim, in the columns an invoice was read by before the claim took them over.
     * An invoice owns its claim, or, issued for dues, bills the dues' claim. Its status is read off the claim: a draft is
     * in the inbox, a cancelled invoice or a claim let go is cancelled, a claim paid in full is paid, else it is open.
     */
    public static final String INVOICES = """
            (SELECT i.id, i.station_id, i.document_id, i.direction,
                    CASE WHEN c.draft THEN 'INBOX'
                         WHEN i.cancelled OR c.release_kind IS NOT NULL THEN 'CANCELLED'
                         WHEN paid.cents >= c.amount_cents THEN 'PAID'
                         ELSE 'OPEN' END AS status,
                    c.account_id, c.fund_id, c.category_id, c.counterparty_id, c.member_id,
                    c.party_name AS counterparty_name, i.invoice_number, i.invoice_date, c.due_on AS due_date,
                    c.amount_cents, i.vat_rate_permille, i.vat_cents, i.note, last.booking_id,
                    CASE WHEN NOT c.draft AND paid.cents >= c.amount_cents THEN last.booked_on END AS paid_on,
                    i.paid_copy, i.created_by, i.created_at, i.updated_at, i.reading, c.id AS claim_id,
                    paid.cents AS paid_cents, i.bills_claim_id IS NOT NULL AS bills_dues
             FROM finance_invoice i
                      JOIN finance_claim c ON c.invoice_id = i.id OR c.id = i.bills_claim_id
                      CROSS JOIN LATERAL (SELECT CAST(abs(%s) AS BIGINT) AS cents) paid
                      LEFT JOIN LATERAL (SELECT cp.booking_id, b.booked_on
                                         FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
                                         WHERE cp.claim_id = c.id
                                         ORDER BY b.booked_on DESC, b.id DESC
                                         LIMIT 1) last ON TRUE)""".formatted(FinanceClaimRepository.PAID);

    /** The bookings that paid on a claim, the earliest first, with the claim as {@code :claim_id}. */
    public static final String PAYMENT_LINES =
            """
            SELECT b.id AS booking_id, b.booked_on, b.amount_cents, b.year, b.number, %s, %s
            FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
            WHERE cp.claim_id = :claim_id
            ORDER BY b.booked_on, b.id;""".formatted(FinanceBookingSql.startMonthOf("b"), FinanceBookingSql.confirmedOf("b"));

    private FinanceInvoiceSql() {}
}
