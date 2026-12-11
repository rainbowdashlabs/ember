/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.List;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Stores which sign-ups of partner stations' members a collective invoice bills. */
@Singleton
public class FinancePartnerBillingRepository {

    /**
     * One sign-up on a collective invoice, with where the invoice stands.
     *
     * @param invoiceId      the invoice
     * @param planId         the fee it was billed for, or null once the fee is gone
     * @param registrationId the sign-up, or null once it is gone
     * @param partnerId      the partner station billed, or null once the partnership ended
     * @param name           the participant's name as the invoice lists it
     * @param status         where the invoice stands
     * @param paidCents      what was paid on the invoice
     */
    public record Billed(
            int invoiceId,
            @Nullable Integer planId,
            @Nullable Integer registrationId,
            @Nullable Integer partnerId,
            String name,
            InvoiceStatus status,
            long paidCents) {}

    /**
     * The sign-ups billed under the fees of one appointment date, the earliest billed first.
     *
     * @param eventId the appointment
     * @param date    its date
     * @return the billed sign-ups, on cancelled invoices too
     */
    public List<Billed> findByEventDate(int eventId, LocalDate date) {
        return query("""
                SELECT b.invoice_id, b.plan_id, b.registration_id, b.partner_id, b.name, i.status, i.paid_cents
                FROM finance_partner_signup_billing b
                     JOIN finance_dues_plan p ON p.id = b.plan_id
                     JOIN %s i ON i.id = b.invoice_id
                WHERE p.source_event_id = :event_id
                  AND p.source_event_date = :event_date
                ORDER BY b.id;""".formatted(FinanceInvoiceSql.INVOICES))
                .single(call().bind("event_id", eventId).bind("event_date", date))
                .map(row -> new Billed(
                        row.getInt("invoice_id"),
                        row.getObject("plan_id", Integer.class),
                        row.getObject("registration_id", Integer.class),
                        row.getObject("partner_id", Integer.class),
                        row.getString("name"),
                        row.getEnum("status", InvoiceStatus.class),
                        row.getLong("paid_cents")))
                .all();
    }

    /**
     * Records a sign-up as a position of a collective invoice.
     *
     * @param invoiceId      the invoice
     * @param planId         the fee it is billed for
     * @param registrationId the sign-up
     * @param partnerId      the partner station billed
     * @param remoteMemberId the member at the partner station
     * @param name           the participant's name as the invoice lists it
     */
    public void add(int invoiceId, int planId, int registrationId, int partnerId, String remoteMemberId, String name) {
        query("""
                INSERT INTO finance_partner_signup_billing(invoice_id, plan_id, registration_id, partner_id,
                                                           remote_member_id, name)
                VALUES (:invoice_id, :plan_id, :registration_id, :partner_id, :remote_member_id, :name);""")
                .single(call().bind("invoice_id", invoiceId)
                        .bind("plan_id", planId)
                        .bind("registration_id", registrationId)
                        .bind("partner_id", partnerId)
                        .bind("remote_member_id", remoteMemberId)
                        .bind("name", name))
                .insert();
    }
}
