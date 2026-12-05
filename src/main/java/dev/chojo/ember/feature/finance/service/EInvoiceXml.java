/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.finance.entity.Bic;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceLine;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import dev.chojo.ember.feature.finance.entity.ReadingSource;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/**
 * Reads the two syntaxes of the European e-invoice standard (EN 16931): the UN/CEFACT cross industry invoice that
 * ZUGFeRD and Factur-X embed in a PDF and XRechnung may use, and the UBL invoice XRechnung uses as well.
 *
 * <p>The parser is held shut: no document type declarations, no external entities, no external schemas and no
 * XInclude, so a file cannot make the server fetch or expand anything. Elements are found by their local names
 * along fixed paths, which keeps it independent of the prefixes a sender chooses. Anything that cannot be read
 * exactly is left out, and a file that is no e-invoice reads as nothing.
 */
final class EInvoiceXml {
    /** The largest XML taken, far above any real invoice and far below what would hurt. */
    static final int MAX_BYTES = 5 * 1024 * 1024;

    private static final DateTimeFormatter CII_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final String EURO = "EUR";
    private static final String CII_NAMESPACE = "urn:un:unece:uncefact:data:standard:CrossIndustryInvoice:100";
    private static final String UBL_NAMESPACE = "urn:oasis:names:specification:ubl:schema:xsd:Invoice-2";
    /** The most positions kept of one invoice, far above a real one. */
    private static final int MAX_LINES = 500;

    private static final int UNIT_LIMIT = 10;

    private EInvoiceXml() {}

    /**
     * Reads an e-invoice.
     *
     * @param xml       the XML as it arrived
     * @param direction which way the money of the invoice goes, which decides whose name and account are read
     * @return what was read, empty for a file that is no e-invoice or carries nothing readable
     */
    static Optional<InvoiceReading> read(byte[] xml, InvoiceDirection direction) {
        if (xml.length == 0 || xml.length > MAX_BYTES) return Optional.empty();
        Element root;
        try {
            root = parse(xml).getDocumentElement();
        } catch (ParserConfigurationException | SAXException | IOException e) {
            return Optional.empty();
        }
        var reading =
                switch (root.getLocalName() == null ? "" : root.getLocalName()) {
                    case "CrossIndustryInvoice" -> crossIndustry(root, direction);
                    case "Invoice" -> ubl(root, direction);
                    default -> null;
                };
        return Optional.ofNullable(reading).filter(found -> !found.carriesNothing());
    }

    /**
     * Whether bytes are an e-invoice: XML whose root is a cross industry invoice or a UBL invoice in the namespace
     * of its standard. Nothing else counts, however it is called.
     *
     * @param xml the bytes
     * @return true for an e-invoice in either syntax
     */
    static boolean isEInvoice(byte[] xml) {
        if (xml.length == 0 || xml.length > MAX_BYTES || !looksLikeXml(xml)) return false;
        try {
            var root = parse(xml).getDocumentElement();
            return (CII_NAMESPACE.equals(root.getNamespaceURI()) && "CrossIndustryInvoice".equals(root.getLocalName()))
                    || (UBL_NAMESPACE.equals(root.getNamespaceURI()) && "Invoice".equals(root.getLocalName()));
        } catch (ParserConfigurationException | SAXException | IOException e) {
            return false;
        }
    }

    /**
     * Whether bytes look like XML at all, so a PDF or a picture is not handed to the parser.
     *
     * @param data the bytes
     * @return true when the first character past a byte order mark and white space opens a tag
     */
    static boolean looksLikeXml(byte[] data) {
        int i = data.length >= 3 && (data[0] & 0xFF) == 0xEF && (data[1] & 0xFF) == 0xBB && (data[2] & 0xFF) == 0xBF
                ? 3
                : 0;
        while (i < data.length && Character.isWhitespace(data[i])) i++;
        return i < data.length && data[i] == '<';
    }

    private static org.w3c.dom.Document parse(byte[] xml)
            throws ParserConfigurationException, SAXException, IOException {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        var builder = factory.newDocumentBuilder();
        builder.setErrorHandler(null);
        return builder.parse(new ByteArrayInputStream(xml));
    }

