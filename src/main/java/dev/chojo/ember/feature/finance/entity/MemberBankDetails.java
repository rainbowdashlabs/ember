/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * Where money paid to a member goes, such as a reimbursement.
 *
 * @param accountHolder the name the bank account is held in, which need not be the member's
 * @param iban          the IBAN in its electronic form
 */
public record MemberBankDetails(
        int memberId,
        String accountHolder,
        String iban,
        @Nullable String bic,
        Instant updatedAt) {

    /** Reads a row of a member's bank details. */
    public static RowMapping<MemberBankDetails> map() {
        return row -> new MemberBankDetails(
                row.getInt("member_id"),
                row.getString("account_holder"),
                row.getString("iban"),
                row.getString("bic"),
                row.get("updated_at", INSTANT_TIMESTAMP));
    }
}
