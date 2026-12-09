/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

/**
 * The payment code a banking app scans to pay an incoming invoice: the payee's IBAN from the address book entry or
 * the bank details of the member set as its payee, or else from the e-invoice or payment code read from its file, the
 * open amount and the invoice number as purpose.
 */
@Singleton
public class InvoicePaymentCodes {
    private final FinanceAccessService access;
    private final FinanceAddressBookRepository book;
    private final PaymentCodeService codes;
    private final FinanceBankReads reads;

    @Inject
    public InvoicePaymentCodes(
            FinanceAccessService access,
            FinanceAddressBookRepository book,
            PaymentCodeService codes,
            FinanceBankReads reads) {
        this.access = access;
        this.book = book;
        this.codes = codes;
        this.reads = reads;
    }

    /**
     * The payment code of an open incoming invoice, for whoever keeps the books of its account or fund. A fund
     * bookkeeper drawing it from a payee's bank details is recorded as having read them.
     *
     * @param session     the caller
     * @param view        the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param amountCents the amount, the invoice's amount when left out
     * @param text        the purpose, the invoice number when left out
     * @return the PNG image
     */
    public byte[] codeFor(StationSession session, InvoiceView view, @Nullable Long amountCents, @Nullable String text) {
        var invoice = view.invoice();
        Integer accountId = invoice.accountId();
        if (accountId == null
                || invoice.direction() != InvoiceDirection.INCOMING
                || invoice.status() != InvoiceStatus.OPEN) {
            throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        }
        access.requireBookkeeperOfFund(session, accountId, invoice.fundId());
        var payee = payeeOf(view);
        Long amount = amountCents == null ? invoice.amountCents() : PaymentCodeService.checkedAmount(amountCents);
        String purpose = text == null || text.isBlank() ? invoice.invoiceNumber() : text;
        var png = codes.png(
                new PaymentOrder(invoice.counterpartyName(), new Iban(payee.iban()), payee.bic(), amount, purpose));
        reads.invoiceCodeRead(session, payee.counterpartyId(), payee.memberId(), invoice.counterpartyName());
        return png;
    }

    /**
     * Who an invoice is paid to: the address book entry set as its payee where that keeps an IBAN, or the member set as
     * its payee where they gave their bank details, else what was read from its file.
     */
    Payee payeeOf(InvoiceView view) {
        Integer counterpartyId = view.invoice().counterpartyId();
        if (counterpartyId != null) {
            var entry = book.findById(counterpartyId).orElse(null);
            String iban = entry == null ? null : entry.iban();
            if (entry != null && iban != null) return new Payee(iban, entry.bic(), counterpartyId, null);
        }
        Integer memberId = view.invoice().memberId();
        if (memberId != null) {
            var bank = book.bankOf(memberId).orElse(null);
            if (bank != null) return new Payee(bank.iban(), bank.bic(), null, memberId);
        }
        var reading = view.reading();
        String readIban = reading == null ? null : reading.iban();
        if (reading != null && readIban != null) return new Payee(readIban, reading.bic(), null, null);
        throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
    }

    /**
     * The account an invoice is paid into.
     *
     * @param iban           the IBAN
     * @param bic            the BIC, or null
     * @param counterpartyId the address book entry the IBAN comes from, or null
     * @param memberId       the member whose bank details it comes from, or null
     */
    record Payee(
            String iban,
            @Nullable String bic,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId) {}
}
