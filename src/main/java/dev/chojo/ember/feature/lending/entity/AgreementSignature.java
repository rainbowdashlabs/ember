/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.entity;

import de.chojo.sadu.mapper.rowmapper.RowMapping;
import org.jspecify.annotations.Nullable;

import java.time.Instant;

import static de.chojo.sadu.queries.converter.StandardValueConverter.INSTANT_TIMESTAMP;

/**
 * The borrower's signature on the rental agreement of a guest loan, without the picture.
 *
 * @param loanId          the loan
 * @param documentId      the agreement, whose current version is the sealed, signed one
 * @param way             how it was signed
 * @param signedAt        when
 * @param signerName      the name the borrower signed under
 * @param statement       what the borrower confirmed
 * @param mail            the confirmed address the link went to, for a signature by link
 * @param witnessMemberId the member who witnessed it, for a witnessed signature, or null once they are gone
 * @param sealedSha256    the SHA-256 of the sealed agreement
 */
public record AgreementSignature(
        int loanId,
        int documentId,
        AgreementSigningWay way,
        Instant signedAt,
        String signerName,
        String statement,
        @Nullable String mail,
        @Nullable Integer witnessMemberId,
        String sealedSha256) {

    /** The columns {@link #map()} reads. */
    public static final String COLUMNS =
            "request_id, document_id, way, signed_at, signer_name, statement, mail, witness_member_id, sealed_sha256";

    /** Reads one row. */
    public static RowMapping<AgreementSignature> map() {
        return row -> new AgreementSignature(
                row.getInt("request_id"),
                row.getInt("document_id"),
                row.getEnum("way", AgreementSigningWay.class),
                row.get("signed_at", INSTANT_TIMESTAMP),
                row.getString("signer_name"),
                row.getString("statement"),
                row.getString("mail"),
                row.getObject("witness_member_id", Integer.class),
                row.getString("sealed_sha256"));
    }
}
