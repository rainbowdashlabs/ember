/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores the holders a station's money belongs to. */
@Singleton
public class FinanceHolderRepository {
    private static final String COLUMNS = """
            id, station_id, name, address, tax_number, tax_office, exemption_kind, exemption_notice_date,
            exemption_period_from, exemption_period_to, exempt_purposes,
            signatory, vat_note, receipt_template_id, created_at""";

    /**
     * The holders of a station, by name.
     *
     * @param stationId the station
     * @return every holder the station keeps
     */
    public List<FinanceHolder> findByStation(int stationId) {
        return query("""
                SELECT
                    %s
                FROM
                    finance_holder
                WHERE station_id = :station_id
                ORDER BY lower(name), id;""", COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(FinanceHolder.map())
                .all();
    }

    /**
     * One holder.
     *
     * @param id the holder
     * @return the holder, empty when there is none of that id
     */
    public Optional<FinanceHolder> findById(int id) {
        return SqlSupport.findById("finance_holder", COLUMNS, id, FinanceHolder.map());
    }

    /**
     * Adds a holder.
     *
     * @param stationId the station keeping it
     * @param draft     its checked values
     * @return the stored holder
     */
    public FinanceHolder create(int stationId, HolderDraft draft) {
        return insertReturning(
                """
                INSERT
                INTO
                    finance_holder(station_id, name, address, tax_number, tax_office, exemption_kind,
                                   exemption_notice_date, exemption_period_from, exemption_period_to,
                                   exempt_purposes, signatory, vat_note, receipt_template_id)
                VALUES
                    (:station_id, :name, :address, :tax_number, :tax_office, :exemption_kind,
                     :exemption_notice_date, :exemption_period_from, :exemption_period_to,
                     :exempt_purposes, :signatory, :vat_note, :receipt_template_id)
                RETURNING %s;""", bindDraft(call().bind("station_id", stationId), draft), FinanceHolder.map(), COLUMNS);
    }

    /**
     * Replaces the values of a holder.
     *
     * @param id    the holder
     * @param draft its checked values
     * @return the stored holder, empty when there is none of that id
     */
    public Optional<FinanceHolder> update(int id, HolderDraft draft) {
        return query("""
                UPDATE finance_holder
                SET name = :name,
                    address = :address,
                    tax_number = :tax_number,
                    tax_office = :tax_office,
                    exemption_kind = :exemption_kind,
                    exemption_notice_date = :exemption_notice_date,
                    exemption_period_from = :exemption_period_from,
                    exemption_period_to = :exemption_period_to,
                    exempt_purposes = :exempt_purposes,
                    signatory = :signatory,
                    vat_note = :vat_note,
                    receipt_template_id = :receipt_template_id
                WHERE id = :id
                RETURNING %s;""", COLUMNS)
                .single(bindDraft(call().bind("id", id), draft))
                .map(FinanceHolder.map())
                .first();
    }

    /**
     * Removes a holder. The schema refuses while an account still belongs to it, so callers ask
     * {@link FinanceAccountRepository#countByHolder} first.
     *
     * @param id        the holder
     * @param stationId the station it belongs to; one of another station is left as it is
     * @return whether a holder was removed
     */
    public boolean delete(int id, int stationId) {
        return SqlSupport.deleteByIdInStation("finance_holder", id, stationId);
    }

    /**
     * Whether a holder issued an invoice or a donation receipt, which keeps it.
     *
     * @param id the holder
     * @return true when it issued one
     */
    public boolean hasDocuments(int id) {
        return SqlSupport.exists("SELECT 1 FROM finance_document WHERE holder_id = :id;", call().bind("id", id));
    }

    /**
     * Sets the collective receipt template members draw their own donation receipts of a holder from.
     *
     * @param id         the holder
     * @param templateId the template
     * @return the stored holder, empty when there is none of that id
     */
    public Optional<FinanceHolder> setReceiptTemplate(int id, int templateId) {
        return query("""
                UPDATE finance_holder
                SET receipt_template_id = :template_id
                WHERE id = :id
                RETURNING %s;""", COLUMNS)
                .single(call().bind("id", id).bind("template_id", templateId))
                .map(FinanceHolder.map())
                .first();
    }

    private static Call bindDraft(Call call, HolderDraft draft) {
        return call.bind("name", draft.name())
                .bind("address", Objects.requireNonNullElse(draft.address(), ""))
                .bind("tax_number", draft.taxNumber())
                .bind("tax_office", draft.taxOffice())
                .bind("exemption_kind", draft.exemptionKind())
                .bind("exemption_notice_date", draft.exemptionNoticeDate())
                .bind("exemption_period_from", draft.exemptionPeriodFrom())
                .bind("exemption_period_to", draft.exemptionPeriodTo())
                .bind("exempt_purposes", draft.exemptPurposes())
                .bind("signatory", draft.signatory())
                .bind("vat_note", draft.vatNote())
                .bind("receipt_template_id", draft.receiptTemplateId());
    }
}
