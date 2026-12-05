/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;

/**
 * Reads a CAMT.053 statement, the XML account statement of the ISO 20022 standard, in any of its versions.
 *
 * <p>The parser refuses a document type declaration outright and resolves no external entity, schema or
 * stylesheet, so a file can neither reach out of the server nor blow itself up. Elements are found by their local
 * names, whichever version's namespace they carry.
 *
 * <p>Only entries the bank has booked are read; pending ones are passed over. An entry collecting several
 * transactions, such as a batch of direct debits, becomes one line per transaction where each names its amount,
 * otherwise one line for the entry. The other party is the debtor of money coming in and the creditor of money
 * going out. The bank reference is the end-to-end reference where the payer gave one, otherwise the bank's own.
 */
final class CamtStatementReader {
    private static final int PURPOSE_LIMIT = 1000;
    private static final int NAME_LIMIT = 200;
    private static final int REFERENCE_LIMIT = 200;

    private CamtStatementReader() {}

    /**
     * Reads the entries of a statement.
     *
     * @param data        the bytes of the file
     * @param accountIban the IBAN of the account it is read for, or null when the account has none
     * @param maxLines    the most lines a file may hold
     * @return the lines, in the order the file lists them
     */
    static List<StatementEntry> read(byte[] data, @Nullable String accountIban, int maxLines) {
        Element root = parse(data);
        if (!"Document".equals(root.getLocalName())) throw FinanceRefusal.STATEMENT_UNREADABLE.raise();
        var entries = new ArrayList<StatementEntry>();
        for (var report : children(root, "BkToCstmrStmt")) {
            for (var statement : children(report, "Stmt")) {
                requireAccount(statement, accountIban);
                for (var entry : children(statement, "Ntry")) {
                    for (var line : linesOf(entry, entries.size() + 1)) {
                        if (entries.size() >= maxLines) {
                            throw FinanceRefusal.STATEMENT_TOO_MANY_LINES.raise(RefusalDetail.count(maxLines));
                        }
                        entries.add(line);
                    }
                }
            }
        }
        return entries;
    }

    private static void requireAccount(Element statement, @Nullable String accountIban) {
        String iban = StatementTexts.iban(text(statement, "Acct", "Id", "IBAN"));
        if (accountIban != null && iban != null && !iban.equals(accountIban)) {
            throw FinanceRefusal.STATEMENT_OTHER_ACCOUNT.raise();
        }
    }

    private static List<StatementEntry> linesOf(Element entry, int firstLine) {
        String status = text(entry, "Sts", "Cd");
        if (status == null) status = text(entry, "Sts");
        if (status != null && !"BOOK".equals(status.strip())) return List.of();
        boolean credit = "CRDT".equals(text(entry, "CdtDbtInd"));
        long amount = amountOf(child(entry, "Amt"), firstLine);
        LocalDate day = dayOf(entry);
        String entryReference = Objects.requireNonNullElse(text(entry, "AcctSvcrRef"), "");
        String entryInfo = Objects.requireNonNullElse(text(entry, "AddtlNtryInf"), "");
        var details = new ArrayList<Element>();
        for (var group : children(entry, "NtryDtls")) details.addAll(children(group, "TxDtls"));
        boolean split = details.size() > 1 && details.stream().allMatch(detail -> transactionAmount(detail) != null);
        if (!split) {
            var detail = details.isEmpty() ? null : details.getFirst();
            return List.of(lineOf(day, credit ? amount : -amount, credit, detail, entryReference, entryInfo));
        }
        var lines = new ArrayList<StatementEntry>();
        for (var detail : details) {
            int lineNumber = firstLine + lines.size();
            String indicator = text(detail, "CdtDbtInd");
            boolean detailCredit = indicator == null ? credit : "CRDT".equals(indicator);
            long detailAmount = amountOf(Objects.requireNonNull(transactionAmount(detail)), lineNumber);
            lines.add(lineOf(
                    day, detailCredit ? detailAmount : -detailAmount, detailCredit, detail, entryReference, entryInfo));
        }
        return lines;
    }

