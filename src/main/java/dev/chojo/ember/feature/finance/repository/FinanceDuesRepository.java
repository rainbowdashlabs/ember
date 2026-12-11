/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.postgresql.types.PostgreSqlTypes;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPayment;
import dev.chojo.ember.feature.finance.entity.FinanceDuesPlan;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.PaymentReference;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.exists;

/**
 * Stores dues plans, the entries of what each member owes under them, and the bookings that paid them. What an
 * entry has been paid is always summed from its bookings, so removing a booking takes its payment back.
 */
@Singleton
public class FinanceDuesRepository {

    private static final RandomGenerator RANDOM = new SecureRandom();
    private static final String PAID = """
            (COALESCE((SELECT sum(b.amount_cents)
                       FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
                       WHERE cp.claim_id = e.claim_id), 0)
             + COALESCE((SELECT sum(rp.amount_cents)
                         FROM finance_claim_reported_payment rp
                         WHERE rp.claim_id = e.claim_id), 0))""";

    /**
     * Each entry with the money its claim holds, in the columns an entry was read by before the claim took them over.
     */
    private static final String ENTRIES = """
            (SELECT d.id, d.plan_id, d.member_id, d.member_name, c.amount_cents, d.minimum_cents, c.reference,
                    c.release_kind IS NOT NULL AS waived, c.release_note AS waive_reason,
                    c.release_kind IS NOT DISTINCT FROM 'UNREGISTERED' AS unregistered, d.amount_set, d.left_on,
                    d.reported_paid_at,
                    billed.id AS document_id, billed.reference AS document_reference,
                    d.created_at, d.updated_at, c.id AS claim_id, c.account_id, c.fund_id,
                    c.partner_account_id
             FROM finance_dues_entry d JOIN finance_claim c ON c.dues_entry_id = d.id
                  LEFT JOIN LATERAL (SELECT f.id, f.reference
                                     FROM finance_invoice bi JOIN finance_document f ON f.invoice_id = bi.id
                                     WHERE bi.bills_claim_id = c.id AND NOT bi.cancelled) billed ON TRUE)""";

    /** The claim an entry owns, for statements that start from the entry. */
    private static final String CLAIM_OF = "(SELECT c.id FROM finance_claim c WHERE c.dues_entry_id = :entry_id)";

    /** The claim an entry owns, for statements that name the entry as {@code :id}. */
    private static final String CLAIM_OF_ID = "(SELECT c.id FROM finance_claim c WHERE c.dues_entry_id = :id)";

    private static final String PLAN_SELECT = """
            SELECT
                p.id, p.station_id, p.account_id, p.fund_id, p.category_id, p.name, p.year, p.amount_cents, p.due_on, p.members_raise,
                p.source_event_id, p.source_event_date,
                p.partner_account_id, p.partner_category_id, p.fee_id, p.overdue_sent_at, p.requested_from, p.requested_sent_at, p.source_group_id,
                p.created_at, p.updated_at,
                count(e.id) AS entry_count,
                count(e.id) FILTER (WHERE NOT e.waived AND e.paid < e.amount_cents) AS open_count,
                count(e.id) FILTER (WHERE NOT e.waived AND e.paid >= e.amount_cents) AS paid_count,
                COALESCE(sum(GREATEST(e.minimum_cents - e.paid, 0)) FILTER (WHERE NOT e.waived), 0)
                    AS missing_cents,
                COALESCE(sum(e.paid), 0) AS paid_cents
            FROM
                finance_dues_plan p
                LEFT JOIN (SELECT e.id, e.plan_id, e.amount_cents, e.minimum_cents, e.waived, %s AS paid
                           FROM %s e) e ON e.plan_id = p.id""".formatted(PAID, ENTRIES);

    private static final String ENTRY_SELECT = """
            SELECT
                e.id, e.plan_id, e.member_id, e.member_name, e.amount_cents, e.minimum_cents, e.reference, e.waived,
                e.waive_reason, e.unregistered,
                e.amount_set, e.left_on, e.reported_paid_at,
                e.document_id, e.document_reference, e.created_at, e.updated_at,
                p.station_id, p.name AS plan_name, p.year, p.due_on, e.account_id, e.fund_id, p.source_event_id, p.source_event_date,
                p.requested_from, p.source_group_id,
                e.partner_account_id, e.claim_id,
                %s AS paid_cents
            FROM
                %s e
                JOIN finance_dues_plan p ON p.id = e.plan_id""".formatted(PAID, ENTRIES);

    /**
     * The plans of a station paid into the given accounts, the latest year first.
     *
     * @param stationId  the station
     * @param accountIds the accounts
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findPlans(int stationId, Collection<Integer> accountIds) {
        return findPlans(stationId, accountIds, List.of());
    }

    /**
     * Like {@link #findPlans(int, Collection)}, also taking in what is kept for some funds on accounts not named.
     *
     * @param stationId  the station
     * @param accountIds the accounts reached as a whole
     * @param fundIds    the funds reached on their own
     * @return the records
     */
    public List<FinanceDuesPlan> findPlans(int stationId, Collection<Integer> accountIds, Collection<Integer> fundIds) {
        return findPlans(stationId, accountIds, fundIds, List.of(), false);
    }

