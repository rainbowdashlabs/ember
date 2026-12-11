/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.util.QrCodes;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Draws payment codes: the square a banking app scans to fill in a transfer.
 *
 * <p>The code is drawn at the medium error correction level the EPC format asks for, as a PNG. Nothing
 * about it reaches a bank; it only spares somebody typing an IBAN.
 */
@Singleton
public class PaymentCodeService {
    private static final int SIZE = 320;

    /**
     * An amount a payment code is drawn over, as asked for.
     *
     * @param amountCents the amount in euro cents, null to let the payer type it
     * @return the amount, null where none was asked for
     */
    public static @Nullable Long checkedAmount(@Nullable Long amountCents) {
        return amountCents == null ? null : FinanceAmounts.requirePositive(amountCents);
    }

    /**
     * Draws the payment code of a payment order.
     *
     * @param order the transfer to fill in
     * @return the PNG image
     */
    public byte[] png(PaymentOrder order) {
        var hints = Map.of(
                EncodeHintType.ERROR_CORRECTION,
                ErrorCorrectionLevel.M,
                EncodeHintType.CHARACTER_SET,
                StandardCharsets.UTF_8.name(),
                EncodeHintType.MARGIN,
                2);
        try {
            return QrCodes.png(order.epcPayload(), SIZE, hints);
        } catch (IllegalStateException e) {
            throw FinanceRefusal.PAYMENT_CODE_NOT_DRAWN.raise();
        }
    }
}
