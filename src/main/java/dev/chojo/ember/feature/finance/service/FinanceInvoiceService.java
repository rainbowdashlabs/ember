/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.AccountAccess;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
import dev.chojo.ember.util.sql.Transactions;
import io.javalin.http.UploadedFile;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The invoices kept with a station's finances.
 *
 * <p>An invoice is a document of its own kind: its file sits in the document store, but no document list
 * shows it. It arrives in the inbox, is checked into an open invoice once its account, amount and category
 * are known, and is paid or cancelled from there.
 *
 * <p>An invoice on an account is read by whoever reads the account and handled by its bookkeepers. One in the
 * inbox without an account is read and handled by the people who set up the finances and those who keep the
 * books of any account, because somebody has to sort it before it belongs anywhere. Only the bookkeepers of
 * an account put an invoice on it.
 */
@Singleton
public class FinanceInvoiceService {
    private static final Logger log = LoggerFactory.getLogger(FinanceInvoiceService.class);
    private static final long AMOUNT_LIMIT_CENTS = 99_999_999_999L;
    private static final int NUMBER_LIMIT = 100;
    private static final int NOTE_LIMIT = 2000;
    private static final int FIRST_YEAR = 1900;
    private static final int LAST_YEAR = 2200;
    private static final int RETENTION_YEARS = 10;

    private final FinanceInvoiceRepository invoices;
    private final FinanceCategoryRepository categories;
    private final FinanceAccessService access;
    private final PayeeNames payees;
    private final DocumentRepository documents;
    private final DocumentService documentService;
    private final DocumentIntake intake;
    private final StationRepository stations;

    @Inject
    public FinanceInvoiceService(
            FinanceInvoiceRepository invoices,
            FinanceCategoryRepository categories,
            FinanceAccessService access,
            PayeeNames payees,
            DocumentRepository documents,
            DocumentService documentService,
            DocumentIntake intake,
            StationRepository stations) {
        this.invoices = invoices;
        this.categories = categories;
        this.access = access;
        this.payees = payees;
        this.documents = documents;
        this.documentService = documentService;
        this.intake = intake;
        this.stations = stations;
    }

    /**
     * The invoices of the caller's station they read.
     *
     * @param session the caller
     * @return the invoices, the newest first
     */
    public List<InvoiceView> invoices(StationSession session) {
        var reader = Reader.of(session, access);
        return invoices.findByStation(session.stationId()).stream()
                .filter(view -> reader.reads(view.invoice()))
                .toList();
    }

