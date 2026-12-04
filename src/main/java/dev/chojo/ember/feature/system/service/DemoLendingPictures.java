/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.function.Consumer;

import javax.imageio.ImageIO;

/**
 * The pictures of the partner's beer tent furniture, drawn here so the demo needs no photo anyone else
 * took: a table, a bench and the set of one table between two benches, each seen from the side.
 */
final class DemoLendingPictures {
    private static final int WIDTH = 480;
    private static final int HEIGHT = 320;
    private static final Color BACKGROUND = new Color(0xF4, 0xEF, 0xE6);
    private static final Color GROUND = new Color(0xD9, 0xCF, 0xBE);
    private static final Color WOOD = new Color(0xB4, 0x7A, 0x3C);
    private static final Color WOOD_EDGE = new Color(0x7C, 0x4F, 0x22);
    private static final Color STEEL = new Color(0x5B, 0x62, 0x6B);

    private DemoLendingPictures() {}

    /** A beer table: a long wooden top on two folding steel legs. */
    static byte[] table() {
        return draw(g -> furniture(g, 60, 420, 120, 18, 250));
    }

    /** A beer bench: a narrow wooden seat, lower than the table, on two folding steel legs. */
    static byte[] bench() {
        return draw(g -> furniture(g, 60, 420, 180, 14, 250));
    }

    /** One table between two benches, as a set is put up. */
    static byte[] set() {
        return draw(g -> {
            furniture(g, 20, 440, 190, 12, 250);
            furniture(g, 60, 420, 120, 18, 250);
            furniture(g, 40, 440, 205, 12, 265);
        });
    }

    /**
     * A wooden top on two steel legs standing on the ground line.
     *
     * @param g         where it is drawn
     * @param left      where the top starts
     * @param right     where the top ends
     * @param top       the upper edge of the top
     * @param thickness how thick the top is
     * @param floor     where the legs stand
     */
    private static void furniture(Graphics2D g, int left, int right, int top, int thickness, int floor) {
        g.setColor(STEEL);
        int legInset = (right - left) / 6;
        for (int leg : new int[] {left + legInset, right - legInset}) {
            g.fillPolygon(
                    new int[] {leg - 3, leg + 3, leg + 22, leg + 14, leg - 14, leg - 22},
                    new int[] {top + thickness, top + thickness, floor, floor, floor, floor},
                    6);
        }
        g.setColor(WOOD);
        g.fillRoundRect(left, top, right - left, thickness, 6, 6);
        g.setColor(WOOD_EDGE);
        g.drawRoundRect(left, top, right - left, thickness, 6, 6);
    }

    private static byte[] draw(Consumer<Graphics2D> painter) {
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, WIDTH, HEIGHT);
            g.setColor(GROUND);
            g.fillRect(0, 245, WIDTH, HEIGHT - 245);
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