    /**
     * Like {@link #findPlans(int, Collection, Collection)}, also taking in the plans collected on some accounts of
     * partner stations.
     *
     * @param stationId         the station
     * @param accountIds        the own accounts reached as a whole
     * @param fundIds           the own funds reached on their own
     * @param partnerAccountIds the partners' accounts reached, as this station knows them
     * @param withoutTarget     whether plans whose partner account is gone are taken in too
     * @return the plans, the latest year first
     */
    public List<FinanceDuesPlan> findPlans(
            int stationId,
            Collection<Integer> accountIds,
            Collection<Integer> fundIds,
            Collection<Integer> partnerAccountIds,
            boolean withoutTarget) {
        if (accountIds.isEmpty() && fundIds.isEmpty() && partnerAccountIds.isEmpty() && !withoutTarget)
            return List.of();
        var plans = query(PLAN_SELECT + """

                WHERE p.station_id = :station_id
                  AND (p.account_id = ANY(:account_ids) OR p.fund_id = ANY(:fund_ids)
                       OR p.partner_account_id = ANY(:partner_ids)
                       OR (:without_target AND p.account_id IS NULL AND p.partner_account_id IS NULL))
                GROUP BY p.id
                ORDER BY p.year DESC, p.due_on DESC, p.id DESC;""")
                .single(call().bind("station_id", stationId)
                        .bind("account_ids", List.copyOf(accountIds), PostgreSqlTypes.INTEGER)
                        .bind("fund_ids", List.copyOf(fundIds), PostgreSqlTypes.INTEGER)
                        .bind("partner_ids", List.copyOf(partnerAccountIds), PostgreSqlTypes.INTEGER)
                        .bind("without_target", withoutTarget))
                .map(FinanceDuesPlan.map())
                .all();
        return withRates(plans);
    }