    private static StatementEntry lineOf(
            LocalDate day,
            long amount,
            boolean credit,
            @Nullable Element detail,
            String entryReference,
            String entryInfo) {
        if (amount == 0) throw FinanceRefusal.STATEMENT_UNREADABLE.raise();
        String name = null;
        String iban = null;
        String purpose = null;
        String reference = null;
        if (detail != null) {
            String party = credit ? "Dbtr" : "Cdtr";
            name = text(detail, "RltdPties", party, "Nm");
            if (name == null) name = text(detail, "RltdPties", party, "Pty", "Nm");
            iban = text(detail, "RltdPties", party + "Acct", "Id", "IBAN");
            purpose = unstructured(detail);
            if (purpose == null) purpose = text(detail, "RmtInf", "Strd", "CdtrRefInf", "Ref");
            reference = text(detail, "Refs", "EndToEndId");
            if (reference == null || "NOTPROVIDED".equalsIgnoreCase(reference.strip())) {
                reference = text(detail, "Refs", "AcctSvcrRef");
            }
        }
        if (purpose == null || purpose.isBlank()) purpose = entryInfo;
        if (reference == null || reference.isBlank()) reference = entryReference;
        return new StatementEntry(
                day,
                amount,
                StatementTexts.tidy(purpose, PURPOSE_LIMIT),
                StatementTexts.tidy(name, NAME_LIMIT),
                StatementTexts.iban(iban),
                StatementTexts.tidy(reference, REFERENCE_LIMIT));
    }

    private static @Nullable String unstructured(Element detail) {
        var information = child(detail, "RmtInf");
        if (information == null) return null;
        var parts = children(information, "Ustrd").stream()
                .map(Node::getTextContent)
                .toList();
        return parts.isEmpty() ? null : String.join(" ", parts);
    }

    private static @Nullable Element transactionAmount(Element detail) {
        var amount = child(child(child(detail, "AmtDtls"), "TxAmt"), "Amt");
        return amount != null ? amount : child(detail, "Amt");
    }

    private static long amountOf(@Nullable Element amount, int lineNumber) {
        if (amount == null) throw FinanceRefusal.STATEMENT_UNREADABLE.raise();
        String currency = amount.getAttribute("Ccy");
        if (!currency.isEmpty() && !"EUR".equals(currency)) throw FinanceRefusal.STATEMENT_CURRENCY.raise();
        var cents = StatementTexts.cents(amount.getTextContent());
        if (cents.isEmpty() || cents.getAsLong() < 0) {
            throw FinanceRefusal.STATEMENT_ROW_UNREADABLE.raise(RefusalDetail.count(lineNumber));
        }
        return cents.getAsLong();
    }

    private static LocalDate dayOf(Element entry) {
        for (var path : List.of(
                new String[] {"BookgDt", "Dt"},
                new String[] {"BookgDt", "DtTm"},
                new String[] {"ValDt", "Dt"},
                new String[] {"ValDt", "DtTm"})) {
            var day = StatementTexts.day(text(entry, path), "uuuu-MM-dd");
            if (day.isPresent()) return day.get();
        }
        throw FinanceRefusal.STATEMENT_UNREADABLE.raise();
    }

    private static Element parse(byte[] data) {
        try {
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
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler());
            return builder.parse(new ByteArrayInputStream(data)).getDocumentElement();
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw FinanceRefusal.STATEMENT_UNREADABLE.raise();
        }
    }

    private static List<Element> children(@Nullable Element parent, String name) {
        var found = new ArrayList<Element>();
        if (parent == null) return found;
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getLocalName())) found.add(element);
        }
        return found;
    }

    private static @Nullable Element child(@Nullable Element parent, String name) {
        var found = children(parent, name);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static @Nullable String text(@Nullable Element parent, String... path) {
        @Nullable Element current = parent;
        for (String name : path) current = child(current, name);
        if (current == null) return null;
        String content = current.getTextContent();
        return content == null || content.isBlank() ? null : content.strip();
    }
}