    /**
     * The invoices of the caller's station still waiting for somebody: the open ones on the accounts they read,
     * and the ones in the inbox when they sort it.
     *
     * @param session the caller
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> waiting(StationSession session) {
        var reader = Reader.of(session, access);
        return invoices.findWaiting(session.stationId()).stream()
                .filter(invoice -> invoice.status() == InvoiceStatus.OPEN || reader.sorts())
                .filter(reader::reads)
                .toList();
    }

    /**
     * An invoice of the caller's station they read.
     *
     * @param session   the caller
     * @param invoiceId the invoice
     * @return the invoice with its file
     */
    public InvoiceView requireReadable(StationSession session, int invoiceId) {
        var reader = Reader.of(session, access);
        return invoices.findView(session.stationId(), invoiceId)
                .filter(view -> reader.reads(view.invoice()))
                .orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    /**
     * Puts a file into the inbox as an invoice.
     *
     * @param session   the caller, who sets up the finances or keeps the books of an account
     * @param file      the uploaded file, or null where the request carried none
     * @param title     what to call it, or null to call it after its file
     * @param direction which way its money goes
     * @return the invoice with its file
     */
    public InvoiceView upload(
            StationSession session, @Nullable UploadedFile file, @Nullable String title, InvoiceDirection direction) {
        if (!Reader.of(session, access).sorts()) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
        int stationId = session.stationId();
        var upload = intake.admit(stationId, StorageCategory.MEMBER_DOCUMENTS, file, DocumentDoor.STATION.intake());
        var invoice = Transactions.call(() -> {
            var document = documentService.storeInvoice(
                    stationId,
                    DocumentIntake.titleOf(title, upload),
                    upload.fileName(),
                    upload.declaredType(),
                    upload.data(),
                    Uploader.member(session.member().id()));
            return invoices.create(
                    stationId, document.id(), direction, session.member().id());
        });
        log.info("Put invoice {} into the inbox of station {}", invoice.id(), stationId);
        return requireReadable(session, invoice.id());
    }

    /**
     * Changes what is known about an invoice. A paid invoice stays as it is.
     *
     * @param session the caller, who handles the invoice
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param draft   what was entered
     * @return the invoice with its file
     */
    public InvoiceView update(StationSession session, InvoiceView view, InvoiceDraft draft) {
        var invoice = view.invoice();
        requireHandles(session, invoice);
        if (invoice.status() == InvoiceStatus.PAID) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        String name = checked(session, invoice, draft);
        if (invoice.status() != InvoiceStatus.INBOX && !complete(draft)) {
            throw FinanceRefusal.INVOICE_INCOMPLETE.raise();
        }
        invoices.update(invoice.id(), invoice.status(), draft, name)
                .orElseThrow(FinanceRefusal.INVOICE_STATE_LOCKED::raise);
        return requireReadable(session, invoice.id());
    }

    /**
     * Takes a checked invoice out of the inbox: it waits for payment from now on.
     *
     * @param session the caller, who keeps the books of the invoice's account
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     * @return the invoice with its file
     */
    public InvoiceView approve(StationSession session, InvoiceView view) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.INBOX) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        Integer accountId = invoice.accountId();
        if (accountId == null || invoice.amountCents() == null || invoice.categoryId() == null) {
            throw FinanceRefusal.INVOICE_INCOMPLETE.raise();
        }
        access.requireBookkeeper(session, accountId);
        if (!invoices.approve(invoice.id())) {
            throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        }
        return requireReadable(session, invoice.id());
    }

    /**
     * Cancels an open invoice, or takes a cancelled one back into the open ones.
     *
     * @param session   the caller, who keeps the books of the invoice's account
     * @param view      the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param cancelled whether it is cancelled from now on
     * @return the invoice with its file
     */
    public InvoiceView setCancelled(StationSession session, InvoiceView view, boolean cancelled) {
        var invoice = view.invoice();
        var from = cancelled ? InvoiceStatus.OPEN : InvoiceStatus.CANCELLED;
        if (invoice.status() != from) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        requireHandles(session, invoice);
        if (!invoices.setStatus(invoice.id(), from, cancelled ? InvoiceStatus.CANCELLED : InvoiceStatus.OPEN)) {
            throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        }
        return requireReadable(session, invoice.id());
    }

    /**
     * Removes an invoice with its file. A paid invoice is part of the books and is kept until ten years after the
     * end of the financial year it was paid in.
     *
     * @param session the caller, who handles the invoice
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     */
    public void delete(StationSession session, InvoiceView view) {
        var invoice = view.invoice();
        requireHandles(session, invoice);
        if (invoice.status() == InvoiceStatus.PAID && retainedOn(invoice, today(invoice.stationId()))) {
            throw FinanceRefusal.INVOICE_RETAINED.raise();
        }
        documentService.delete(document(invoice));
        log.info("Removed invoice {} of station {}", invoice.id(), invoice.stationId());
    }

    /**
     * Whether a paid invoice still has to be kept on a day: until ten years after the end of the financial year it
     * was paid in, as the tax code asks of bookkeeping records.
     *
     * @param invoice the invoice, paid
     * @param day     the day asked about
     * @return true while it has to be kept
     */
    boolean retainedOn(FinanceInvoice invoice, LocalDate day) {
        LocalDate paidOn = Objects.requireNonNull(invoice.paidOn(), "a paid invoice has a day it was paid");
        var yearEnd = categories.settings(invoice.stationId()).yearOf(paidOn).end();
        return day.isBefore(yearEnd.plusYears(RETENTION_YEARS));
    }

    private LocalDate today(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    private Document document(FinanceInvoice invoice) {
        return documents.findById(invoice.documentId()).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    private void requireHandles(StationSession session, FinanceInvoice invoice) {
        Integer accountId = invoice.accountId();
        if (accountId == null) {
            if (!Reader.of(session, access).sorts()) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
            return;
        }
        access.requireBookkeeper(session, accountId);
    }

    private String checked(StationSession session, FinanceInvoice invoice, InvoiceDraft draft) {
        int stationId = session.stationId();
        var direction = draft.direction();
        if (direction == null) throw FinanceRefusal.INVOICE_DIRECTION_INVALID.raise();
        Integer accountId = draft.accountId();
        if (accountId != null) {
            var account = access.requireBookkeeper(session, accountId);
            if (account.archived() && !accountId.equals(invoice.accountId())) {
                throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
            }
        }
        Integer categoryId = draft.categoryId();
        if (categoryId != null) {
            var category = categories
                    .findById(categoryId)
                    .filter(found -> found.stationId() == stationId)
                    .orElseThrow(FinanceRefusal.CATEGORY_NOT_HERE::raise);
            if (!direction.fits(category.direction())) throw FinanceRefusal.INVOICE_CATEGORY_DIRECTION.raise();
            if (category.archived() && !categoryId.equals(invoice.categoryId())) {
                throw FinanceRefusal.BOOKING_CATEGORY_ARCHIVED.raise();
            }
        }
        Long amount = draft.amountCents();
        if (amount != null && amount <= 0) throw FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE.raise();
        if (amount != null && amount > AMOUNT_LIMIT_CENTS) throw FinanceRefusal.PAYMENT_AMOUNT_TOO_HIGH.raise();
        Integer rate = draft.vatRatePermille();
        Long vat = draft.vatCents();
        if ((rate != null && (rate < 0 || rate > 1000))
                || (vat != null && (vat < 0 || (amount != null && vat > amount)))) {
            throw FinanceRefusal.INVOICE_VAT_INVALID.raise();
        }
        requireInRange(draft.invoiceDate());
        requireInRange(draft.dueDate());
        if (Objects.requireNonNullElse(draft.invoiceNumber(), "").length() > NUMBER_LIMIT
                || Objects.requireNonNullElse(draft.note(), "").length() > NOTE_LIMIT) {
            throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        }
        return payees.nameOf(stationId, draft.counterpartyId(), draft.memberId(), draft.counterpartyName());
    }

    private static boolean complete(InvoiceDraft draft) {
        return draft.accountId() != null && draft.amountCents() != null && draft.categoryId() != null;
    }

    private static void requireInRange(@Nullable LocalDate day) {
        if (day != null && (day.getYear() < FIRST_YEAR || day.getYear() > LAST_YEAR)) {
            throw FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE.raise();
        }
    }

    /** What one caller reads of a station's invoices. */
    private record Reader(Map<Integer, AccountAccess> accounts, boolean sorts) {
        static Reader of(StationSession session, FinanceAccessService access) {
            var accounts = new HashMap<Integer, AccountAccess>();
            access.readable(session)
                    .forEach(readable -> accounts.put(readable.account().id(), readable.access()));
            boolean keepsBooks = accounts.values().stream().anyMatch(AccountAccess::books);
            return new Reader(accounts, keepsBooks || session.hasPermission(StationPermission.FINANCE_MANAGER));
        }

        boolean reads(FinanceInvoice invoice) {
            Integer accountId = invoice.accountId();
            return accountId == null ? sorts : accounts.containsKey(accountId);
        }
    }
}