    private static InvoiceReading crossIndustry(Element root, InvoiceDirection direction) {
        var document = child(root, "ExchangedDocument");
        var transaction = child(root, "SupplyChainTradeTransaction");
        var agreement = child(transaction, "ApplicableHeaderTradeAgreement");
        var settlement = child(transaction, "ApplicableHeaderTradeSettlement");
        var summation = child(settlement, "SpecifiedTradeSettlementHeaderMonetarySummation");
        var paymentMeans = child(settlement, "SpecifiedTradeSettlementPaymentMeans");
        boolean euro = isEuro(text(child(settlement, "InvoiceCurrencyCode")));
        var party = child(agreement, direction == InvoiceDirection.INCOMING ? "SellerTradeParty" : "BuyerTradeParty");
        return new InvoiceReading(
                ReadingSource.E_INVOICE,
                number(text(child(document, "ID"))),
                ciiDate(child(child(document, "IssueDateTime"), "DateTimeString")),
                ciiDate(child(
                        child(child(settlement, "SpecifiedTradePaymentTerms"), "DueDateDateTime"), "DateTimeString")),
                euro ? EInvoiceValues.cents(text(child(summation, "GrandTotalAmount"))) : null,
                euro ? EInvoiceValues.vatCents(text(inEuro(children(summation, "TaxTotalAmount")))) : null,
                singleRate(children(settlement, "ApplicableTradeTax"), "RateApplicablePercent"),
                EInvoiceValues.name(text(child(party, "Name"))),
                incoming(
                        direction,
                        iban(text(child(child(paymentMeans, "PayeePartyCreditorFinancialAccount"), "IBANID")))),
                incoming(
                        direction,
                        bic(text(child(child(paymentMeans, "PayeeSpecifiedCreditorFinancialInstitution"), "BICID")))),
                crossIndustryLines(transaction, euro));
    }

    private static List<InvoiceLine> crossIndustryLines(@Nullable Element transaction, boolean euro) {
        var lines = new ArrayList<InvoiceLine>();
        for (var item : children(transaction, "IncludedSupplyChainTradeLineItem")) {
            var settlement = child(item, "SpecifiedLineTradeSettlement");
            var quantity = child(child(item, "SpecifiedLineTradeDelivery"), "BilledQuantity");
            var price = child(child(item, "SpecifiedLineTradeAgreement"), "NetPriceProductTradePrice");
            line(
                            text(child(child(item, "SpecifiedTradeProduct"), "Name")),
                            quantity,
                            euro ? perUnit(price, "ChargeAmount", "BasisQuantity") : null,
                            euro
                                    ? text(child(
                                            child(settlement, "SpecifiedTradeSettlementLineMonetarySummation"),
                                            "LineTotalAmount"))
                                    : null,
                            text(child(child(settlement, "ApplicableTradeTax"), "RateApplicablePercent")))
                    .ifPresent(lines::add);
            if (lines.size() == MAX_LINES) break;
        }
        return lines;
    }

    private static InvoiceReading ubl(Element root, InvoiceDirection direction) {
        boolean euro = isEuro(text(child(root, "DocumentCurrencyCode")));
        var totals = child(root, "LegalMonetaryTotal");
        var taxTotals = children(root, "TaxTotal");
        var taxAmounts = new ArrayList<Element>();
        Element taxTotal = null;
        for (var total : taxTotals) {
            var amount = child(total, "TaxAmount");
            if (amount != null) taxAmounts.add(amount);
            if (taxTotal == null && child(total, "TaxSubtotal") != null) taxTotal = total;
        }
        var paymentMeans = child(root, "PaymentMeans");
        var account = child(paymentMeans, "PayeeFinancialAccount");
        var party = child(
                child(
                        root,
                        direction == InvoiceDirection.INCOMING ? "AccountingSupplierParty" : "AccountingCustomerParty"),
                "Party");
        String name = text(child(child(party, "PartyLegalEntity"), "RegistrationName"));
        if (name == null) name = text(child(child(party, "PartyName"), "Name"));
        var dueDate = isoDate(child(root, "DueDate"));
        if (dueDate == null) dueDate = isoDate(child(paymentMeans, "PaymentDueDate"));
        var rates = new ArrayList<Element>();
        for (var subtotal : children(taxTotal, "TaxSubtotal")) {
            var category = child(subtotal, "TaxCategory");
            if (category != null) rates.add(category);
        }
        return new InvoiceReading(
                ReadingSource.E_INVOICE,
                number(text(child(root, "ID"))),
                isoDate(child(root, "IssueDate")),
                dueDate,
                euro ? EInvoiceValues.cents(text(child(totals, "TaxInclusiveAmount"))) : null,
                euro ? EInvoiceValues.vatCents(text(inEuro(taxAmounts))) : null,
                singleRate(rates, "Percent"),
                EInvoiceValues.name(name),
                incoming(direction, iban(text(child(account, "ID")))),
                incoming(direction, bic(text(child(child(account, "FinancialInstitutionBranch"), "ID")))),
                ublLines(root, euro));
    }

