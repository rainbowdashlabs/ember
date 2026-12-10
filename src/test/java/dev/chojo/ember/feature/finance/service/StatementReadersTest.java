/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalResponse;
import dev.chojo.ember.feature.finance.entity.FinanceCsvMapping;
import dev.chojo.ember.feature.finance.entity.FinanceCsvPreset;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.OptionalLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reading statement files: amounts and days, CSV by bank layouts and named columns, and CAMT.053. */
class StatementReadersTest {
    private static final String IBAN = "DE89370400440532013000";
    private static final String OTHER_IBAN = "DE02120300000000202051";

    /** Amounts are read into whole cents from the ways banks write them. */
    @Test
    void amountsAreReadIntoCents() {
        assertEquals(OptionalLong.of(-123456), StatementTexts.cents("-1.234,56"));
        assertEquals(OptionalLong.of(123456), StatementTexts.cents("1,234.56"));
        assertEquals(OptionalLong.of(1250), StatementTexts.cents("12,5 €"));
        assertEquals(OptionalLong.of(123400), StatementTexts.cents("1.234"));
        assertEquals(OptionalLong.of(-4000), StatementTexts.cents("(40,00)"));
        assertEquals(OptionalLong.of(-4000), StatementTexts.cents("40,00-"));
        assertEquals(OptionalLong.of(10000), StatementTexts.cents("100.00 EUR"));
        assertTrue(StatementTexts.cents("zwölf").isEmpty());
        assertTrue(StatementTexts.cents("1234567890123,00").isEmpty());
        assertEquals(OptionalLong.of(99_999_999_999L), StatementTexts.cents("999.999.999,99"));
        assertTrue(StatementTexts.cents("1.000.000.000,00").isEmpty());
    }

    /** An amount above what a booking takes refuses the file, naming the line, from a table and from CAMT.053. */
    @Test
    void anAmountAboveTheBookingCapNamesItsLine() {
        var mapping =
                new FinanceCsvMapping(null, "Tag", null, "Betrag", null, null, null, null, null, null, null, null);
        var refused = assertThrows(
                RefusalResponse.class,
                () -> csv(
                        "Tag;Betrag\n01.03.2026;1,00\n02.03.2026;1.000.000.000,00\n".getBytes(StandardCharsets.UTF_8),
                        mapping,
                        null));
        assertEquals(FinanceRefusal.STATEMENT_ROW_UNREADABLE, refused.refusal());
        assertTrue(String.valueOf(refused.detail()).contains("3"), () -> String.valueOf(refused.detail()));
        assertRefused(
                FinanceRefusal.STATEMENT_ROW_UNREADABLE,
                () -> CamtStatementReader.read(
                        new String(camt(IBAN, "EUR", ""), StandardCharsets.UTF_8)
                                .replace(">1190.00<", ">1000000000.00<")
                                .getBytes(StandardCharsets.UTF_8),
                        IBAN,
                        100));
    }

    /** A row keeps no more values than a statement ever has columns. */
    @Test
    void aRowKeepsAtMostTwoHundredValues() {
        var rows = CsvStatementReader.rowsOf("a;".repeat(500) + "\n", ';', 10);
        assertEquals(200, rows.getFirst().size());
    }

    /** Days are read in the usual forms and in a given pattern. */
    @Test
    void daysAreReadInTheUsualForms() {
        var day = LocalDate.of(2026, 3, 1);
        assertEquals(day, StatementTexts.day("01.03.2026", null).orElseThrow());
        assertEquals(day, StatementTexts.day("01.03.26", null).orElseThrow());
        assertEquals(day, StatementTexts.day("2026-03-01T10:00:00", null).orElseThrow());
        assertEquals(day, StatementTexts.day("03/01/2026", "MM/dd/yyyy").orElseThrow());
        assertTrue(StatementTexts.day("31.02.2026", null).isEmpty());
    }

