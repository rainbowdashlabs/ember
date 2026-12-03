/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;

import javax.imageio.ImageIO;

/**
 * The pictures of the demo's picture questions, drawn here so the demo needs no picture anyone else made.
 *
 * <p>The places of the distributor match the markers the demo question names: the inlet on the left at a
 * fraction of 0.12 of the width, the middle outlet on the right at 0.86, the upper outlet at 0.86 and a
 * fifth of the height.
 */
final class DemoQuizPictures {
    private static final Color RED = new Color(0xC7, 0x11, 0x00);
    private static final Color GREEN = new Color(0x00, 0x8A, 0x3E);

    private DemoQuizPictures() {}

    /** A distributor seen from above: one inlet and three outlets. */
    static byte[] distributor() {
        return draw(800, 500, g -> {
            g.setColor(new Color(0xEA, 0xEA, 0xEA));
            g.fillRect(0, 0, 800, 500);
            g.setColor(new Color(0x9A, 0x9A, 0x9A));
            g.fillRoundRect(200, 150, 400, 200, 30, 30);
            g.setColor(Color.DARK_GRAY);
            g.setStroke(new BasicStroke(6));
            g.drawRoundRect(200, 150, 400, 200, 30, 30);
            coupling(g, 96, 250, 70);
            coupling(g, 688, 100, 50);
            coupling(g, 688, 250, 70);
            coupling(g, 688, 400, 50);
            g.setStroke(new BasicStroke(5));
            g.drawLine(200, 250, 131, 250);
            g.drawLine(600, 100, 663, 100);
            g.drawLine(600, 250, 653, 250);
            g.drawLine(600, 400, 663, 400);
        });
    }

    /** A sign marking a hydrant: white with a red border and a large H. */
    static byte[] hydrantSign() {
        return draw(400, 300, g -> {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, 400, 300);
            g.setColor(RED);
            g.setStroke(new BasicStroke(24));
            g.drawRect(12, 12, 376, 276);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 180));
            g.drawString("H", 140, 215);
        });
    }

    /** A rescue sign: green with a white cross. */
    static byte[] rescueSign() {
        return draw(300, 300, g -> {
            g.setColor(GREEN);
            g.fillRect(0, 0, 300, 300);
            g.setColor(Color.WHITE);
            g.fillRect(120, 50, 60, 200);
            g.fillRect(50, 120, 200, 60);
        });
    }

    /** A fire safety sign: red with a white flame. */
    static byte[] fireSafetySign() {
        return draw(300, 300, g -> {
            g.setColor(RED);
            g.fillRect(0, 0, 300, 300);
            g.setColor(Color.WHITE);
            g.fillPolygon(new int[] {150, 210, 190, 150, 110, 90}, new int[] {50, 170, 240, 250, 240, 170}, 6);
        });
    }

    private static void coupling(Graphics2D g, int x, int y, int size) {
        g.setColor(new Color(0x6A, 0x6A, 0x6A));
        g.fillOval(x - size / 2, y - size / 2, size, size);
        g.setColor(Color.DARK_GRAY);
        g.drawOval(x - size / 2, y - size / 2, size, size);
    }

    private static byte[] draw(int width, int height, Consumer<Graphics2D> painter) {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            painter.accept(g);
        } finally {
            g.dispose();
        }
        var out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, "png", out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }
}
