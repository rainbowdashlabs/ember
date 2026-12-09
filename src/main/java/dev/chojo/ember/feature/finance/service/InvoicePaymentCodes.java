/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.PaymentOrder;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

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
    private final FinanceReimbursementRepository reimbursements;

    @Inject
    public InvoicePaymentCodes(
            FinanceAccessService access,
            FinanceAddressBookRepository book,
            PaymentCodeService codes,
            FinanceBankReads reads,
            FinanceReimbursementRepository reimbursements) {
        this.access = access;
        this.book = book;
        this.codes = codes;
        this.reads = reads;
        this.reimbursements = reimbursements;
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
        var invoice = requirePayable(view);
        access.requireBookkeeperOfFund(session, Objects.requireNonNull(invoice.accountId()), invoice.fundId());
        var payee = payeeOf(view);
        var png = draw(view, payee, amountCents, text);
        Integer reimbursementId = payee.reimbursementId();
        if (reimbursementId != null) {
            reads.partnerPayeeRead(session, reimbursementId, invoice.counterpartyName(), "paymentCode");
        } else {
            reads.invoiceCodeRead(session, payee.counterpartyId(), payee.memberId(), invoice.counterpartyName());
        }
        return png;
    }

    /**
     * The payment code of an open incoming invoice for the people of a partner station who keep the books of the
     * account or fund shared with them. Where only a fund is shared, drawing it from a payee's bank details is
     * recorded as the partner station's read.
     *
     * @param partner     the partner station's people as the change log records them
     * @param view        the invoice, on what is shared
     * @param amountCents the amount, the invoice's amount when left out
     * @param text        the purpose, the invoice number when left out
     * @param wholeShare  whether the whole account is shared, which gives the partner the address book anyway
     * @return the PNG image
     */
    public byte[] codeForPartner(
            ChangeActor partner,
            InvoiceView view,
            @Nullable Long amountCents,
            @Nullable String text,
            boolean wholeShare) {
        var invoice = requirePayable(view);
        var payee = payeeOf(view);
        var png = draw(view, payee, amountCents, text);
        if (!wholeShare) {
            reads.partnerInvoiceCodeRead(
                    partner, invoice.stationId(), payee.counterpartyId(), payee.memberId(), invoice.counterpartyName());
        }
        return png;
    }

    private static FinanceInvoice requirePayable(InvoiceView view) {
        var invoice = view.invoice();
        if (invoice.accountId() == null
                || invoice.direction() != InvoiceDirection.INCOMING
                || invoice.status() != InvoiceStatus.OPEN) {
            throw FinanceRefusal.INVOICE_NOT_PAYABLE.raise();
        }
        return invoice;
    }

    private byte[] draw(InvoiceView view, Payee payee, @Nullable Long amountCents, @Nullable String text) {
        var invoice = view.invoice();
        Long amount = amountCents == null ? invoice.amountCents() : PaymentCodeService.checkedAmount(amountCents);
        String purpose = text == null || text.isBlank() ? invoice.invoiceNumber() : text;
        return codes.png(
                new PaymentOrder(invoice.counterpartyName(), new Iban(payee.iban()), payee.bic(), amount, purpose));
    }

    /**
     * Who an invoice is paid to: the member of a partner station whose reimbursement it is the receipt of, with the
     * bank details that station sent along; the address book entry set as its payee where that keeps an IBAN, or the
     * member set as its payee where they gave their bank details, else what was read from its file.
     */
    Payee payeeOf(InvoiceView view) {
        var partnerPayee = reimbursements.partnerPayeeOf(view.invoice().id()).orElse(null);
        if (partnerPayee != null) {
            String partnerIban = partnerPayee.iban();
            if (partnerIban == null) throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
            return new Payee(partnerIban, partnerPayee.bic(), null, null, partnerPayee.reimbursementId());
        }
        Integer counterpartyId = view.invoice().counterpartyId();
        if (counterpartyId != null) {
            var entry = book.findById(counterpartyId).orElse(null);
            String iban = entry == null ? null : entry.iban();
            if (entry != null && iban != null) return new Payee(iban, entry.bic(), counterpartyId, null, null);
        }
        Integer memberId = view.invoice().memberId();
        if (memberId != null) {
            var bank = book.bankOf(memberId).orElse(null);
            if (bank != null) return new Payee(bank.iban(), bank.bic(), null, memberId, null);
        }
        var reading = view.reading();
        String readIban = reading == null ? null : reading.iban();
        if (reading != null && readIban != null) return new Payee(readIban, reading.bic(), null, null, null);
        throw FinanceRefusal.PAYEE_WITHOUT_IBAN.raise();
    }

    /**
     * The account an invoice is paid into.
     *
     * @param iban           the IBAN
     * @param bic            the BIC, or null
     * @param counterpartyId the address book entry the IBAN comes from, or null
     * @param memberId       the member whose bank details it comes from, or null
     * @param reimbursementId the reimbursement a partner station forwarded with the member's bank details, or null
     */
    record Payee(
            String iban,
            @Nullable String bic,
            @Nullable Integer counterpartyId,
            @Nullable Integer memberId,
            @Nullable Integer reimbursementId) {}
}
