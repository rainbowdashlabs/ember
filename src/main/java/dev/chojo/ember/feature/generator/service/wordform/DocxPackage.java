/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.generator.service.wordform;

import dev.chojo.ember.util.OfficePackage;

import java.io.IOException;

/** The parts of a Word document. */
final class DocxPackage extends OfficePackage {
    /** The part holding the body of the document. */
    static final String BODY = "word/document.xml";

    /** The part holding the styles of the document. */
    static final String STYLES = "word/styles.xml";

    private DocxPackage(byte[] data) throws IOException {
        super(data, BODY);
    }

    /**
     * @param data the bytes of a Word document
     * @return its parts
     * @throws IOException where it is no zip, holds no body, or unpacks to more than the limits allow
     */
    static DocxPackage read(byte[] data) throws IOException {
        return new DocxPackage(data);
    }
}