    /**
     * A Sparkasse file in the Windows code page is recognised by its headings, with its umlauts, its two-digit
     * years and the reference of each line.
     */
    @Test
    void aSparkasseFileIsRecognised() {
        String csv = """
                "Auftragskonto";"Buchungstag";"Valutadatum";"Buchungstext";"Verwendungszweck";"Beguenstigter/Zahlungspflichtiger";"Kontonummer/IBAN";"BIC (SWIFT-Code)";"Betrag";"Waehrung";"Kundenreferenz (End-to-End)"
                "%s";"01.03.26";"01.03.26";"GUTSCHRIFT";"Beitrag März";"Jörg Müller";"%s";"";"50,00";"EUR";"E2E-1"
                "%s";"02.03.26";"02.03.26";"LASTSCHRIFT";"Rechnung 4711";"Ausstatter GmbH";"";"";"-1.190,00";"EUR";""
                """.formatted(IBAN, OTHER_IBAN, IBAN);
        var read = csv(csv.getBytes(Charset.forName("windows-1252")), null, null);

        assertEquals(FinanceCsvPreset.SPARKASSE, read.preset());
        assertEquals(
                new StatementEntry(LocalDate.of(2026, 3, 1), 5000, "Beitrag März", "Jörg Müller", OTHER_IBAN, "E2E-1"),
                read.entries().getFirst());
        assertEquals(-119000, read.entries().getLast().amountCents());
        assertNull(read.entries().getLast().counterpartyIban());
    }

    /** Lines above the table are passed over, and payer or payee is taken by the direction of the money. */
    @Test
    void aDkbFileFindsItsHeadingBelowTheAccountLines() {
        String csv = """
                "Girokonto";"DE89 3704 0044 0532 0130 00"
                "Kontostand vom 31.03.2026:";"1.000,00 €"

                "Buchungsdatum";"Wertstellung";"Status";"Zahlungspflichtige*r";"Zahlungsempfänger*in";"Verwendungszweck";"Umsatztyp";"IBAN";"Betrag (€)";"Gläubiger-ID";"Mandatsreferenz";"Kundenreferenz"
                "03.03.26";"03.03.26";"Gebucht";"Verein";"Bäckerei Schmidt";"Brötchen";"Ausgang";"";"-12,40";"";"";""
                "04.03.26";"04.03.26";"Gebucht";"Erika Muster";"Verein";"Spende";"Eingang";"";"25,00";"";"";""
                """;
        var read = csv(csv.getBytes(StandardCharsets.UTF_8), null, null);

        assertEquals(FinanceCsvPreset.DKB, read.preset());
        assertEquals("Bäckerei Schmidt", read.entries().getFirst().counterpartyName());
        assertEquals("Erika Muster", read.entries().getLast().counterpartyName());
    }

    /** Named columns read a file of any bank, with a comma, an unsigned amount and a debit marker. */
    @Test
    void namedColumnsReadAnyFile() {
        String csv = """
                Datum,Text,Name,Betrag,S/H
                2026-03-05,"Miete, März",Hausverwaltung,"800,00",S
                2026-03-06,Erstattung,Kasse,"20,00",H
                """;
        var mapping = new FinanceCsvMapping(
                null, "datum", null, "Betrag", "S/H", "Text", "Name", null, null, null, null, null);
        var read = csv(csv.getBytes(StandardCharsets.UTF_8), mapping, null);

        assertNull(read.preset());
        assertEquals(
                List.of(-80000L, 2000L),
                read.entries().stream().map(StatementEntry::amountCents).toList());
        assertEquals("Miete, März", read.entries().getFirst().purpose());
    }

    /** Unknown columns, an unreadable line, another currency and too many lines refuse the file. */
    @Test
    void badFilesAreRefused() {
        assertRefused(
                FinanceRefusal.STATEMENT_COLUMNS_UNKNOWN,
                () -> csv("a;b\n1;2\n".getBytes(StandardCharsets.UTF_8), null, null));
        var mapping =
                new FinanceCsvMapping(null, "Tag", null, "Betrag", null, null, null, null, null, null, null, "Wkz");
        assertRefused(
                FinanceRefusal.STATEMENT_ROW_UNREADABLE,
                () -> csv("Tag;Betrag;Wkz\n01.03.2026;zehn;EUR\n".getBytes(StandardCharsets.UTF_8), mapping, null));
        assertRefused(
                FinanceRefusal.STATEMENT_CURRENCY,
                () -> csv("Tag;Betrag;Wkz\n01.03.2026;10,00;USD\n".getBytes(StandardCharsets.UTF_8), mapping, null));
        assertRefused(
                FinanceRefusal.STATEMENT_MAPPING_INVALID,
                () -> csv(
                        "Tag\n".getBytes(StandardCharsets.UTF_8),
                        new FinanceCsvMapping(null, "Tag", null, null, null, null, null, null, null, null, null, null),
                        null));
        var many = new StringBuilder("Tag;Betrag;Wkz\n");
        for (int i = 0; i < 6; i++) many.append("01.03.2026;1,00;EUR\n");
        assertRefused(
                FinanceRefusal.STATEMENT_TOO_MANY_LINES,
                () -> CsvStatementReader.read(many.toString(), mapping, null, 5));
    }

