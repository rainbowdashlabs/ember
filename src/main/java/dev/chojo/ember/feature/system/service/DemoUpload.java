/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.system.service;

import io.javalin.http.UploadedFile;
import jakarta.servlet.http.Part;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Collection;
import java.util.List;

/**
 * A file the demo hands to a service as if somebody had uploaded it, so it passes the same intake as a file
 * that came in through a request: its type is checked, its size counted and its bytes kept.
 *
 * <p>Only the parts of a multipart upload an intake reads are there. It carries no headers, and it is never
 * written to disk.
 */
final class DemoUpload implements Part {
    private final String fileName;
    private final String contentType;
    private final byte[] data;

    private DemoUpload(String fileName, String contentType, byte[] data) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.data = data;
    }

    /**
     * A file as an upload hands it over.
     *
     * @param fileName    the name it was uploaded under
     * @param contentType what kind of file it is
     * @param data        its bytes
     * @return the uploaded file
     */
    static UploadedFile of(String fileName, String contentType, byte[] data) {
        return new UploadedFile(new DemoUpload(fileName, contentType, data));
    }

    @Override
    public InputStream getInputStream() {
        return new ByteArrayInputStream(data);
    }

    @Override
    public String getContentType() {
        return contentType;
    }

    @Override
    public String getName() {
        return "file";
    }

    @Override
    public String getSubmittedFileName() {
        return fileName;
    }

    @Override
    public long getSize() {
        return data.length;
    }

    /** Refuses to write the file anywhere: a demo upload stays in memory. */
    @Override
    public void write(String target) {
        throw new UnsupportedOperationException("A demo upload is never written to disk");
    }

    @Override
    public void delete() {}

    @Override
    public String getHeader(String name) {
        return null;
    }

    @Override
    public Collection<String> getHeaders(String name) {
        return List.of();
    }

    @Override
    public Collection<String> getHeaderNames() {
        return List.of();
    }
}
