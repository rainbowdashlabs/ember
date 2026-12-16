/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceLine;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import dev.chojo.ember.feature.finance.entity.ReadingSource;
import dev.chojo.ember.util.Json;
import org.apache.pdfbox.cos.COSName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static dev.chojo.ember.feature.finance.service.InvoiceSamples.BIC;
import static dev.chojo.ember.feature.finance.service.InvoiceSamples.IBAN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What is read from an invoice's file: e-invoices in both syntaxes, payment codes, and nothing from the rest. */
class InvoiceFileReaderTest {
    private final InvoiceFileReader reader = new InvoiceFileReader();

    private InvoiceReading read(byte[] data, String type, InvoiceDirection direction) {
        return reader.read(data, type, direction).orElseThrow();
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    /** A Factur-X PDF carries its invoice as XML; everything an incoming invoice needs is read from it. */
    @Test
    void aFacturXPdfIsReadFromItsEmbeddedInvoice() {
        var reading = read(
                InvoiceSamples.facturX(InvoiceSamples.crossIndustry("EUR", "19")),
                "application/pdf",
                InvoiceDirection.INCOMING);

        assertEquals(
                new InvoiceReading(
                        ReadingSource.E_INVOICE,
                        "RE-2026-0815",
                        LocalDate.of(2026, 11, 15),
                        LocalDate.of(2026, 12, 15),
                        11_900L,
                        1_900L,
                        190,
                        "Feuerwehrbedarf Müller GmbH",
                        IBAN,
                        BIC),
                reading);
    }

    /** On an outgoing invoice the buyer is read, and the account, the station's own, is not. */
    @Test
    void anOutgoingInvoiceNamesTheBuyerAndNoAccount() {
        var reading =
                read(utf8(InvoiceSamples.crossIndustry("EUR", "19")), "application/xml", InvoiceDirection.OUTGOING);

        assertEquals("Förderverein Feuerwehr Musterstadt", reading.partyName());
        assertNull(reading.iban());
        assertNull(reading.bic());
        assertEquals(11_900L, reading.amountCents());
    }

    /** An XRechnung in the UBL syntax arrives as plain XML. */
    @Test
    void anXRechnungInUblIsRead() {
        var reading = read(utf8(InvoiceSamples.ubl()), "application/xml", InvoiceDirection.INCOMING);

        assertEquals(ReadingSource.E_INVOICE, reading.source());
        assertEquals("4711", reading.invoiceNumber());
        assertEquals(LocalDate.of(2026, 11, 20), reading.invoiceDate());
        assertEquals(LocalDate.of(2026, 12, 4), reading.dueDate());
        assertEquals(5_350L, reading.amountCents());
        assertEquals(350L, reading.vatCents());
        assertEquals(70, reading.vatRatePermille());
        assertEquals("Schlauchwerk Nord GmbH", reading.partyName());
        assertEquals(IBAN, reading.iban());
        assertEquals(BIC, reading.bic());
    }

    /**
     * The positions of a cross industry invoice are read with quantity, unit, prices and rate; a unit price finer
     * than a cent is left out, the rest of the position stays.
     */
    @Test
    void theLinesOfACrossIndustryInvoiceAreRead() {
        var reading = read(utf8(InvoiceSamples.crossIndustryWithLines()), "application/xml", InvoiceDirection.INCOMING);

        assertEquals(
                List.of(
                        new InvoiceLine("Feuerwehrhelm F1", "2", "C62", 4_000L, 8_000L, 190),
                        new InvoiceLine("Montage", "1.5", "HUR", null, 2_000L, 190)),
                reading.lines());
    }

    /** The positions of an XRechnung in UBL are read, a discount with its negative amount. */
    @Test
    void theLinesOfAnXRechnungAreRead() {
        var reading = read(utf8(InvoiceSamples.ubl()), "application/xml", InvoiceDirection.INCOMING);

        assertEquals(
                List.of(
                        new InvoiceLine("C-Schlauch 20 m", "20", "MTR", 275L, 5_500L, 70),
                        new InvoiceLine("Treuerabatt", "1", "C62", -500L, -500L, 70)),
                reading.lines());
    }

    /**
     * In another currency a position keeps its name, quantity and rate but no amounts; a price per hundred units is
     * no unit price; a name too long is cut rather than the position dropped, and a nameless position is left out.
     */
    @Test
    void positionsKeepWhatIsExact() {
        String longName = "Schlauch ".repeat(40);
        String xml = InvoiceSamples.crossIndustryWithLines()
                .replace(
                        "<ram:ChargeAmount>40.00</ram:ChargeAmount>",
                        "<ram:ChargeAmount>40.00</ram:ChargeAmount><ram:BasisQuantity unitCode=\"C62\">100</ram:BasisQuantity>")
                .replace("<ram:Name>Montage</ram:Name>", "<ram:Name>" + longName + "</ram:Name>");
        String nameless = InvoiceSamples.crossIndustryWithLines().replace("<ram:Name>Montage</ram:Name>", "");

        var lines =
                read(utf8(xml), "application/xml", InvoiceDirection.INCOMING).lines();
        var foreign = read(utf8(xml.replace(">EUR<", ">CHF<")), "application/xml", InvoiceDirection.INCOMING)
                .lines();

        assertNull(lines.getFirst().unitPriceCents());
        assertEquals(8_000L, lines.getFirst().netCents());
        assertEquals(200, lines.get(1).name().length());
        assertTrue(lines.get(1).name().endsWith("…"));
        assertEquals(new InvoiceLine("Feuerwehrhelm F1", "2", "C62", null, null, 190), foreign.getFirst());
        assertEquals(
                1,
                read(utf8(nameless), "application/xml", InvoiceDirection.INCOMING)
                        .lines()
                        .size());
    }

    /** An invoice with more positions than are kept keeps the first ones. */
    @Test
    void positionsAreCapped() {
        String item = InvoiceSamples.crossIndustryWithLines();
        int start = item.indexOf("<ram:IncludedSupplyChainTradeLineItem>");
        int end = item.indexOf("</ram:IncludedSupplyChainTradeLineItem>")
                + "</ram:IncludedSupplyChainTradeLineItem>".length();
        String one = item.substring(start, end);
        String many = item.substring(0, start) + one.repeat(600) + item.substring(end);

        assertEquals(
                500,
                read(utf8(many), "application/xml", InvoiceDirection.INCOMING)
                        .lines()
                        .size());
    }

    /** A payment code has no positions, and a reading kept before positions were read has none either. */
    @Test
    void aReadingWithoutPositionsHasNone() {
        var reading = read(
                InvoiceSamples.pdfWithPaymentCode(InvoiceSamples.order()),
                "application/pdf",
                InvoiceDirection.INCOMING);

        assertEquals(List.of(), reading.lines());
        assertEquals(
                List.of(),
                Json.MAPPER
                        .readValue("{\"source\":\"E_INVOICE\",\"invoiceNumber\":\"1\"}", InvoiceReading.class)
                        .lines());
    }

    /** Amounts in another currency are left out, and so is a rate where an invoice has several. */
    @Test
    void foreignAmountsAndMixedRatesAreLeftOut() {
        var foreign =
                read(utf8(InvoiceSamples.crossIndustry("CHF", "19")), "application/xml", InvoiceDirection.INCOMING);
        var mixed = read(
                utf8(InvoiceSamples.crossIndustry("EUR", "19", "7")), "application/xml", InvoiceDirection.INCOMING);

        assertNull(foreign.amountCents());
        assertNull(foreign.vatCents());
        assertEquals("RE-2026-0815", foreign.invoiceNumber());
        assertNull(mixed.vatRatePermille());
        assertEquals(1_900L, mixed.vatCents());
    }

    /** The parser expands no entities: a file asking for one reads as nothing rather than as the server's files. */
    @Test
    void anExternalEntityIsNeverExpanded() {
        assertTrue(reader.read(utf8(InvoiceSamples.withExternalEntity()), "application/xml", InvoiceDirection.INCOMING)
                .isEmpty());
    }

    /** The payment code on a PDF's first page is read for an incoming invoice, and only for one. */
    @Test
    void thePaymentCodeOfAPdfIsRead() {
        byte[] pdf = InvoiceSamples.pdfWithPaymentCode(InvoiceSamples.order());

        var reading = read(pdf, "application/pdf", InvoiceDirection.INCOMING);

        assertEquals(
                new InvoiceReading(
                        ReadingSource.PAYMENT_CODE,
                        null,
                        null,
                        null,
                        11_900L,
                        null,
                        null,
                        "Feuerwehrbedarf Müller GmbH",
                        IBAN,
                        BIC),
                reading);
        assertTrue(
                reader.read(pdf, "application/pdf", InvoiceDirection.OUTGOING).isEmpty());
    }

    /** A photographed or scanned picture of a payment code reads like a PDF's. */
    @Test
    void thePaymentCodeOfAPictureIsRead() {
        byte[] png = new PaymentCodeService().png(InvoiceSamples.order());

        assertEquals(IBAN, read(png, "image/png", InvoiceDirection.INCOMING).iban());
    }

    /** A plain PDF, broken bytes, an empty file or a foreign XML carry nothing to read. */
    @Test
    void anythingElseReadsAsNothing() {
        byte[] plain = InvoiceSamples.facturX("<note>nothing</note>");

        assertTrue(
                reader.read(plain, "application/pdf", InvoiceDirection.INCOMING).isEmpty());
        assertTrue(reader.read(utf8("%PDF-1.7 broken"), "application/pdf", InvoiceDirection.INCOMING)
                .isEmpty());
        assertTrue(reader.read(new byte[0], null, InvoiceDirection.INCOMING).isEmpty());
        assertTrue(reader.read(utf8("<html><body>Rechnung</body></html>"), "text/html", InvoiceDirection.INCOMING)
                .isEmpty());
    }

    /** A payment code is a euro credit transfer to a valid IBAN, or nothing. */
    @Test
    void onlyAEuroCreditTransferIsAPaymentCode() {
        String valid = InvoiceSamples.order().epcPayload();

        assertTrue(PaymentCodeScan.parse(valid).isPresent());
        assertTrue(
                PaymentCodeScan.parse(valid.replace("EUR119.00", "USD119.00")).isEmpty());
        assertTrue(PaymentCodeScan.parse(valid.replace(IBAN, "DE00000000000000000000"))
                .isEmpty());
        assertTrue(PaymentCodeScan.parse("https://example.org").isEmpty());
        assertNull(PaymentCodeScan.parse(valid.replace("EUR119.00", ""))
                .orElseThrow()
                .amountCents());
    }

    /**
     * A highly compressed embedded invoice is unpacked no further than the limit and reads as nothing, and a
     * stream behind a filter other than a single Flate filter is not unpacked at all. An invoice stored plain or
     * packed with a single Flate filter, as real e-invoices are, still reads.
     */
    @Test
    void anEmbeddedFileThatUnpacksTooFarReadsAsNothing() {
        byte[] bomb = InvoiceSamples.deflatedBomb(1L << 30);

        assertTrue(reader.read(
                        InvoiceSamples.facturXStored(bomb, COSName.FLATE_DECODE),
                        "application/pdf",
                        InvoiceDirection.INCOMING)
                .isEmpty());
        assertTrue(reader.read(
                        InvoiceSamples.facturXStored(bomb, COSName.LZW_DECODE),
                        "application/pdf",
                        InvoiceDirection.INCOMING)
                .isEmpty());
        byte[] plain = InvoiceSamples.crossIndustry("EUR", "19").getBytes(StandardCharsets.UTF_8);
        assertEquals(
                "RE-2026-0815",
                read(InvoiceSamples.facturXStored(plain, null), "application/pdf", InvoiceDirection.INCOMING)
                        .invoiceNumber());
        assertEquals(
                "RE-2026-0815",
                read(
                                InvoiceSamples.facturXStored(InvoiceSamples.deflated(plain), COSName.FLATE_DECODE),
                                "application/pdf",
                                InvoiceDirection.INCOMING)
                        .invoiceNumber());
    }

    /**
     * An invoice without a currency has no amount read; a VAT of zero is read; of two tax totals the one in euros
     * is taken.
     */
    @Test
    void amountsAreReadOnlyInEurosAndAZeroVatCounts() {
        String invoice = InvoiceSamples.crossIndustry("EUR", "19");
        String noCurrency = invoice.replace("<ram:InvoiceCurrencyCode>EUR</ram:InvoiceCurrencyCode>", "");
        String zeroVat = invoice.replace(">19.00</ram:TaxTotalAmount>", ">0.00</ram:TaxTotalAmount>");
        String twoTotals = invoice.replace(
                "<ram:TaxTotalAmount currencyID=\"EUR\">19.00</ram:TaxTotalAmount>",
                "<ram:TaxTotalAmount currencyID=\"CHF\">18.20</ram:TaxTotalAmount>"
                        + "<ram:TaxTotalAmount currencyID=\"EUR\">19.00</ram:TaxTotalAmount>");

        var withoutCurrency = read(utf8(noCurrency), "application/xml", InvoiceDirection.INCOMING);
        assertNull(withoutCurrency.amountCents());
        assertNull(withoutCurrency.vatCents());
        assertEquals("RE-2026-0815", withoutCurrency.invoiceNumber());
        assertEquals(
                0L,
                read(utf8(zeroVat), "application/xml", InvoiceDirection.INCOMING)
                        .vatCents());
        assertEquals(
                1_900L,
                read(utf8(twoTotals), "application/xml", InvoiceDirection.INCOMING)
                        .vatCents());
    }
}