    /**
     * The periods standing fees of a station opened, each a plan naming its fee, the latest year first.
     *
     * @param stationId the station
     * @param feeIds    the fees
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findPeriods(int stationId, Collection<Integer> feeIds) {
        if (feeIds.isEmpty()) return List.of();
        return withRates(query(PLAN_SELECT + """

                WHERE p.station_id = :station_id
                  AND p.fee_id = ANY(:fee_ids)
                GROUP BY p.id
                ORDER BY p.year DESC, p.id DESC;""")
                .single(call().bind("station_id", stationId)
                        .bind("fee_ids", List.copyOf(feeIds), PostgreSqlTypes.INTEGER))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * One plan of a station.
     *
     * @param stationId the station
     * @param id        the plan
     * @return the plan with its rates, empty when the station has none of that id
     */
    public Optional<FinanceDuesPlan> findPlan(int stationId, int id) {
        return query(PLAN_SELECT + """

                WHERE p.station_id = :station_id
                  AND p.id = :id
                GROUP BY p.id;""")
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceDuesPlan.map())
                .first()
                .map(plan -> withRates(List.of(plan)).getFirst());
    }

    /**
     * Records a plan.
     *
     * @param stationId   the station
     * @param accountId   the account the dues are paid into
     * @param categoryId  the category of income
     * @param name        what the plan is called
     * @param year        the year the dues are for
     * @param amountCents what a member owes
     * @param dueOn       the day the dues are due
     * @param createdBy   the member who set it up, or null where nobody did by hand
     * @return the new plan's id
     */
    public int createPlan(
            int stationId,
            @Nullable Integer accountId,
            @Nullable Integer categoryId,
            String name,
            int year,
            long amountCents,
            LocalDate dueOn,
            @Nullable Integer createdBy) {
        return query("""
                INSERT
                INTO
                    finance_dues_plan(station_id, account_id, fund_id, category_id, name, year, amount_cents, due_on,
                                      created_by)
                VALUES
                    (:station_id, :account_id, (SELECT min(f.id) FROM finance_fund f WHERE f.account_id = CAST(:account_id AS INTEGER)), :category_id, :name,
                     :year, :amount_cents, :due_on, :created_by)
                RETURNING id;""")
                .single(call().bind("station_id", stationId)
                        .bind("account_id", accountId)
                        .bind("category_id", categoryId)
                        .bind("name", name)
                        .bind("year", year)
                        .bind("amount_cents", amountCents)
                        .bind("due_on", dueOn)
                        .bind("created_by", createdBy))
                .map(row -> row.getInt("id"))
                .first()
                .orElseThrow();
    }

    /**
     * Sets the fund of its account a plan's dues are paid into.
     *
     * @param id     the plan
     * @param fundId the fund, or null to keep the one it has
     */
    public void setFund(int id, @Nullable Integer fundId) {
        query("UPDATE finance_dues_plan SET fund_id = COALESCE(CAST(:fund_id AS INTEGER), fund_id) WHERE id = :id;")
                .single(call().bind("id", id).bind("fund_id", fundId))
                .update();
        followPlan(id);
    }

    /**
     * Moves the claims of a plan's dues that nothing was paid on yet along with the plan: its account, fund,
     * category, partner target, name and due date. Claims with payments keep where they were paid.
     */
    private void followPlan(int planId) {
        query("""
                UPDATE finance_claim c
                SET account_id = p.account_id, fund_id = p.fund_id, category_id = p.category_id,
                    partner_account_id = p.partner_account_id, partner_category_id = p.partner_category_id,
                    label = p.name, purpose = left(COALESCE(c.reference || ' ', '') || p.name || ' ' || c.party_name, 140), due_on = p.due_on,
                    updated_at = now()
                FROM finance_dues_entry e, finance_dues_plan p
                WHERE e.plan_id = :plan_id AND p.id = e.plan_id AND c.dues_entry_id = e.id
                  AND NOT EXISTS (SELECT 1 FROM finance_claim_payment cp WHERE cp.claim_id = c.id)
                  AND NOT EXISTS (SELECT 1 FROM finance_claim_reported_payment rp WHERE rp.claim_id = c.id);""").single(call().bind("plan_id", planId)).update();
    }

    /**
     * Makes a plan the period of a standing fee of the plan's own station for the plan's year.
     *
     * @param id    the plan
     * @param feeId the fee, which has no period for that year yet
     * @return whether the plan took it; false for a fee of another station
     */
    public boolean setFee(int id, int feeId) {
        return query("""
                UPDATE finance_dues_plan p
                SET fee_id = :fee_id, updated_at = now()
                WHERE p.id = :id
                  AND EXISTS (SELECT 1 FROM finance_dues_fee f WHERE f.id = :fee_id AND f.station_id = p.station_id);""")
                .single(call().bind("id", id).bind("fee_id", feeId))
                .update()
                .changed();
    }

    /**
     * Whether a standing fee has opened its period of a year.
     *
     * @param feeId the fee
     * @param year  the year
     * @return true where a plan is that period
     */
    public boolean hasPeriod(int feeId, int year) {
        return exists(
                "SELECT 1 FROM finance_dues_plan WHERE fee_id = :fee_id AND year = :year;",
                call().bind("fee_id", feeId).bind("year", year));
    }

    /**
     * The periods of a year that the active standing fees of a station opened, the ones whose payers still change.
     *
     * @param stationId the station
     * @param year      the year
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findOpenPeriods(int stationId, int year) {
        return withRates(query(PLAN_SELECT + """

                WHERE p.station_id = :station_id
                  AND p.year = :year
                  AND EXISTS (SELECT 1 FROM finance_dues_fee f WHERE f.id = p.fee_id AND f.active)
                GROUP BY p.id
                ORDER BY p.id;""")
                .single(call().bind("station_id", stationId).bind("year", year))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * The periods of standing fees, of every station, whose members still owing were not reminded yet and whose due
     * date lies on or after a day.
     *
     * @param dueFrom the earliest due date looked at
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findUnremindedPeriods(LocalDate dueFrom) {
        return withRates(query(PLAN_SELECT + """

                WHERE p.fee_id IS NOT NULL
                  AND p.overdue_sent_at IS NULL
                  AND p.due_on >= :due_from
                GROUP BY p.id
                ORDER BY p.station_id, p.id;""")
                .single(call().bind("due_from", dueFrom))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * Records that the members still owing under a period were reminded, unless they were already.
     *
     * @param planId the period
     * @return whether this call recorded it; false where it was recorded before
     */
    public boolean claimOverdueReminder(int planId) {
        var claim = query("""
                UPDATE finance_dues_plan SET overdue_sent_at = now()
                WHERE id = :id
                  AND fee_id IS NOT NULL
                  AND overdue_sent_at IS NULL;""");
        var update = claim.single(call().bind("id", planId)).update();
        return update.changed();
    }

    /**
     * Sets or clears the day the member of an entry left the payers of its standing fee.
     *
     * @param entryId the entry
     * @param leftOn  the day they left, or null now that they belong to them again
     */
    public void setLeftOn(int entryId, @Nullable LocalDate leftOn) {
        query("UPDATE finance_dues_entry SET left_on = :left_on, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", entryId).bind("left_on", leftOn))
                .update();
    }

    /**
     * Holds a standing fee until the end of the transaction, so two runs never open the same period at once.
     *
     * @param feeId the fee
     */
    public void lockFee(int feeId) {
        query("SELECT id FROM finance_dues_fee WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", feeId))
                .map(row -> 1)
                .first();
    }

    /**
     * Sets whether the members of a plan may raise their own dues.
     *
     * @param id    the plan
     * @param raise whether they may
     */
    public void setMembersRaise(int id, boolean raise) {
        query("UPDATE finance_dues_plan SET members_raise = :raise WHERE id = :id;")
                .single(call().bind("id", id).bind("raise", raise))
                .update();
    }

    /**
     * Changes a plan.
     *
     * @param id          the plan
     * @param categoryId  the category of income
     * @param name        what the plan is called
     * @param year        the year the dues are for
     * @param amountCents what a member owes
     * @param dueOn       the day the dues are due
     */
    public void updatePlan(
            int id, @Nullable Integer categoryId, String name, int year, long amountCents, LocalDate dueOn) {
        query("""
                UPDATE finance_dues_plan
                SET category_id = :category_id, name = :name, year = :year, amount_cents = :amount_cents,
                    due_on = :due_on, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("category_id", categoryId)
                        .bind("name", name)
                        .bind("year", year)
                        .bind("amount_cents", amountCents)
                        .bind("due_on", dueOn))
                .update();
        followPlan(id);
    }

    /**
     * Replaces the rates of a plan.
     *
     * @param planId the plan
     * @param rates  the rates, one per group or tag
     */
    public void setRates(int planId, List<FinanceDuesRate> rates) {
        DuesRates.PLAN.replace(planId, rates);
    }

    /**
     * Removes a plan with its rates and entries.
     *
     * @param id the plan
     */
    public void deletePlan(int id) {
        query("DELETE FROM finance_dues_plan WHERE id = :id;")
                .single(call().bind("id", id))
                .delete();
    }

    /**
     * Whether anything was paid under a plan.
     *
     * @param planId the plan
     * @return true when a booking paid one of its entries
     */
    public boolean planHasPayments(int planId) {
        return exists("""
                SELECT 1
                FROM finance_dues_entry e JOIN finance_claim c ON c.dues_entry_id = e.id
                WHERE e.plan_id = :plan_id
                  AND (EXISTS (SELECT 1 FROM finance_claim_payment cp WHERE cp.claim_id = c.id)
                       OR EXISTS (SELECT 1 FROM finance_claim_reported_payment rp WHERE rp.claim_id = c.id));""", call().bind("plan_id", planId));
    }

    /**
     * The entries of a plan, by the members' names.
     *
     * @param planId the plan
     * @return the entries
     */
    public List<FinanceDuesEntry> findEntries(int planId) {
        return query(ENTRY_SELECT + """

                WHERE e.plan_id = :plan_id
                ORDER BY lower(e.member_name), e.id;""")
                .single(call().bind("plan_id", planId))
                .map(FinanceDuesEntry.map())
                .all();
    }

    /**
     * The entries of every plan that follows one date of an appointment, read at once.
     *
     * @param eventId the appointment
     * @param date    its date
     * @return the entries
     */
    public List<FinanceDuesEntry> findEntriesFollowing(int eventId, LocalDate date) {
        return query(ENTRY_SELECT + """

                WHERE p.source_event_id = :event_id
                  AND p.source_event_date = :event_date
                ORDER BY e.id;""")
                .single(call().bind("event_id", eventId).bind("event_date", date))
                .map(FinanceDuesEntry.map())
                .all();
    }

    /**
     * One entry of a station.
     *
     * @param stationId the station
     * @param id        the entry
     * @return the entry, empty when the station has none of that id
     */
    public Optional<FinanceDuesEntry> findEntry(int stationId, int id) {
        return query(ENTRY_SELECT + """

                WHERE p.station_id = :station_id
                  AND e.id = :id;""")
                .single(call().bind("station_id", stationId).bind("id", id))
                .map(FinanceDuesEntry.map())
                .first();
    }

    /**
     * The open entries of every plan of a station paid into the given accounts, funds or partner accounts: neither
     * let go nor paid in full, the latest year first.
     *
     * @param stationId         the station
     * @param accountIds        the own accounts reached as a whole
     * @param fundIds           the own funds reached on their own
     * @param partnerAccountIds the partners' accounts reached, as this station knows them
     * @param withoutTarget     whether dues of plans whose partner account is gone are taken in too
     * @return the records
     */
    public List<FinanceDuesEntry> findOpenOn(
            int stationId,
            Collection<Integer> accountIds,
            Collection<Integer> fundIds,
            Collection<Integer> partnerAccountIds,
            boolean withoutTarget) {
        if (accountIds.isEmpty() && fundIds.isEmpty() && partnerAccountIds.isEmpty() && !withoutTarget)
            return List.of();
        return query(ENTRY_SELECT + """

                WHERE p.station_id = :station_id
                  AND (e.account_id = ANY(:account_ids) OR e.fund_id = ANY(:fund_ids)
                       OR e.partner_account_id = ANY(:partner_ids)
                       OR (:without_target AND e.account_id IS NULL AND e.partner_account_id IS NULL))
                  AND NOT e.waived
                  AND %s < e.amount_cents
                ORDER BY p.year DESC, p.due_on, lower(e.member_name), e.id;""".formatted(PAID))
                .single(call().bind("station_id", stationId)
                        .bind("account_ids", List.copyOf(accountIds), PostgreSqlTypes.INTEGER)
                        .bind("fund_ids", List.copyOf(fundIds), PostgreSqlTypes.INTEGER)
                        .bind("partner_ids", List.copyOf(partnerAccountIds), PostgreSqlTypes.INTEGER)
                        .bind("without_target", withoutTarget))
                .map(FinanceDuesEntry.map())
                .all();
    }

    /**
     * The dues a member owes or owed at a station, the latest year first.
     *
     * @param stationId the station
     * @param memberId  the member
     * @return the entries
     */
    public List<FinanceDuesEntry> findByMember(int stationId, int memberId) {
        return query(ENTRY_SELECT + """

                WHERE p.station_id = :station_id
                  AND e.member_id = :member_id
                ORDER BY p.year DESC, p.due_on DESC, e.id DESC;""")
                .single(call().bind("station_id", stationId).bind("member_id", memberId))
                .map(FinanceDuesEntry.map())
                .all();
    }

    /**
     * The members a plan already has an entry for.
     *
     * @param planId the plan
     * @return the members' ids
     */
    public Set<Integer> memberIdsOf(int planId) {
        return query("SELECT member_id FROM finance_dues_entry WHERE plan_id = :plan_id AND member_id IS NOT NULL;")
                .single(call().bind("plan_id", planId))
                .map(row -> row.getInt("member_id"))
                .all()
                .stream()
                .collect(Collectors.toSet());
    }

    /**
     * Records what a member owes under a plan, unless the plan has an entry for them already.
     *
     * @param planId      the plan
     * @param memberId    the member
     * @param memberName  the member's official name
     * @param amountCents what the member owes
     * @return the new entry's id, empty when the member had one already
     */
    public Optional<Integer> createEntry(int planId, int memberId, String memberName, long amountCents) {
        return query("""
                WITH entry AS (
                    INSERT INTO finance_dues_entry(plan_id, member_id, member_name, minimum_cents)
                    VALUES (:plan_id, :member_id, :member_name, :amount_cents)
                    ON CONFLICT (plan_id, member_id) DO NOTHING
                    RETURNING id)
                INSERT INTO finance_claim(station_id, dues_entry_id, direction, account_id, fund_id, category_id,
                                          partner_account_id, partner_category_id, amount_cents, member_id,
                                          party_name, label, reference, purpose, due_on)
                SELECT p.station_id, entry.id, 'RECEIVABLE', p.account_id, p.fund_id, p.category_id,
                       p.partner_account_id, p.partner_category_id, :amount_cents, :member_id, :member_name, p.name,
                       :reference, left(:reference || ' ' || p.name || ' ' || :member_name, 140), p.due_on
                FROM entry, finance_dues_plan p
                WHERE p.id = :plan_id
                RETURNING dues_entry_id AS id;""")
                .single(call().bind("plan_id", planId)
                        .bind("member_id", memberId)
                        .bind("member_name", memberName)
                        .bind("amount_cents", amountCents)
                        .bind("reference", freshReference()))
                .map(row -> row.getInt("id"))
                .first();
    }

    /** A reference no dues carry yet, drawn again on the rare clash. */
    private String freshReference() {
        String reference;
        do {
            reference = PaymentReference.draw(PaymentReference.DUES, RANDOM);
        } while (referenceTaken(reference));
        return reference;
    }

    private boolean referenceTaken(String reference) {
        return query("""
                        SELECT 1 FROM finance_claim WHERE reference = :reference;""")
                .single(call().bind("reference", reference))
                .map(row -> true)
                .first()
                .isPresent();
    }

    /**
     * Records by hand the least a member owes, which a change of the plan's amounts then leaves alone.
     *
     * @param id          the entry
     * @param amountCents what the member owes at least
     */
    public void setMinimum(int id, long amountCents) {
        query("""
                UPDATE finance_dues_entry
                SET minimum_cents = :amount_cents, amount_set = TRUE, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id).bind("amount_cents", amountCents))
                .update();
    }

    /**
     * Sets the day from which a plan's fee is asked of its payers. Whether they were notified is kept apart and stays
     * as it is.
     *
     * @param planId the plan
     * @param from   the day, or null for asked from now on
     */
    public void setRequestedFrom(int planId, @Nullable LocalDate from) {
        query("""
                UPDATE finance_dues_plan
                SET requested_from = :requested_from, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", planId).bind("requested_from", from))
                .update();
    }

    /**
     * The plans whose fee is asked from a day that has come by a given day and whose payers were not notified yet,
     * with their rates.
     *
     * @param day the latest day the fee may be asked from, a day ahead of UTC to reach every station's today
     * @return the plans
     */
    public List<FinanceDuesPlan> findRequestedUnnotified(LocalDate day) {
        return withRates(query(PLAN_SELECT + """

                WHERE p.requested_from IS NOT NULL
                  AND p.requested_from <= :day
                  AND p.requested_sent_at IS NULL
                GROUP BY p.id
                ORDER BY p.id;""")
                .single(call().bind("day", day))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * Records or takes back a member's report that dues are paid.
     *
     * @param entryId  the dues
     * @param reported whether they are reported as paid
     */
    public void setReportedPaid(int entryId, boolean reported) {
        query("""
                UPDATE finance_dues_entry
                SET reported_paid_at = CASE WHEN :reported THEN coalesce(reported_paid_at, now()) END
                WHERE id = :id;""").single(call().bind("id", entryId).bind("reported", reported)).update();
    }

    /**
     * Records that the payers of a plan were notified that its fee is asked now, so the notice goes out once.
     *
     * @param planId the plan
     * @return whether this call recorded it; false where it was recorded before
     */
    public boolean claimRequestedNotice(int planId) {
        return query("""
                        UPDATE finance_dues_plan SET requested_sent_at = now()
                        WHERE id = :id
                          AND requested_from IS NOT NULL
                          AND requested_sent_at IS NULL;""").single(call().bind("id", planId)).update().changed();
    }

    /**
     * Ties a plan to the date of an appointment whose accepted sign-ups it follows.
     *
     * @param planId the plan
     * @param eventId the appointment
     * @param date    its date
     */
    public void setSource(int planId, int eventId, LocalDate date) {
        query("""
                UPDATE finance_dues_plan
                SET source_event_id = :event_id, source_event_date = :event_date, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", planId).bind("event_id", eventId).bind("event_date", date))
                .update();
    }

    /**
     * Ties a plan to an event group whose accepted sign-ups it follows.
     *
     * @param planId  the plan
     * @param groupId the event group
     */
    public void setGroupSource(int planId, int groupId) {
        query("""
                UPDATE finance_dues_plan
                SET source_group_id = :group_id, updated_at = now()
                WHERE id = :id;""").single(call().bind("id", planId).bind("group_id", groupId)).update();
    }

    /**
     * The plans that follow the sign-ups of an appointment on one of its dates, with those of the event group the
     * appointment is a part of.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findFollowingWithGroup(int eventId, LocalDate date) {
        return withRates(query(PLAN_SELECT + """

                WHERE (p.source_event_id = :event_id AND p.source_event_date = :event_date)
                   OR p.source_group_id = (SELECT s.event_group_id
                                           FROM station_event se JOIN event_group_set s ON s.id = se.event_group_set_id
                                           WHERE se.id = :event_id)
                GROUP BY p.id
                ORDER BY p.id;""")
                .single(call().bind("event_id", eventId).bind("event_date", date))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * The plans that follow the sign-ups of an event group.
     *
     * @param groupId the event group
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findFollowingGroup(int groupId) {
        return withRates(query(PLAN_SELECT + """

                WHERE p.source_group_id = :group_id
                GROUP BY p.id
                ORDER BY p.id;""")
                .single(call().bind("group_id", groupId))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * The entries of every plan that follows the sign-ups of an event group, read at once.
     *
     * @param groupId the event group
     * @return the entries
     */
    public List<FinanceDuesEntry> findEntriesFollowingGroup(int groupId) {
        return query(ENTRY_SELECT + """

                WHERE p.source_group_id = :group_id
                ORDER BY e.id;""")
                .single(call().bind("group_id", groupId))
                .map(FinanceDuesEntry.map())
                .all();
    }

    /**
     * The plans that follow the sign-ups of an appointment on one of its dates.
     *
     * @param eventId the appointment
     * @param date    the date
     * @return the plans with their rates
     */
    public List<FinanceDuesPlan> findFollowing(int eventId, LocalDate date) {
        return withRates(query(PLAN_SELECT + """

                WHERE p.source_event_id = :event_id AND p.source_event_date = :event_date
                GROUP BY p.id
                ORDER BY p.id;""")
                .single(call().bind("event_id", eventId).bind("event_date", date))
                .map(FinanceDuesPlan.map())
                .all());
    }

    /**
     * Moves the plans that follow an appointment from one of its days to another, as the appointment moved.
     *
     * @param eventId the appointment
     * @param from    the day it was on
     * @param to      the day it is on now
     */
    public void moveDate(int eventId, LocalDate from, LocalDate to) {
        query("""
                UPDATE finance_dues_plan
                SET source_event_date = :to, updated_at = now()
                WHERE source_event_id = :event_id AND source_event_date = :from;""")
                .single(call().bind("event_id", eventId).bind("from", from).bind("to", to))
                .update();
    }

    /**
     * The entry of a member under a plan.
     *
     * @param planId   the plan
     * @param memberId the member
     * @return the entry, empty when the member owes nothing under the plan
     */
    public Optional<FinanceDuesEntry> findEntryOf(int planId, int memberId) {
        return query(ENTRY_SELECT + """

                WHERE e.plan_id = :plan_id AND e.member_id = :member_id;""")
                .single(call().bind("plan_id", planId).bind("member_id", memberId))
                .map(FinanceDuesEntry.map())
                .first();
    }

    /**
     * Gives dues the amount their plan now sets for their member as the least they owe, keeping a higher amount the
     * member chose, unless the amount was set by hand, the dues were let go, something was paid on them, or an invoice
     * was issued for them.
     *
     * @param id          the entry
     * @param amountCents what the plan sets for the member
     * @return whether the entry took the amount
     */
    public boolean reprice(int id, long amountCents) {
        boolean changed = query("""
                        UPDATE finance_claim c
                        SET amount_cents = CASE WHEN c.amount_cents > e.minimum_cents
                                                THEN GREATEST(c.amount_cents, :amount_cents)
                                                ELSE :amount_cents END,
                            updated_at = now()
                        FROM finance_dues_entry e
                        WHERE e.id = :id
                          AND c.dues_entry_id = e.id
                          AND NOT e.amount_set
                          AND c.release_kind IS NULL
                          AND NOT EXISTS (SELECT 1 FROM finance_invoice bi
                                          WHERE bi.bills_claim_id = c.id AND NOT bi.cancelled)
                          AND NOT EXISTS (SELECT 1 FROM finance_claim_payment cp WHERE cp.claim_id = c.id)
                          AND NOT EXISTS (SELECT 1 FROM finance_claim_reported_payment rp WHERE rp.claim_id = c.id);""")
                .single(call().bind("id", id).bind("amount_cents", amountCents))
                .update()
                .changed();
        if (!changed) return false;
        query("UPDATE finance_dues_entry SET minimum_cents = :amount_cents, updated_at = now() WHERE id = :id;")
                .single(call().bind("id", id).bind("amount_cents", amountCents))
                .update();
        return true;
    }

    /**
     * Holds every entry of a plan until the end of the transaction, so no payment lands while the plan is changed
     * or removed.
     *
     * @param planId the plan
     */
    public void lockEntriesOf(int planId) {
        query("SELECT id FROM finance_dues_entry WHERE plan_id = :plan_id ORDER BY id FOR UPDATE;")
                .single(call().bind("plan_id", planId))
                .map(row -> 1)
                .all();
    }

    /**
     * The invoice issued for dues that is not cancelled.
     *
     * @param entryId the entry
     * @return the invoice's id, empty while none is issued
     */
    public Optional<Integer> invoiceOf(int entryId) {
        return query("""
                SELECT id FROM finance_invoice
                WHERE bills_claim_id = %s AND NOT cancelled;""".formatted(CLAIM_OF_ID))
                .single(call().bind("id", entryId))
                .map(row -> row.getInt("id"))
                .first();
    }

    /**
     * Removes an entry.
     *
     * @param id the entry
     */
    public void deleteEntry(int id) {
        query("DELETE FROM finance_dues_entry WHERE id = :id;")
                .single(call().bind("id", id))
                .delete();
    }

    /**
     * Holds an entry until the end of the transaction, so two payments do not both take what is left.
     *
     * @param id the entry
     */
    public void lockEntry(int id) {
        query("SELECT id FROM finance_dues_entry WHERE id = :id FOR UPDATE;")
                .single(call().bind("id", id))
                .map(row -> 1)
                .first();
    }

    /**
     * The bookings that paid an entry, the earliest first.
     *
     * @param entryId the entry
     * @return the payments
     */
    public List<FinanceDuesPayment> findPayments(int entryId) {
        return query("""
                SELECT cp.booking_id, :entry_id AS entry_id, b.booked_on, b.amount_cents, b.year, b.number,
                       FALSE AS reported, %2$s, %3$s
                FROM finance_claim_payment cp JOIN finance_booking b ON b.id = cp.booking_id
                WHERE cp.claim_id = %1$s
                UNION ALL
                SELECT rp.remote_booking_id, :entry_id, rp.paid_on, rp.amount_cents,
                       EXTRACT(YEAR FROM rp.paid_on)::INT, 0, TRUE, 1, FALSE
                FROM finance_claim_reported_payment rp
                WHERE rp.claim_id = %1$s
                ORDER BY booked_on, booking_id;""".formatted(CLAIM_OF, FinanceBookingSql.startMonthOf("b"), FinanceBookingSql.confirmedOf("b")))
                .single(call().bind("entry_id", entryId))
                .map(FinanceDuesPayment.map())
                .all();
    }

    /**
     * The entry a booking paid.
     *
     * @param bookingId the booking
     * @return the entry's id, empty when the booking paid no dues
     */
    public Optional<Integer> entryPaidBy(int bookingId) {
        return query("""
                        SELECT c.dues_entry_id AS entry_id
                        FROM finance_claim_payment cp JOIN finance_claim c ON c.id = cp.claim_id
                        WHERE cp.booking_id = :booking_id AND c.dues_entry_id IS NOT NULL;""")
                .single(call().bind("booking_id", bookingId))
                .map(row -> row.getInt("entry_id"))
                .first();
    }

    /**
     * Whether an entry has been paid on.
     *
     * @param entryId the entry
     * @return true when a booking paid it
     */
    public boolean entryHasPayments(int entryId) {
        return exists("""
                        SELECT 1 FROM finance_claim_payment WHERE claim_id = %1$s
                        UNION ALL
                        SELECT 1 FROM finance_claim_reported_payment WHERE claim_id = %1$s;""".formatted(CLAIM_OF), call().bind("entry_id", entryId));
    }

    /**
     * Whether an invoice was ever issued for an entry, cancelled or not; such an invoice keeps its number and needs
     * the dues it bills.
     *
     * @param entryId the entry
     * @return true when one was
     */
    public boolean entryInvoiced(int entryId) {
        return exists(
                "SELECT 1 FROM finance_invoice WHERE bills_claim_id = %s;".formatted(CLAIM_OF),
                call().bind("entry_id", entryId));
    }

    /**
     * The dues of a plan an invoice was ever issued for, cancelled or not, read for the whole plan at once.
     *
     * @param planId the plan
     * @return the entries
     */
    public Set<Integer> invoicedEntries(int planId) {
        return new HashSet<>(query("""
                        SELECT e.id
                        FROM finance_dues_entry e
                             JOIN finance_claim c ON c.dues_entry_id = e.id
                        WHERE e.plan_id = :plan_id
                          AND EXISTS (SELECT 1 FROM finance_invoice i WHERE i.bills_claim_id = c.id);""")
                .single(call().bind("plan_id", planId))
                .map(row -> row.getInt("id"))
                .all());
    }

    /**
     * Whether an invoice was ever issued for dues of a plan, cancelled or not.
     *
     * @param planId the plan
     * @return true when one was
     */
    public boolean planInvoiced(int planId) {
        return exists("""
                        SELECT 1
                        FROM finance_invoice i
                             JOIN finance_claim c ON c.id = i.bills_claim_id
                             JOIN finance_dues_entry e ON e.id = c.dues_entry_id
                        WHERE e.plan_id = :plan_id;""", call().bind("plan_id", planId));
    }

    /**
     * Whether a plan with open dues or an active standing fee books its payments on a category, which then stays in
     * use.
     *
     * @param categoryId the category
     * @return true when such a plan uses it
     */
    public boolean categoryHasOpenDues(int categoryId) {
        return exists("""
                SELECT 1
                FROM finance_dues_plan p JOIN %s e ON e.plan_id = p.id
                WHERE p.category_id = :id
                  AND NOT e.waived
                  AND %s < e.amount_cents
                UNION ALL
                SELECT 1 FROM finance_dues_fee WHERE category_id = :id AND active;""".formatted(ENTRIES, PAID), call().bind("id", categoryId));
    }

    /**
     * Whether a plan or a standing fee books its payments on a category.
     *
     * @param categoryId the category
     * @return true when a plan uses it
     */
    public boolean categoryUsed(int categoryId) {
        return exists("""
                SELECT 1 FROM finance_dues_plan WHERE category_id = :id
                UNION ALL
                SELECT 1 FROM finance_dues_fee WHERE category_id = :id;""", call().bind("id", categoryId));
    }

    private List<FinanceDuesPlan> withRates(List<FinanceDuesPlan> plans) {
        return DuesRates.PLAN.attach(plans, FinanceDuesPlan::id, FinanceDuesPlan::withRates);
    }

    /**
     * The members whose dues under each of the plans are paid in full, as their status counts it: not waived, and
     * payments covering the amount they owe.
     *
     * @param planIds the plans
     * @return the paying members per plan; a plan nobody paid is missing
     */
    public Map<Integer, Set<Integer>> paidMembers(Collection<Integer> planIds) {
        if (planIds.isEmpty()) return Map.of();
        var paid = new HashMap<Integer, Set<Integer>>();
        query("""
                SELECT e.plan_id, e.member_id
                FROM %s e
                WHERE e.plan_id = ANY(:plan_ids)
                  AND e.member_id IS NOT NULL
                  AND NOT e.waived
                  AND e.amount_cents <= %s;""".formatted(ENTRIES, PAID))
                .single(call().bind("plan_ids", List.copyOf(planIds), PostgreSqlTypes.INTEGER))
                .map(row -> Map.entry(row.getInt("plan_id"), row.getInt("member_id")))
                .all()
                .forEach(pair -> paid.computeIfAbsent(pair.getKey(), key -> new HashSet<>())
                        .add(pair.getValue()));
        return paid;
    }

    /**
     * Points a plan at an account of a partner station, where its dues are collected instead of an own account.
     *
     * @param id                the plan
     * @param partnerAccountId  the partner's account as this station knows it
     * @param partnerCategoryId the partner's category the payments are booked on
     */
    public void setPartnerTarget(int id, int partnerAccountId, int partnerCategoryId) {
        query("""
                UPDATE finance_dues_plan
                SET partner_account_id = :account_id, partner_category_id = :category_id,
                    partner_sync_pending = TRUE, updated_at = now()
                WHERE id = :id;""")
                .single(call().bind("id", id)
                        .bind("account_id", partnerAccountId)
                        .bind("category_id", partnerCategoryId))
                .update();
        followPlan(id);
    }

    /**
     * Notes whether the open dues of a plan collected on a partner's account still have to reach the partner.
     *
     * @param id      the plan
     * @param pending whether they have
     */
    public void setSyncPending(int id, boolean pending) {
        query(
                        "UPDATE finance_dues_plan SET partner_sync_pending = :pending WHERE id = :id AND partner_account_id IS NOT NULL;")
                .single(call().bind("id", id).bind("pending", pending))
                .update();
    }

    /**
     * The plans collected on partners' accounts whose open dues have not reached the partner yet.
     *
     * @return the plans' ids and stations
     */
    public List<PendingSync> pendingSyncs() {
        return query("""
                SELECT id, station_id FROM finance_dues_plan
                WHERE partner_sync_pending AND partner_account_id IS NOT NULL
                ORDER BY id;""")
                .single(call())
                .map(row -> new PendingSync(row.getInt("id"), row.getInt("station_id")))
                .all();
    }

    /**
     * A plan whose open dues still have to reach the partner it is collected by.
     *
     * @param planId    the plan
     * @param stationId its station
     */
    public record PendingSync(int planId, int stationId) {}

    /**
     * Gives an entry of a plan a new reference, for one the partner station collecting it found taken.
     *
     * @param planId  the plan
     * @param entryId the entry, of that plan
     */
    public void redrawReference(int planId, int entryId) {
        query("""
                UPDATE finance_claim c
                SET reference = :reference,
                    purpose = CASE WHEN EXISTS (SELECT 1 FROM finance_claim_payment cp WHERE cp.claim_id = c.id)
                                        OR EXISTS (SELECT 1 FROM finance_claim_reported_payment rp
                                                   WHERE rp.claim_id = c.id)
                                   THEN c.purpose
                                   ELSE left(:reference || ' ' || c.label || ' ' || c.party_name, 140) END,
                    updated_at = now()
                FROM finance_dues_entry e
                WHERE e.id = :id AND e.plan_id = :plan_id AND c.dues_entry_id = e.id;""")
                .single(call().bind("id", entryId).bind("plan_id", planId).bind("reference", freshReference()))
                .update();
    }

    /**
     * Records a payment a partner station reported for dues it collects. Reported twice, it is taken once.
     *
     * @param entryId         the entry
     * @param remoteBookingId the booking at the partner
     * @param amountCents     what was paid
     * @param paidOn          the day it was booked on
     */
    public void addReportedPayment(int entryId, int remoteBookingId, long amountCents, LocalDate paidOn) {
        query("""
                INSERT INTO finance_claim_reported_payment(claim_id, remote_booking_id, amount_cents, paid_on)
                VALUES (%s, :booking_id, :amount, :paid_on)
                ON CONFLICT (claim_id, remote_booking_id) DO UPDATE
                    SET amount_cents = excluded.amount_cents, paid_on = excluded.paid_on;""".formatted(CLAIM_OF))
                .single(call().bind("entry_id", entryId)
                        .bind("booking_id", remoteBookingId)
                        .bind("amount", amountCents)
                        .bind("paid_on", paidOn))
                .insert();
    }

    /**
     * Removes a payment a partner station reported, as its undo asks.
     *
     * @param entryId         the entry
     * @param remoteBookingId the booking at the partner
     * @return whether there was one
     */
    public boolean removeReportedPayment(int entryId, int remoteBookingId) {
        return query("""
                DELETE FROM finance_claim_reported_payment
                WHERE claim_id = %s AND remote_booking_id = :booking_id;""".formatted(CLAIM_OF))
                .single(call().bind("entry_id", entryId).bind("booking_id", remoteBookingId))
                .delete()
                .changed();
    }
}
