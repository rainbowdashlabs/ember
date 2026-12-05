/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Small invoice files built in the test, each carrying exactly what one way of reading is about: a Factur-X PDF, an
 * XRechnung in both syntaxes, and a PDF and a picture with a payment code.
 */
public final class InvoiceSamples {
    /** A valid German IBAN, the one the samples pay to. */
    public static final String IBAN = "DE89370400440532013000";

    public static final String BIC = "COBADEFFXXX";

    private InvoiceSamples() {}

    /**
     * A cross industry invoice as Factur-X and XRechnung write it.
     *
     * @param currency the invoice currency
     * @param rates    the tax rates, one tax element each
     */
    public static String crossIndustry(String currency, String... rates) {
        var taxes = new StringBuilder();
        for (String rate : rates) {
            taxes.append("""
                    <ram:ApplicableTradeTax><ram:TypeCode>VAT</ram:TypeCode>\
                    <ram:RateApplicablePercent>%s</ram:RateApplicablePercent></ram:ApplicableTradeTax>""".formatted(rate));
        }
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <rsm:CrossIndustryInvoice
                    xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100"
                    xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100"
                    xmlns:udt="urn:un:unece:uncefact:data:standard:UnqualifiedDataType:100">
                  <rsm:ExchangedDocument>
                    <ram:ID>RE-2026-0815</ram:ID>
                    <ram:IssueDateTime><udt:DateTimeString format="102">20261115</udt:DateTimeString></ram:IssueDateTime>
                  </rsm:ExchangedDocument>
                  <rsm:SupplyChainTradeTransaction>
                    <ram:ApplicableHeaderTradeAgreement>
                      <ram:SellerTradeParty><ram:Name>Feuerwehrbedarf Müller GmbH</ram:Name></ram:SellerTradeParty>
                      <ram:BuyerTradeParty><ram:Name>Förderverein Feuerwehr Musterstadt</ram:Name></ram:BuyerTradeParty>
                    </ram:ApplicableHeaderTradeAgreement>
                    <ram:ApplicableHeaderTradeSettlement>
                      <ram:InvoiceCurrencyCode>%s</ram:InvoiceCurrencyCode>
                      <ram:SpecifiedTradeSettlementPaymentMeans>
                        <ram:TypeCode>58</ram:TypeCode>
                        <ram:PayeePartyCreditorFinancialAccount><ram:IBANID>%s</ram:IBANID></ram:PayeePartyCreditorFinancialAccount>
                        <ram:PayeeSpecifiedCreditorFinancialInstitution><ram:BICID>%s</ram:BICID></ram:PayeeSpecifiedCreditorFinancialInstitution>
                      </ram:SpecifiedTradeSettlementPaymentMeans>
                      %s
                      <ram:SpecifiedTradePaymentTerms>
                        <ram:DueDateDateTime><udt:DateTimeString format="102">20261215</udt:DateTimeString></ram:DueDateDateTime>
                      </ram:SpecifiedTradePaymentTerms>
                      <ram:SpecifiedTradeSettlementHeaderMonetarySummation>
                        <ram:TaxBasisTotalAmount>100.00</ram:TaxBasisTotalAmount>
                        <ram:TaxTotalAmount currencyID="%s">19.00</ram:TaxTotalAmount>
                        <ram:GrandTotalAmount>119.00</ram:GrandTotalAmount>
                        <ram:DuePayableAmount>119.00</ram:DuePayableAmount>
                      </ram:SpecifiedTradeSettlementHeaderMonetarySummation>
                    </ram:ApplicableHeaderTradeSettlement>
                  </rsm:SupplyChainTradeTransaction>
                </rsm:CrossIndustryInvoice>
                """.formatted(currency, IBAN, BIC, taxes, currency);
    }

    /**
     * A cross industry invoice with two positions: helmets by the piece and an hour of work, one with a unit price
     * finer than a cent.
     */
    public static String crossIndustryWithLines() {
        String lines = """
                <ram:IncludedSupplyChainTradeLineItem>
                  <ram:AssociatedDocumentLineDocument><ram:LineID>1</ram:LineID></ram:AssociatedDocumentLineDocument>
                  <ram:SpecifiedTradeProduct><ram:Name>Feuerwehrhelm F1</ram:Name></ram:SpecifiedTradeProduct>
                  <ram:SpecifiedLineTradeAgreement><ram:NetPriceProductTradePrice>\
                <ram:ChargeAmount>40.00</ram:ChargeAmount></ram:NetPriceProductTradePrice></ram:SpecifiedLineTradeAgreement>
                  <ram:SpecifiedLineTradeDelivery><ram:BilledQuantity unitCode="C62">2.0000</ram:BilledQuantity></ram:SpecifiedLineTradeDelivery>
                  <ram:SpecifiedLineTradeSettlement>
                    <ram:ApplicableTradeTax><ram:RateApplicablePercent>19</ram:RateApplicablePercent></ram:ApplicableTradeTax>
                    <ram:SpecifiedTradeSettlementLineMonetarySummation><ram:LineTotalAmount>80.00</ram:LineTotalAmount>\
                </ram:SpecifiedTradeSettlementLineMonetarySummation>
                  </ram:SpecifiedLineTradeSettlement>
                </ram:IncludedSupplyChainTradeLineItem>
                <ram:IncludedSupplyChainTradeLineItem>
                  <ram:SpecifiedTradeProduct><ram:Name>Montage</ram:Name></ram:SpecifiedTradeProduct>
                  <ram:SpecifiedLineTradeAgreement><ram:NetPriceProductTradePrice>\
                <ram:ChargeAmount>13.3333</ram:ChargeAmount></ram:NetPriceProductTradePrice></ram:SpecifiedLineTradeAgreement>
                  <ram:SpecifiedLineTradeDelivery><ram:BilledQuantity unitCode="HUR">1.5</ram:BilledQuantity></ram:SpecifiedLineTradeDelivery>
                  <ram:SpecifiedLineTradeSettlement>
                    <ram:ApplicableTradeTax><ram:RateApplicablePercent>19</ram:RateApplicablePercent></ram:ApplicableTradeTax>
                    <ram:SpecifiedTradeSettlementLineMonetarySummation><ram:LineTotalAmount>20.00</ram:LineTotalAmount>\
                </ram:SpecifiedTradeSettlementLineMonetarySummation>
                  </ram:SpecifiedLineTradeSettlement>
                </ram:IncludedSupplyChainTradeLineItem>
                """;
        return crossIndustry("EUR", "19")
                .replace("<rsm:SupplyChainTradeTransaction>", "<rsm:SupplyChainTradeTransaction>" + lines);
    }

    /** An XRechnung in the UBL syntax. */
    public static String ubl() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
                    xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2"
                    xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
                  <cbc:CustomizationID>urn:cen.eu:en16931:2017#compliant#urn:xeinkauf.de:kosit:xrechnung_3.0</cbc:CustomizationID>
                  <cbc:ID>4711</cbc:ID>
                  <cbc:IssueDate>2026-11-20</cbc:IssueDate>
                  <cbc:DueDate>2026-12-04</cbc:DueDate>
                  <cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>
                  <cac:AccountingSupplierParty><cac:Party>
                    <cac:PartyName><cbc:Name>Schlauchwerk</cbc:Name></cac:PartyName>
                    <cac:PartyLegalEntity><cbc:RegistrationName>Schlauchwerk Nord GmbH</cbc:RegistrationName></cac:PartyLegalEntity>
                  </cac:Party></cac:AccountingSupplierParty>
                  <cac:AccountingCustomerParty><cac:Party>
                    <cac:PartyLegalEntity><cbc:RegistrationName>Gemeinde Musterstadt</cbc:RegistrationName></cac:PartyLegalEntity>
                  </cac:Party></cac:AccountingCustomerParty>
                  <cac:PaymentMeans>
                    <cbc:PaymentMeansCode>58</cbc:PaymentMeansCode>
                    <cac:PayeeFinancialAccount>
                      <cbc:ID>%s</cbc:ID>
                      <cac:FinancialInstitutionBranch><cbc:ID>%s</cbc:ID></cac:FinancialInstitutionBranch>
                    </cac:PayeeFinancialAccount>
                  </cac:PaymentMeans>
                  <cac:TaxTotal>
                    <cbc:TaxAmount currencyID="EUR">3.50</cbc:TaxAmount>
                    <cac:TaxSubtotal>
                      <cbc:TaxableAmount currencyID="EUR">50.00</cbc:TaxableAmount>
                      <cbc:TaxAmount currencyID="EUR">3.50</cbc:TaxAmount>
                      <cac:TaxCategory><cbc:ID>S</cbc:ID><cbc:Percent>7</cbc:Percent></cac:TaxCategory>
                    </cac:TaxSubtotal>
                  </cac:TaxTotal>
                  <cac:LegalMonetaryTotal>
                    <cbc:TaxExclusiveAmount currencyID="EUR">50.00</cbc:TaxExclusiveAmount>
                    <cbc:TaxInclusiveAmount currencyID="EUR">53.50</cbc:TaxInclusiveAmount>
                    <cbc:PayableAmount currencyID="EUR">53.50</cbc:PayableAmount>
                  </cac:LegalMonetaryTotal>
                  <cac:InvoiceLine>
                    <cbc:ID>1</cbc:ID>
                    <cbc:InvoicedQuantity unitCode="MTR">20.000</cbc:InvoicedQuantity>
                    <cbc:LineExtensionAmount currencyID="EUR">55.00</cbc:LineExtensionAmount>
                    <cac:Item><cbc:Name>C-Schlauch 20 m</cbc:Name>
                      <cac:ClassifiedTaxCategory><cbc:ID>S</cbc:ID><cbc:Percent>7</cbc:Percent></cac:ClassifiedTaxCategory>
                    </cac:Item>
                    <cac:Price><cbc:PriceAmount currencyID="EUR">2.75</cbc:PriceAmount></cac:Price>
                  </cac:InvoiceLine>
                  <cac:InvoiceLine>
                    <cbc:ID>2</cbc:ID>
                    <cbc:InvoicedQuantity unitCode="C62">1</cbc:InvoicedQuantity>
                    <cbc:LineExtensionAmount currencyID="EUR">-5.00</cbc:LineExtensionAmount>
                    <cac:Item><cbc:Name>Treuerabatt</cbc:Name>
                      <cac:ClassifiedTaxCategory><cbc:ID>S</cbc:ID><cbc:Percent>7</cbc:Percent></cac:ClassifiedTaxCategory>
                    </cac:Item>
                    <cac:Price><cbc:PriceAmount currencyID="EUR">-5.00</cbc:PriceAmount></cac:Price>
                  </cac:InvoiceLine>
                </Invoice>
                """.formatted(IBAN, BIC);
    }

