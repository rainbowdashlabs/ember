/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.util.Json;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;
import static de.chojo.sadu.queries.converter.StandardValueConverter.UUID_STRING;

/** Stores the log of what was changed on a station's finances, by whom and when. */
@Singleton
public class FinanceChangeRepository {
    private static final String COLUMNS = """
            id, account_id, fund_id, budget_id, subject, subject_id, booking_year, booking_number, action, actor_kind,
            actor_name, partner_name, label, before::TEXT AS before, after::TEXT AS after, happened_at""";
    private static final TypeReference<LinkedHashMap<String, Object>> FIELDS = new TypeReference<>() {};

    /**
     * Records one change.
     *
     * @param actor who made it
     * @param entry what was changed
     */
    public void record(ChangeActor actor, ChangeEntry entry) {
        query("""
                INSERT INTO finance_change(station_id, account_id, fund_id, budget_id, subject, subject_id,
                                           subject_member_id, booking_year, booking_number, action, actor_kind,
                                           actor_member_id, actor_name, partner_station_uid, partner_name, label,
                                           before, after)
                VALUES (:station_id, :account_id, :fund_id, :budget_id, :subject, :subject_id, :subject_member_id,
                        :booking_year, :booking_number, :action, :actor_kind, :actor_member_id, :actor_name,
                        :partner_station_uid::UUID, :partner_name, :label, :before::JSONB, :after::JSONB);""")
                .single(call().bind("station_id", entry.stationId())
                        .bind("account_id", entry.accountId())
                        .bind("fund_id", entry.fundId())
                        .bind("budget_id", entry.budgetId())
                        .bind("subject", entry.subject())
                        .bind("subject_id", entry.subjectId())
                        .bind("subject_member_id", entry.subjectMemberId())
                        .bind("booking_year", entry.bookingYear())
                        .bind("booking_number", entry.bookingNumber())
                        .bind("action", entry.action())
                        .bind("actor_kind", actor.kind())
                        .bind("actor_member_id", actor.memberId())
                        .bind("actor_name", nameOf(actor))
                        .bind("partner_station_uid", partnerOf(actor), UUID_STRING)
                        .bind("partner_name", partnerNameOf(actor))
                        .bind("label", entry.label())
                        .bind("before", json(entry.before()))
                        .bind("after", json(entry.after())))
                .insert();
    }

    /**
     * What was changed on an account, the latest first.
     *
     * @param accountId the account
     * @param limit     the most entries read
     * @return the entries
     */
    public List<FinanceChange> ofAccount(int accountId, int limit) {
        return query("""
                SELECT %s FROM finance_change
                WHERE account_id = :account_id AND action <> 'VIEWED'
                ORDER BY happened_at DESC, id DESC
                LIMIT :limit;""", COLUMNS)
                .single(call().bind("account_id", accountId).bind("limit", limit))
                .map(map())
                .all();
    }

    /**
     * What was changed on one fund of an account, the latest first.
     *
     * @param accountId the account
     * @param fundId    the fund
     * @param limit     the most entries read
     * @return the entries
     */
    public List<FinanceChange> ofFund(int accountId, int fundId, int limit) {
        return query("""
                SELECT %s FROM finance_change
                WHERE account_id = :account_id AND fund_id = :fund_id AND action <> 'VIEWED'
                ORDER BY happened_at DESC, id DESC
                LIMIT :limit;""", COLUMNS)
                .single(call().bind("account_id", accountId)
                        .bind("fund_id", fundId)
                        .bind("limit", limit))
                .map(map())
                .all();
    }

    /**
     * What was changed on one thing, the latest first.
     *
     * @param stationId the station the thing belongs to
     * @param subject   the kind of thing
     * @param subjectId the thing
     * @return the entries
     */
    public List<FinanceChange> ofSubject(int stationId, ChangeSubject subject, int subjectId) {
        return query("""
                SELECT %s FROM finance_change
                WHERE station_id = :station_id AND subject = :subject AND subject_id = :subject_id
                ORDER BY happened_at DESC, id DESC;""", COLUMNS)
                .single(call().bind("station_id", stationId)
                        .bind("subject", subject)
                        .bind("subject_id", subjectId))
                .map(map())
                .all();
    }

    /**
     * Removes the entries on a member's bank details, as the member goes for good.
     *
     * @param memberId the member
     */
    public void forgetBankOf(int memberId) {
        query("DELETE FROM finance_change WHERE subject = 'MEMBER_BANK' AND subject_member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .delete();
    }

    private static RowMapping<FinanceChange> map() {
        return row -> new FinanceChange(
                row.getInt("id"),
                row.getObject("account_id", Integer.class),
                row.getObject("fund_id", Integer.class),
                row.getObject("budget_id", Integer.class),
                row.getEnum("subject", ChangeSubject.class),
                row.getObject("subject_id", Integer.class),
                row.getObject("booking_year", Integer.class),
                row.getObject("booking_number", Integer.class),
                row.getEnum("action", ChangeAction.class),
                row.getEnum("actor_kind", ChangeActorKind.class),
                row.getString("actor_name"),
                row.getString("partner_name"),
                row.getString("label"),
                fields(row.getString("before")),
                fields(row.getString("after")),
                row.get("happened_at", INSTANT_TIMESTAMP));
    }

    private static @Nullable String json(@Nullable Map<String, Object> fields) {
        if (fields == null) return null;
        return Json.MAPPER.writeValueAsString(fields);
    }

    private static @Nullable Map<String, Object> fields(@Nullable String json) {
        if (json == null) return null;
        try {
            return Json.MAPPER.readValue(json, FIELDS);
        } catch (JacksonException unreadable) {
            return null;
        }
    }

    private static String nameOf(ChangeActor actor) {
        return switch (actor) {
            case ChangeActor.Member member -> member.name();
            case ChangeActor.Partner partner -> partner.reportedName();
            case ChangeActor.Automatic automatic -> automatic.reason();
        };
    }

    private static @Nullable UUID partnerOf(ChangeActor actor) {
        return actor instanceof ChangeActor.Partner partner ? partner.stationUid() : null;
    }

    private static String partnerNameOf(ChangeActor actor) {
        return actor instanceof ChangeActor.Partner partner ? partner.partnerName() : "";
    }
}