    private static List<InvoiceLine> ublLines(Element root, boolean euro) {
        var lines = new ArrayList<InvoiceLine>();
        for (var item : children(root, "InvoiceLine")) {
            var described = child(item, "Item");
            line(
                            text(child(described, "Name")),
                            child(item, "InvoicedQuantity"),
                            euro ? perUnit(child(item, "Price"), "PriceAmount", "BaseQuantity") : null,
                            euro ? text(child(item, "LineExtensionAmount")) : null,
                            text(child(child(described, "ClassifiedTaxCategory"), "Percent")))
                    .ifPresent(lines::add);
            if (lines.size() == MAX_LINES) break;
        }
        return lines;
    }

    /**
     * The price of one unit, left out where the invoice states it for a base quantity other than one, such as per
     * hundred pieces.
     */
    private static @Nullable String perUnit(@Nullable Element price, String amountName, String baseName) {
        String base = text(child(price, baseName));
        if (base != null && !"1".equals(EInvoiceValues.quantity(base))) return null;
        return text(child(price, amountName));
    }

    /** A position as read, left out where it carries no name to show. */
    private static Optional<InvoiceLine> line(
            @Nullable String name,
            @Nullable Element quantity,
            @Nullable String unitPrice,
            @Nullable String net,
            @Nullable String rate) {
        String shown = EInvoiceValues.lineName(name);
        if (shown == null) return Optional.empty();
        String unit = quantity == null ? "" : quantity.getAttribute("unitCode").strip();
        return Optional.of(new InvoiceLine(
                shown,
                EInvoiceValues.quantity(text(quantity)),
                unit.isEmpty() || unit.length() > UNIT_LIMIT ? null : unit,
                EInvoiceValues.signedCents(unitPrice),
                EInvoiceValues.signedCents(net),
                EInvoiceValues.permille(rate)));
    }

    /** An account is read for an incoming invoice only: on an outgoing one it is the station's own. */
    private static @Nullable String incoming(InvoiceDirection direction, @Nullable String value) {
        return direction == InvoiceDirection.INCOMING ? value : null;
    }

    /** An invoice states its currency; one that does not has no amount that could be read as euros. */
    private static boolean isEuro(@Nullable String currency) {
        return currency != null && EURO.equals(currency.strip().toUpperCase(Locale.ROOT));
    }

    /**
     * The amount among several that is given in euros. An invoice in euros may state its tax a second time in
     * another currency; the one marked as euros is taken, and a single amount without a currency counts as the
     * invoice's own.
     */
    private static @Nullable Element inEuro(List<Element> amounts) {
        for (var amount : amounts) {
            if (EURO.equalsIgnoreCase(amount.getAttribute("currencyID").strip())) return amount;
        }
        return amounts.size() == 1
                        && amounts.getFirst().getAttribute("currencyID").isBlank()
                ? amounts.getFirst()
                : null;
    }

    private static @Nullable String number(@Nullable String value) {
        return value == null || value.length() > EInvoiceValues.NUMBER_LIMIT ? null : value;
    }

    private static @Nullable String iban(@Nullable String value) {
        return value == null ? null : Iban.parse(value).map(Iban::value).orElse(null);
    }

    private static @Nullable String bic(@Nullable String value) {
        return value == null ? null : Bic.parse(value).orElse(null);
    }

    /** The one rate of an invoice; an invoice with several rates has none that stands for it. */
    private static @Nullable Integer singleRate(List<Element> taxes, String name) {
        Integer found = null;
        for (var tax : taxes) {
            Integer rate = EInvoiceValues.permille(text(child(tax, name)));
            if (rate == null) continue;
            if (found != null && !found.equals(rate)) return null;
            found = rate;
        }
        return found;
    }

    private static @Nullable LocalDate ciiDate(@Nullable Element element) {
        String value = text(element);
        if (value == null) return null;
        try {
            return EInvoiceValues.inRange(LocalDate.parse(value, CII_DATE));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static @Nullable LocalDate isoDate(@Nullable Element element) {
        String value = text(element);
        if (value == null) return null;
        try {
            return EInvoiceValues.inRange(LocalDate.parse(value));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static @Nullable Element child(@Nullable Element parent, String localName) {
        if (parent == null) return null;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) return element;
        }
        return null;
    }

    private static List<Element> children(@Nullable Element parent, String localName) {
        var found = new ArrayList<Element>();
        if (parent == null) return found;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && localName.equals(element.getLocalName())) found.add(element);
        }
        return found;
    }

    private static @Nullable String text(@Nullable Element element) {
        if (element == null) return null;
        String value = element.getTextContent().strip();
        return value.isEmpty() ? null : value;
    }
}
