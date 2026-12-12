/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.repository;

import dev.chojo.ember.feature.lending.entity.AgreementSettings;
import dev.chojo.ember.feature.lending.entity.AgreementSignature;
import dev.chojo.ember.feature.lending.entity.AgreementSigningWay;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

import static de.chojo.sadu.queries.api.call.Call.call;
import static de.chojo.sadu.queries.api.query.Query.query;

/** Data access for the rental agreements of guest loans: the station's setting and the borrowers' signatures. */
@Singleton
public class LendingAgreementRepository {

    /**
     * @param stationId the station
     * @return whether it has its guests sign an agreement, empty where it set nothing up
     */
    public Optional<AgreementSettings> findSettings(int stationId) {
        return query(
                        "SELECT %s FROM lending_agreement_settings WHERE station_id = :station_id;",
                        AgreementSettings.COLUMNS)
                .single(call().bind("station_id", stationId))
                .map(AgreementSettings.map())
                .first();
    }

    /**
     * Writes a station's setting, replacing what was there.
     *
     * @param settings the setting
     */
    public void saveSettings(AgreementSettings settings) {
        query("""
                INSERT INTO lending_agreement_settings(station_id, template_id, signed_before_handout)
                VALUES (:station_id, :template_id, :signed_before_handout)
                ON CONFLICT (station_id) DO UPDATE SET template_id = :template_id,
                    signed_before_handout = :signed_before_handout, updated_at = now();""")
                .single(call().bind("station_id", settings.stationId())
                        .bind("template_id", settings.templateId())
                        .bind("signed_before_handout", settings.signedBeforeHandout()))
                .insert();
    }

    /**
     * Records the borrower's signature on an agreement.
     *
     * @param loanId          the loan
     * @param documentId      the agreement
     * @param way             how it was signed
     * @param signerName      the name signed under
     * @param statement       what the borrower confirmed
     * @param picture         the cleaned picture
     * @param mail            the confirmed address, for a signature by link
     * @param submitterHash   the hashed network address, for a signature by link
     * @param witnessMemberId the witness, for a witnessed signature
     * @param sealedSha256    the SHA-256 of the sealed agreement
     * @return the signature, empty where the agreement was signed already
     */
    public Optional<AgreementSignature> record(
            int loanId,
            int documentId,
            AgreementSigningWay way,
            String signerName,
            String statement,
            byte[] picture,
            @Nullable String mail,
            @Nullable String submitterHash,
            @Nullable Integer witnessMemberId,
            String sealedSha256) {
        return query("""
                        INSERT INTO lending_agreement_signature(request_id, document_id, way, signer_name, statement,
                                                                picture, mail, submitter_hash, witness_member_id,
                                                                sealed_sha256)
                        VALUES (:request_id, :document_id, :way, :signer_name, :statement, :picture, :mail,
                                :submitter_hash, :witness_member_id, :sealed_hash)
                        ON CONFLICT (document_id) DO NOTHING
                        RETURNING %s;""", AgreementSignature.COLUMNS)
                .single(call().bind("request_id", loanId)
                        .bind("document_id", documentId)
                        .bind("way", way)
                        .bind("signer_name", signerName)
                        .bind("statement", statement)
                        .bind("picture", picture)
                        .bind("mail", mail)
                        .bind("submitter_hash", submitterHash)
                        .bind("witness_member_id", witnessMemberId)
                        .bind("sealed_hash", sealedSha256))
                .map(AgreementSignature.map())
                .first();
    }

    /**
     * @param documentId an agreement
     * @return the borrower's signature on it, empty while it is unsigned
     */
    public Optional<AgreementSignature> findByDocument(int documentId) {
        return query(
                        "SELECT %s FROM lending_agreement_signature WHERE document_id = :document_id;",
                        AgreementSignature.COLUMNS)
                .single(call().bind("document_id", documentId))
                .map(AgreementSignature.map())
                .first();
    }
}
