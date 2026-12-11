/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.ReaderException;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import dev.chojo.ember.feature.finance.entity.Bic;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import dev.chojo.ember.feature.finance.entity.ReadingSource;
import dev.chojo.ember.util.PixelBudget;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.jspecify.annotations.Nullable;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Reads the payment code a supplier prints on an invoice (EPC069-12, known as "GiroCode"): the recipient, their
 * IBAN and BIC, and the amount. Only the first page of a PDF is looked at, drawn at a resolution a printed code
 * can be read at and held to the pixel budget, and a picture is measured before it is decoded.
 *
 * <p>A code that is not a payment code, or one in another currency, reads as nothing, and so does any failure:
 * reading the code is a convenience and never a reason to refuse the file.
 */
final class PaymentCodeScan {
    private static final int DPI = 150;
    private static final String SERVICE_TAG = "BCD";
    private static final String CREDIT_TRANSFER = "SCT";
    private static final String EURO = "EUR";
    private static final Map<DecodeHintType, Object> HINTS = Map.of(
            DecodeHintType.TRY_HARDER, Boolean.TRUE, DecodeHintType.POSSIBLE_FORMATS, List.of(BarcodeFormat.QR_CODE));

    private PaymentCodeScan() {}

    /**
     * Reads the payment code on the first page of a PDF.
     *
     * @param document the PDF, already open
     * @return what the code carries, empty where there is none
     */
    static Optional<InvoiceReading> fromPdf(PDDocument document) {
        if (document.getNumberOfPages() == 0) return Optional.empty();
        try {
            var page = document.getPage(0);
            float scale = PixelBudget.pageScale(page.getCropBox(), DPI);
            var image = new PDFRenderer(document).renderImage(0, scale, ImageType.GRAY);
            return fromImage(image);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * Reads the payment code in a picture, measured before it is decoded.
     *
     * @param data the picture's bytes
     * @return what the code carries, empty where there is none
     */
    static Optional<InvoiceReading> fromPicture(byte[] data) {
        try {
            var image = PixelBudget.read(data);
            return image == null ? Optional.empty() : fromImage(image);
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    private static Optional<InvoiceReading> fromImage(BufferedImage image) {
        var bitmap = new BinaryBitmap(new HybridBinarizer(new BufferedImageLuminanceSource(image)));
        try {
            return parse(new QRCodeReader().decode(bitmap, HINTS).getText());
        } catch (ReaderException e) {
            return Optional.empty();
        }
    }

    /**
     * Reads the content of a payment code.
     *
     * <p>The lines are fixed by the format: service tag, version, character set, identification, BIC, name, IBAN,
     * amount, and then purpose, reference and text, which are not invoice values and are left alone.
     *
     * @param payload the text the code holds
     * @return what it carries, empty for anything that is not a euro credit transfer with a valid IBAN
     */
    static Optional<InvoiceReading> parse(@Nullable String payload) {
        if (payload == null) return Optional.empty();
        var lines = payload.split("\r?\n", -1);
        if (lines.length < 7 || !SERVICE_TAG.equals(lines[0].strip()) || !CREDIT_TRANSFER.equals(lines[3].strip())) {
            return Optional.empty();
        }
        var iban = Iban.parse(lines[6]);
        if (iban.isEmpty()) return Optional.empty();
        Long cents = null;
        if (lines.length > 7 && !lines[7].isBlank()) {
            String amount = lines[7].strip();
            if (!amount.startsWith(EURO)) return Optional.empty();
            cents = EInvoiceValues.cents(amount.substring(EURO.length()));
        }
        return Optional.of(new InvoiceReading(
                ReadingSource.PAYMENT_CODE,
                null,
                null,
                null,
                cents,
                null,
                null,
                EInvoiceValues.name(lines[5]),
                iban.get().value(),
                lines[4].isBlank() ? null : Bic.parse(lines[4]).orElse(null)));
    }
}
