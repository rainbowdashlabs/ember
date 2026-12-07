/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.util;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * QR codes of links, drawn as PNG images.
 */
public final class QrCodes {
    private QrCodes() {}

    /**
     * Draws a link as a square QR code.
     *
     * @param link the link to encode
     * @param size the edge length in pixels
     * @return the PNG image
     */
    public static byte[] png(String link, int size) {
        try {
            var matrix = new QRCodeWriter().encode(link, BarcodeFormat.QR_CODE, size, size);
            var out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (WriterException | IOException e) {
            throw new IllegalStateException("The QR code of a link could not be drawn", e);
        }
    }
}
