/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import jakarta.inject.Singleton;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSArray;
import org.apache.pdfbox.cos.COSDictionary;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSStream;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.common.PDNameTreeNode;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipException;

/**
 * Reads what an invoice's file carries exactly: an e-invoice, or the payment code on its first page. Nothing is
 * guessed from the text.
 *
 * <p>An e-invoice is a ZUGFeRD or Factur-X PDF with its XML embedded, or an XRechnung sent as plain XML. Where a
 * file carries one, its values are taken and the payment code is not looked at. Otherwise the payment code is
 * read, and only for an incoming invoice: on an outgoing one it would be the station's own account.
 *
 * <p>Reading never fails an intake. A file that is too large, broken, encrypted or simply plain reads as nothing,
 * and the invoice waits in the inbox without prefilled values.
 */
@Singleton
public class InvoiceFileReader {
    private static final Logger log = LoggerFactory.getLogger(InvoiceFileReader.class);
    /** The type an e-invoice sent as plain XML is kept as. */
    public static final String E_INVOICE_TYPE = "application/xml";

    /** The largest file looked into; larger ones are kept but not read. */
    static final int MAX_BYTES = 20 * 1024 * 1024;

    private static final String PDF = "application/pdf";
    private static final byte[] PDF_MAGIC = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    private static final Set<String> PICTURES = Set.of("image/png", "image/jpeg");
    private static final List<String> E_INVOICE_NAMES =
            List.of("factur-x.xml", "zugferd-invoice.xml", "xrechnung.xml", "zugferd_invoice.xml");
    private static final int NAME_TREE_DEPTH = 8;

    /**
     * Reads an invoice's file.
     *
     * @param data      the file
     * @param mimeType  the type the intake settled on, or null
     * @param direction which way the invoice's money goes
     * @return what was read, empty where nothing could be
     */
    public Optional<InvoiceReading> read(byte[] data, @Nullable String mimeType, InvoiceDirection direction) {
        if (data.length == 0 || data.length > MAX_BYTES) return Optional.empty();
        try {
            return readAny(data, mimeType, direction).map(InvoiceFileReader::consistent);
        } catch (RuntimeException e) {
            log.debug("Could not read an invoice file", e);
            return Optional.empty();
        }
    }