    /**
     * A CAMT.053 statement yields its booked entries, a batch split into its transactions, with the other party by
     * the direction of the money and the end-to-end reference.
     */
    @Test
    void aCamtStatementIsRead() {
        var entries = CamtStatementReader.read(camt(IBAN, "EUR", ""), IBAN, 100);

        assertEquals(3, entries.size());
        assertEquals(
                new StatementEntry(
                        LocalDate.of(2026, 3, 2), -119000, "Rechnung 4711", "Ausstatter GmbH", OTHER_IBAN, "E2E-9"),
                entries.getFirst());
        assertEquals(
                List.of(3000L, 2000L),
                entries.subList(1, 3).stream().map(StatementEntry::amountCents).toList());
        assertEquals("Anna Beitrag", entries.get(1).counterpartyName());
    }

    /** A statement of another account, in another currency, or with a document type declaration is refused. */
    @Test
    void aSuspiciousCamtStatementIsRefused() {
        assertRefused(
                FinanceRefusal.STATEMENT_OTHER_ACCOUNT,
                () -> CamtStatementReader.read(camt(OTHER_IBAN, "EUR", ""), IBAN, 100));
        assertRefused(
                FinanceRefusal.STATEMENT_CURRENCY, () -> CamtStatementReader.read(camt(IBAN, "USD", ""), IBAN, 100));
        String entity = "<!DOCTYPE Document [<!ENTITY secret SYSTEM \"file:///etc/passwd\">]>";
        assertRefused(
                FinanceRefusal.STATEMENT_UNREADABLE,
                () -> CamtStatementReader.read(camt(IBAN, "EUR", entity), IBAN, 100));
        assertRefused(
                FinanceRefusal.STATEMENT_UNREADABLE,
                () -> CamtStatementReader.read("<kein".getBytes(StandardCharsets.UTF_8), IBAN, 100));
    }

    /** Two equal lines of one file stay two, and a later file with the same lines recognises both. */
    @Test
    void equalLinesKeepApartByTheirOrder() {
        var entry = new StatementEntry(LocalDate.of(2026, 3, 1), -300, "Kaffee", "", null, "");
        var first = FinanceStatementService.fingerprinted(List.of(entry, entry));
        var again = FinanceStatementService.fingerprinted(List.of(entry, entry, entry));

        assertTrue(!first.get(0).fingerprint().equals(first.get(1).fingerprint()));
        assertEquals(first.get(1).fingerprint(), again.get(1).fingerprint());
    }

    /** Equal payments of different people on one day keep apart by IBAN, or by name where there is none. */
    @Test
    void equalPaymentsOfDifferentPeopleKeepApart() {
        var anna = new StatementEntry(LocalDate.of(2026, 3, 1), 3000, "Beitrag", "Anna", null, "");
        var ben = new StatementEntry(LocalDate.of(2026, 3, 1), 3000, "Beitrag", "Ben", null, "");
        var withIban = new StatementEntry(LocalDate.of(2026, 3, 1), 3000, "Beitrag", "Anna", OTHER_IBAN, "");
        var onlyAnna = FinanceStatementService.fingerprinted(List.of(anna));
        var both = FinanceStatementService.fingerprinted(List.of(ben, anna, withIban));

        assertEquals(onlyAnna.getFirst().fingerprint(), both.get(1).fingerprint());
        assertTrue(!both.get(0).fingerprint().equals(both.get(1).fingerprint()));
        assertTrue(!both.get(2).fingerprint().equals(both.get(1).fingerprint()));
    }

