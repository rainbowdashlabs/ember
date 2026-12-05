/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.repository;

import de.chojo.sadu.queries.api.call.Call;
import dev.chojo.ember.feature.finance.entity.Counterparty;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.MemberBankDetails;
import dev.chojo.ember.util.sql.SqlSupport;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;
import static dev.chojo.ember.util.sql.SqlSupport.insertReturning;

/** Stores the people and companies money goes to or comes from, and members' bank details. */
@Singleton
public class FinanceAddressBookRepository {
    private static final String COLUMNS = "id, station_id, name, iban, bic, address, email, note, archived, created_at";
    private static final String BANK_COLUMNS = "member_id, account_holder, iban, bic, updated_at";

    /**
     * The counterparties of a station, archived ones last.
     *
     * @param stationId the station
     * @return the counterparties, by name
     */
    public List<Counterparty> findByStation(int stationId) {
        return query("""
                SELECT
                    %s
                FROM
                    finance_counterparty
                WHERE station_id = :station_id
                ORDER BY archived, lower(name), id;""", COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(Counterparty.map())
                .all();
    }

    /**
     * The counterparties of a station in use that carry an IBAN.
     *
     * @param stationId the station
     * @param iban      the IBAN in its electronic form
     * @return the counterparties, by id
     */
    public List<Counterparty> findByIban(int stationId, String iban) {
        return query("""
                SELECT
                    %s
                FROM
                    finance_counterparty
                WHERE station_id = :station_id
                  AND iban = :iban
                  AND NOT archived
                ORDER BY id;""", COLUMNS)
                .single(call().bind("station_id", stationId).bind("iban", iban))
                .map(Counterparty.map())
                .all();
    }

    /**
     * One counterparty.
     *
     * @param id the counterparty
     * @return the counterparty, empty when there is none of that id
     */
    public Optional<Counterparty> findById(int id) {
        return SqlSupport.findById("finance_counterparty", COLUMNS, id, Counterparty.map());
    }

    /**
     * Adds a counterparty.
     *
     * @param stationId the station keeping it
     * @param draft     its checked values, the IBAN already in its electronic form
     * @return the stored counterparty
     */
    public Counterparty create(int stationId, CounterpartyDraft draft) {
        return insertReturning(
                """
                INSERT
                INTO
                    finance_counterparty(station_id, name, iban, bic, address, email, note)
                VALUES
                    (:station_id, :name, :iban, :bic, :address, :email, :note)
                RETURNING %s;""", bindDraft(call().bind("station_id", stationId), draft), Counterparty.map(), COLUMNS);
    }

    /**
     * Replaces the values of a counterparty.
     *
     * @param id    the counterparty
     * @param draft its checked values
     * @return the stored counterparty, empty when there is none of that id
     */
    public Optional<Counterparty> update(int id, CounterpartyDraft draft) {
        return query("""
                UPDATE finance_counterparty
                SET name = :name,
                    iban = :iban,
                    bic = :bic,
                    address = :address,
                    email = :email,
                    note = :note
                WHERE id = :id
                RETURNING %s;""", COLUMNS)
                .single(bindDraft(call().bind("id", id), draft))
                .map(Counterparty.map())
                .first();
    }

    /**
     * Sets whether a counterparty is archived.
     *
     * @param id       the counterparty
     * @param archived the new state
     * @return whether a counterparty was changed
     */
    public boolean setArchived(int id, boolean archived) {
        return query("UPDATE finance_counterparty SET archived = :archived WHERE id = :id;")
                .single(call().bind("id", id).bind("archived", archived))
                .update()
                .changed();
    }

    /**
     * Removes a counterparty.
     *
     * @param id        the counterparty
     * @param stationId the station it belongs to; one of another station is left as it is
     * @return whether a counterparty was removed
     */
    public boolean delete(int id, int stationId) {
        return SqlSupport.deleteByIdInStation("finance_counterparty", id, stationId);
    }

    /**
     * A member's bank details.
     *
     * @param memberId the member
     * @return the details, empty when the member gave none
     */
    public Optional<MemberBankDetails> bankOf(int memberId) {
        return query("SELECT %s FROM finance_member_bank WHERE member_id = :member_id;", BANK_COLUMNS)
                .single(call().bind("member_id", memberId))
                .map(MemberBankDetails.map())
                .first();
    }

    /**
     * The bank details of the current members of a station.
     *
     * @param stationId the station
     * @return one entry per member who has bank details
     */
    public List<MemberBankDetails> banksAt(int stationId) {
        return query("""
                SELECT
                    b.member_id, b.account_holder, b.iban, b.bic, b.updated_at
                FROM
                    finance_member_bank b
                    JOIN station_member m ON m.id = b.member_id
                WHERE m.station_id = :station_id;""")
                .single(call().bind("station_id", stationId))
                .map(MemberBankDetails.map())
                .all();
    }

    /**
     * Stores a member's bank details, replacing the ones given before.
     *
     * @param memberId      the member
     * @param accountHolder the name the account is held in
     * @param iban          the IBAN in its electronic form
     * @param bic           the BIC, or null
     * @return the stored details
     */
    public MemberBankDetails saveBank(int memberId, String accountHolder, String iban, @Nullable String bic) {
        return query("""
                INSERT INTO finance_member_bank(member_id, account_holder, iban, bic)
                VALUES (:member_id, :account_holder, :iban, :bic)
                ON CONFLICT (member_id) DO UPDATE
                    SET account_holder = excluded.account_holder,
                        iban = excluded.iban,
                        bic = excluded.bic,
                        updated_at = now()
                RETURNING %s;""", BANK_COLUMNS)
                .single(call().bind("member_id", memberId)
                        .bind("account_holder", accountHolder)
                        .bind("iban", iban)
                        .bind("bic", bic))
                .map(MemberBankDetails.map())
                .first()
                .orElseThrow();
    }

    /**
     * Removes a member's bank details.
     *
     * @param memberId the member
     * @return whether details were removed
     */
    public boolean deleteBank(int memberId) {
        return query("DELETE FROM finance_member_bank WHERE member_id = :member_id;")
                .single(call().bind("member_id", memberId))
                .delete()
                .changed();
    }

    private static Call bindDraft(Call call, CounterpartyDraft draft) {
        return call.bind("name", draft.name())
                .bind("iban", draft.iban())
                .bind("bic", draft.bic())
                .bind("address", Objects.requireNonNullElse(draft.address(), ""))
                .bind("email", draft.email())
                .bind("note", Objects.requireNonNullElse(draft.note(), ""));
    }
}