    /**
     * Whether a file is an e-invoice sent as plain XML, in the cross industry or the UBL syntax.
     *
     * @param data the file
     * @return true for an e-invoice, false for any other XML or anything else
     */
    public boolean isEInvoiceXml(byte[] data) {
        try {
            return EInvoiceXml.isEInvoice(data);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static Optional<InvoiceReading> readAny(
            byte[] data, @Nullable String mimeType, InvoiceDirection direction) {
        if (PDF.equals(mimeType) || startsWith(data, PDF_MAGIC)) return fromPdf(data, direction);
        if (EInvoiceXml.looksLikeXml(data)) return EInvoiceXml.read(data, direction);
        if (direction == InvoiceDirection.INCOMING && mimeType != null && PICTURES.contains(mimeType)) {
            return PaymentCodeScan.fromPicture(data);
        }
        return Optional.empty();
    }

    /** VAT is kept only beside a gross amount it fits into, as an invoice entered by hand has to. */
    private static InvoiceReading consistent(InvoiceReading reading) {
        Long amount = reading.amountCents();
        Long vat = reading.vatCents();
        if (vat == null || (amount != null && vat <= amount)) return reading;
        return new InvoiceReading(
                reading.source(),
                reading.invoiceNumber(),
                reading.invoiceDate(),
                reading.dueDate(),
                amount,
                null,
                reading.vatRatePermille(),
                reading.partyName(),
                reading.iban(),
                reading.bic(),
                reading.lines());
    }

    private static Optional<InvoiceReading> fromPdf(byte[] data, InvoiceDirection direction) {
        try (PDDocument document = Loader.loadPDF(data)) {
            var embedded = embeddedEInvoice(document).flatMap(xml -> EInvoiceXml.read(xml, direction));
            if (embedded.isPresent() || direction != InvoiceDirection.INCOMING) return embedded;
            return PaymentCodeScan.fromPdf(document);
        } catch (InvalidPasswordException e) {
            return Optional.empty();
        } catch (IOException e) {
            log.debug("Could not open an invoice PDF", e);
            return Optional.empty();
        }
    }

    /** The XML a ZUGFeRD or Factur-X PDF carries, chosen by its standard file name before any other XML. */
    private static Optional<byte[]> embeddedEInvoice(PDDocument document) throws IOException {
        PDDocumentNameDictionary names = document.getDocumentCatalog().getNames();
        if (names == null || names.getEmbeddedFiles() == null) return Optional.empty();
        var files = new ArrayList<PDComplexFileSpecification>();
        collect(names.getEmbeddedFiles(), files, 0);
        PDComplexFileSpecification chosen = null;
        for (var file : files) {
            String name = nameOf(file);
            if (E_INVOICE_NAMES.contains(name)) {
                chosen = file;
                break;
            }
            if (chosen == null && name.endsWith(".xml")) chosen = file;
        }
        if (chosen == null) return Optional.empty();
        PDEmbeddedFile embedded =
                chosen.getEmbeddedFileUnicode() != null ? chosen.getEmbeddedFileUnicode() : chosen.getEmbeddedFile();
        if (embedded == null) return Optional.empty();
        return boundedContent(embedded.getCOSObject());
    }

    /**
     * The content of an embedded file, decoded here rather than by the PDF library, which would decode a whole
     * stream into memory before any limit applies: a few kilobytes of compressed zeros can unpack into gigabytes.
     * Only a stream without a filter or with a single Flate filter without a predictor is taken, and it is unpacked
     * no further than the limit. Anything else reads as nothing.
     */
    static Optional<byte[]> boundedContent(COSStream stream) throws IOException {
        var filters = stream.getFilters();
        boolean plain = filters == null || (filters instanceof COSArray array && array.size() == 0);
        boolean flate = COSName.FLATE_DECODE.equals(filters)
                || (filters instanceof COSArray array
                        && array.size() == 1
                        && COSName.FLATE_DECODE.equals(array.getObject(0)));
        if (!plain && !flate) return Optional.empty();
        if (flate && hasPredictor(stream)) return Optional.empty();
        try (var raw = stream.createRawInputStream();
                var in = flate ? new InflaterInputStream(raw) : raw) {
            byte[] content = in.readNBytes(EInvoiceXml.MAX_BYTES + 1);
            return content.length > EInvoiceXml.MAX_BYTES ? Optional.empty() : Optional.of(content);
        } catch (ZipException e) {
            return Optional.empty();
        }
    }

    private static boolean hasPredictor(COSStream stream) {
        var parameters = stream.getDictionaryObject(COSName.DECODE_PARMS, COSName.DP);
        if (parameters instanceof COSArray array) parameters = array.size() == 1 ? array.getObject(0) : array;
        if (parameters == null) return false;
        if (!(parameters instanceof COSDictionary dictionary)) return true;
        return dictionary.getInt(COSName.PREDICTOR, 1) > 1;
    }

    private static void collect(
            PDNameTreeNode<PDComplexFileSpecification> node, List<PDComplexFileSpecification> into, int depth)
            throws IOException {
        if (depth > NAME_TREE_DEPTH) return;
        var here = node.getNames();
        if (here != null) into.addAll(here.values());
        var kids = node.getKids();
        if (kids == null) return;
        for (var kid : kids) collect(kid, into, depth + 1);
    }

    private static String nameOf(PDComplexFileSpecification file) {
        String name = file.getFileUnicode() != null ? file.getFileUnicode() : file.getFilename();
        return name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) return false;
        }
        return true;
    }
}