    /** A cell with text after its closing quote, or a quote never closed on the last line, still reads. */
    @Test
    void aSloppyQuoteDoesNotCostTheFile() {
        var rows = CsvStatementReader.rowsOf("\"Ref\" 12;40,00\n\"letzte;1,00", ';', 10);

        assertEquals(2, rows.size());
        assertEquals(List.of("Ref 12", "40,00"), rows.getFirst());
        assertTrue(rows.getLast().getFirst().startsWith("letzte"));
    }

    private static CsvStatementReader.Read csv(byte[] data, FinanceCsvMapping mapping, FinanceCsvPreset preset) {
        return CsvStatementReader.read(StatementTexts.decode(data), mapping, preset, 100);
    }

    private static void assertRefused(FinanceRefusal expected, Executable action) {
        var refused = assertThrows(RefusalResponse.class, action);
        assertEquals(expected, refused.refusal());
    }

    /**
     * A camt amount is a plain decimal with a point and up to five decimals: a point before three digits is no
     * thousands separator there, and the amount is rounded half up to cents.
     */
    @Test
    void aCamtAmountIsADecimalRoundedToCents() {
        String xml = new String(camt(IBAN, "EUR", ""), StandardCharsets.UTF_8).replace(">1190.00<", ">12.345<");

        var entries = CamtStatementReader.read(xml.getBytes(StandardCharsets.UTF_8), IBAN, 100);

        assertEquals(-1235, entries.getFirst().amountCents());
        assertEquals(1235L, EInvoiceValues.roundedCents("12.345"));
        assertEquals(1L, EInvoiceValues.roundedCents("0.01499"));
        assertEquals(null, EInvoiceValues.roundedCents("1.123456"));
    }

    private static byte[] camt(String accountIban, String currency, String doctype) {
        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                %s
                <Document xmlns="urn:iso:std:iso:20022:tech:xsd:camt.053.001.02">
                  <BkToCstmrStmt>
                    <Stmt>
                      <Acct><Id><IBAN>%s</IBAN></Id></Acct>
                      <Ntry>
                        <Amt Ccy="%s">1190.00</Amt>
                        <CdtDbtInd>DBIT</CdtDbtInd>
                        <Sts>BOOK</Sts>
                        <BookgDt><Dt>2026-03-02</Dt></BookgDt>
                        <NtryDtls><TxDtls>
                          <Refs><EndToEndId>E2E-9</EndToEndId></Refs>
                          <RltdPties>
                            <Cdtr><Nm>Ausstatter GmbH</Nm></Cdtr>
                            <CdtrAcct><Id><IBAN>%s</IBAN></Id></CdtrAcct>
                          </RltdPties>
                          <RmtInf><Ustrd>Rechnung 4711</Ustrd></RmtInf>
                        </TxDtls></NtryDtls>
                      </Ntry>
                      <Ntry>
                        <Amt Ccy="EUR">50.00</Amt>
                        <CdtDbtInd>CRDT</CdtDbtInd>
                        <Sts><Cd>BOOK</Cd></Sts>
                        <BookgDt><Dt>2026-03-03</Dt></BookgDt>
                        <NtryDtls>
                          <TxDtls>
                            <AmtDtls><TxAmt><Amt Ccy="EUR">30.00</Amt></TxAmt></AmtDtls>
                            <RltdPties><Dbtr><Nm>Anna Beitrag</Nm></Dbtr></RltdPties>
                            <RmtInf><Ustrd>Beitrag</Ustrd></RmtInf>
                          </TxDtls>
                          <TxDtls>
                            <AmtDtls><TxAmt><Amt Ccy="EUR">20.00</Amt></TxAmt></AmtDtls>
                            <RltdPties><Dbtr><Pty><Nm>Bernd Beitrag</Nm></Pty></Dbtr></RltdPties>
                          </TxDtls>
                        </NtryDtls>
                      </Ntry>
                      <Ntry>
                        <Amt Ccy="EUR">5.00</Amt>
                        <CdtDbtInd>DBIT</CdtDbtInd>
                        <Sts>PDNG</Sts>
                        <BookgDt><Dt>2026-03-04</Dt></BookgDt>
                      </Ntry>
                    </Stmt>
                  </BkToCstmrStmt>
                </Document>
                """.formatted(doctype, accountIban, currency, OTHER_IBAN);
        return xml.getBytes(StandardCharsets.UTF_8);
    }
}
