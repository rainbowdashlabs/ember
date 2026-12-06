/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

/** QR codes drawn as square PNG pictures. */
public final class QrCodes {
    private QrCodes() {}

    /**
     * Draws a QR code with the library's defaults.
     *
     * @param text what the code carries
     * @param size its width and height in pixels
     * @return the PNG picture
     * @throws IllegalStateException where the text does not fit a QR code
     */
    public static byte[] png(String text, int size) {
        return png(text, size, Map.of());
    }

    /**
     * Draws a QR code.
     *
     * @param text  what the code carries
     * @param size  its width and height in pixels
     * @param hints how it is drawn, such as its error correction or margin
     * @return the PNG picture
     * @throws IllegalStateException where the text does not fit a QR code
     */
    public static byte[] png(String text, int size, Map<EncodeHintType, ?> hints) {
        try {
            var matrix = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
            var out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("The QR code could not be drawn", e);
        }
    }
}