    /** A cross industry invoice that asks the parser to expand an external entity. */
    public static String withExternalEntity() {
        return """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE rsm:CrossIndustryInvoice [<!ENTITY secret SYSTEM "file:///etc/passwd">]>
                <rsm:CrossIndustryInvoice xmlns:rsm="urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100"
                    xmlns:ram="urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessInformationEntity:100">
                  <rsm:ExchangedDocument><ram:ID>&secret;</ram:ID></rsm:ExchangedDocument>
                </rsm:CrossIndustryInvoice>
                """;
    }

    /**
     * A one-page PDF with the XML embedded under the name Factur-X gives it.
     *
     * @param xml the embedded e-invoice
     */
    public static byte[] facturX(String xml) {
        try (var document = new PDDocument()) {
            document.addPage(new PDPage(PDRectangle.A4));
            var embedded = new PDEmbeddedFile(document, new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            embedded.setSubtype("text/xml");
            var spec = new PDComplexFileSpecification();
            spec.setFile("factur-x.xml");
            spec.setFileUnicode("factur-x.xml");
            spec.setEmbeddedFile(embedded);
            spec.setEmbeddedFileUnicode(embedded);
            var tree = new PDEmbeddedFilesNameTreeNode();
            tree.setNames(Map.of("factur-x.xml", spec));
            var names = new PDDocumentNameDictionary(document.getDocumentCatalog());
            names.setEmbeddedFiles(tree);
            document.getDocumentCatalog().setNames(names);
            return save(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A one-page PDF whose embedded {@code factur-x.xml} is a stream given as it is stored, with the filter named.
     *
     * @param stored the stream's bytes as they are stored
     * @param filter the filter the stream names, or null for none
     */
    public static byte[] facturXStored(byte[] stored, @Nullable COSName filter) {
        try (var document = new PDDocument()) {
            document.addPage(new PDPage(PDRectangle.A4));
            var stream = document.getDocument().createCOSStream();
            try (var out = stream.createRawOutputStream()) {
                out.write(stored);
            }
            if (filter != null) stream.setItem(COSName.FILTER, filter);
            var embedded = new PDEmbeddedFile(stream);
            var spec = new PDComplexFileSpecification();
            spec.setFile("factur-x.xml");
            spec.setEmbeddedFile(embedded);
            var tree = new PDEmbeddedFilesNameTreeNode();
            tree.setNames(Map.of("factur-x.xml", spec));
            var names = new PDDocumentNameDictionary(document.getDocumentCatalog());
            names.setEmbeddedFiles(tree);
            document.getDocumentCatalog().setNames(names);
            return save(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Bytes packed the way a PDF's Flate filter keeps them, with the zlib header.
     *
     * @param plain what is packed
     */
    public static byte[] deflated(byte[] plain) {
        var out = new ByteArrayOutputStream();
        try (var deflater = new DeflaterOutputStream(out, new Deflater(Deflater.BEST_COMPRESSION))) {
            deflater.write(plain);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /**
     * Deflated bytes that unpack into far more than any invoice: an XML start followed by spaces.
     *
     * @param unpackedBytes how large the content is unpacked
     */
    public static byte[] deflatedBomb(long unpackedBytes) {
        var out = new ByteArrayOutputStream();
        try (var deflater = new DeflaterOutputStream(out, new Deflater(Deflater.BEST_COMPRESSION))) {
            deflater.write("<?xml version=\"1.0\"?><rsm:CrossIndustryInvoice>".getBytes(StandardCharsets.UTF_8));
            byte[] spaces = new byte[1 << 20];
            Arrays.fill(spaces, (byte) ' ');
            for (long written = 0; written < unpackedBytes; written += spaces.length) deflater.write(spaces);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /**
     * A one-page PDF with a payment code printed at the top right, the way suppliers print a GiroCode.
     *
     * @param order the transfer the code carries
     */
    public static byte[] pdfWithPaymentCode(PaymentOrder order) {
        byte[] code = new PaymentCodeService().png(order);
        try (var document = new PDDocument()) {
            var page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            var image = PDImageXObject.createFromByteArray(document, code, "girocode.png");
            try (var content = new PDPageContentStream(document, page)) {
                content.drawImage(image, 400, 650, 150, 150);
            }
            return save(document);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The payment code of the samples: 119 euros to the sample IBAN. */
    public static PaymentOrder order() {
        return new PaymentOrder(
                "Feuerwehrbedarf Müller GmbH", Iban.parse(IBAN).orElseThrow(), BIC, 11_900L, "RE-2026-0815");
    }

    private static byte[] save(PDDocument document) throws IOException {
        var out = new ByteArrayOutputStream();
        document.save(out);
        return out.toByteArray();
    }
}
