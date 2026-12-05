/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
    private static final long PAYMENT_LIMIT_CENTS = 99_999_999_999L;

    /**
     * An amount a payment code is drawn over, as asked for.
     *
     * @param amountCents the amount in euro cents, null to let the payer type it
     * @return the amount, null where none was asked for
     */
    public static @Nullable Long checkedAmount(@Nullable Long amountCents) {
        if (amountCents == null) return null;
        if (amountCents <= 0) throw FinanceRefusal.PAYMENT_AMOUNT_NOT_POSITIVE.raise();
        if (amountCents > PAYMENT_LIMIT_CENTS) throw FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH.raise();
        return amountCents;
    }

    /**
     * Draws the payment code of a payment order.
     *
     * @param order the transfer to fill in
     * @return the PNG image
     */
    public byte[] png(PaymentOrder order) {
        try {
            var hints = Map.of(
                    EncodeHintType.ERROR_CORRECTION,
                    ErrorCorrectionLevel.M,
                    EncodeHintType.CHARACTER_SET,
                    StandardCharsets.UTF_8.name(),
                    EncodeHintType.MARGIN,
                    2);
            var matrix = new QRCodeWriter().encode(order.epcPayload(), BarcodeFormat.QR_CODE, SIZE, SIZE, hints);
            var out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw FinanceRefusal.PAYMENT_CODE_NOT_DRAWN.raise();
        }
    }
}
