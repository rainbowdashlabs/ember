/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.event.events.FinanceInvoiceAmountChanged;
import dev.chojo.ember.event.events.FinanceInvoiceApproved;
import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentDoor;
import dev.chojo.ember.feature.documents.service.DocumentIntake;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.entity.ReadableFund;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.feature.storage.entity.StorageCategory;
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
import java.util.Optional;
import java.util.Set;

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
 *
 * <p>The receipt of a reimbursement is an invoice too, handled like any other, except that it is cancelled or
 * removed through its reimbursement only. Letting an invoice out of the inbox is announced, so a member whose
 * receipt it is learns their reimbursement was approved, and so is a changed amount of an invoice out of the inbox,
 * so the procurements bought on it are priced again.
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
    private final InvoiceInbox inbox;
    private final FinanceReimbursementRepository reimbursements;
    private final ReimbursementHandlers handlers;
    private final DomainEventBus eventBus;

    @Inject
    public FinanceInvoiceService(
            FinanceInvoiceRepository invoices,
            FinanceCategoryRepository categories,
            FinanceAccessService access,
            PayeeNames payees,
            DocumentRepository documents,
            DocumentService documentService,
            DocumentIntake intake,
            StationRepository stations,
            InvoiceInbox inbox,
            FinanceReimbursementRepository reimbursements,
            ReimbursementHandlers handlers,
            DomainEventBus eventBus) {
        this.invoices = invoices;
        this.categories = categories;
        this.access = access;
        this.payees = payees;
        this.documents = documents;
        this.documentService = documentService;
        this.intake = intake;
        this.stations = stations;
        this.inbox = inbox;
        this.reimbursements = reimbursements;
        this.handlers = handlers;
        this.eventBus = eventBus;
    }

    /**
     * The invoices of the caller's station they read.
     *
     * @param session the caller
     * @return the invoices, the newest first
     */
    public List<InvoiceView> invoices(StationSession session) {
        var reader = reader(session);
        return invoices.findByStation(session.stationId()).stream()
                .filter(view -> reader.reads(view.invoice()))
                .map(reader::marked)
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
        var reader = reader(session);
        return invoices.findWaiting(session.stationId()).stream()
                .filter(invoice -> invoice.status() == InvoiceStatus.OPEN || reader.sorts())
                .filter(reader::reads)
                .toList();
    }

    /**
     * The open invoices of the caller's station they may pay: those they read, without the receipt of their own
     * reimbursement, which another person pays, and without an invoice issued for dues, which is paid at the dues.
     * An approved reimbursement waits here as its open receipt.
     *
     * @param session the caller
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> payable(StationSession session) {
        return payableFor(session);
    }

    /**
     * The open invoices on one account, for the people of a partner station keeping its books there. Receipts of
     * reimbursements are among them, since they handle those as its bookkeepers here do; an invoice issued for dues
     * is not, since it is paid at the dues.
     *
     * @param stationId the station keeping the account
     * @param accountId the account
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> openOn(int stationId, int accountId) {
        var ofDues = invoices.settledByDuesAt(stationId);
        return invoices.findOpenOn(stationId, accountId).stream()
                .filter(invoice -> !ofDues.contains(invoice.id()))
                .toList();
    }

    private List<FinanceInvoice> payableFor(StationSession session) {
        var reader = reader(session);
        var ofDues = invoices.settledByDuesAt(session.stationId());
        return invoices.findWaiting(session.stationId()).stream()
                .filter(invoice -> invoice.status() == InvoiceStatus.OPEN)
                .filter(reader::reads)
                .filter(invoice -> !reader.ownReceipt(invoice))
                .filter(invoice -> !ofDues.contains(invoice.id()))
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
        var reader = reader(session);
        return invoices.findView(session.stationId(), invoiceId)
                .filter(view -> reader.reads(view.invoice()))
                .map(reader::marked)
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
        if (!access.sortsInbox(session)) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
        int stationId = session.stationId();
        var upload = intake.admit(stationId, StorageCategory.MEMBER_DOCUMENTS, file, DocumentDoor.STATION.intake());
        var invoice = inbox.receive(
                stationId,
                new InvoiceArrival(
                        DocumentIntake.titleOf(title, upload),
                        upload.fileName(),
                        upload.declaredType(),
                        upload.data(),
                        Uploader.member(session.member().id()),
                        direction,
                        null,
                        null));
        return requireReadable(session, invoice.id());
    }

    /**
     * Puts the file of a procurement's invoice into the inbox as an incoming invoice. Whoever manages procurements
     * hands in what they ordered on, whether or not they sort the inbox; it waits there without an account for those
     * who do.
     *
     * @param session the caller, who manages procurements
     * @param file    the uploaded file, or null where the request carried none
     * @param title   what to call it, or null to call it after its file
     * @return the invoice
     */
    public FinanceInvoice receiveForProcurement(
            StationSession session, @Nullable UploadedFile file, @Nullable String title) {
        int stationId = session.stationId();
        var upload = intake.admit(stationId, StorageCategory.MEMBER_DOCUMENTS, file, DocumentDoor.STATION.intake());
        return inbox.receive(
                stationId,
                new InvoiceArrival(
                        DocumentIntake.titleOf(title, upload),
                        upload.fileName(),
                        upload.declaredType(),
                        upload.data(),
                        Uploader.member(session.member().id()),
                        InvoiceDirection.INCOMING,
                        null,
                        null));
    }

    /**
     * An invoice of the caller's station a procurement may name: an incoming one they read that waits for payment or
     * is paid. The receipt of a reimbursement is the member's outlay, not a purchase, and is never named.
     *
     * @param session   the caller
     * @param invoiceId the invoice
     * @return the invoice
     */
    public FinanceInvoice requireLinkable(StationSession session, int invoiceId) {
        var invoice = requireReadable(session, invoiceId).invoice();
        boolean openOrPaid = invoice.status() == InvoiceStatus.OPEN || invoice.status() == InvoiceStatus.PAID;
        boolean receipt = reimbursements.findByInvoice(invoice.id()).isPresent();
        if (invoice.direction() != InvoiceDirection.INCOMING || !openOrPaid || receipt) {
            throw FinanceRefusal.INVOICE_NOT_LINKABLE.raise();
        }
        return invoice;
    }

    /**
     * The invoices procurements of the caller's station name, each with whether the caller reads it. Whoever does not
     * read an invoice learns its state from it and nothing else.
     *
     * @param session the caller
     * @return the invoices by id
     */
    public Map<Integer, NamedInvoice> namedByProcurements(StationSession session) {
        var reader = reader(session);
        var named = new HashMap<Integer, NamedInvoice>();
        invoices.findNamedByProcurements(session.stationId())
                .forEach(invoice -> named.put(invoice.id(), new NamedInvoice(invoice, reader.reads(invoice))));
        return named;
    }

    /**
     * The gross amount of an invoice of a station, where it is known.
     *
     * @param stationId the station
     * @param invoiceId the invoice
     * @return the amount in euro cents, empty for an invoice of another station or one without an amount yet
     */
    public Optional<Long> amountOf(int stationId, int invoiceId) {
        return invoices.findById(invoiceId)
                .filter(invoice -> invoice.stationId() == stationId)
                .map(FinanceInvoice::amountCents);
    }

    /**
     * An invoice a procurement names, as one caller is allowed to see it.
     *
     * @param invoice  the invoice
     * @param readable whether the caller reads it; otherwise only its state is theirs to see
     */
    public record NamedInvoice(FinanceInvoice invoice, boolean readable) {}

    /**
     * Puts a file in as an invoice on an account whose books the keeper keeps, for the people of a partner station
     * the account is shared with as manager. It waits in the inbox of its account until it is checked. The file is
     * held to the same rules as one uploaded at the station.
     *
     * @param keeper    who handles it
     * @param accountId the account, whose books the keeper keeps
     * @param fundId    the fund of the account it goes to where the keeper keeps that fund only, or null
     * @param upload    the file
     * @param title     what to call it, or null to call it after its file
     * @param direction which way its money goes
     * @return the invoice with its file
     */
    public InvoiceView uploadAs(
            InvoiceKeeper keeper,
            int accountId,
            @Nullable Integer fundId,
            DocumentIntake.Upload upload,
            @Nullable String title,
            InvoiceDirection direction) {
        keeper.requireKept(accountId, fundId);
        int stationId = keeper.stationId();
        String type = intake.take(stationId, StorageCategory.MEMBER_DOCUMENTS, upload, DocumentDoor.STATION.intake());
        var invoice = inbox.receive(
                stationId,
                new InvoiceArrival(
                        DocumentIntake.titleOf(title, upload),
                        upload.fileName(),
                        type,
                        upload.data(),
                        Uploader.nobody(),
                        direction,
                        accountId,
                        null));
        if (fundId != null) invoices.setFund(invoice.id(), fundId);
        return requireView(stationId, invoice.id());
    }

    /**
     * The invoices on one account, for the people of a partner station it is shared with. The receipt of a
     * reimbursement shows only to those keeping the account's books, who handle it there as its bookkeepers here do;
     * they are never the member who filed it. An invoice the station issued shows a reader there only its row,
     * without the file and the recipient, as it does a reader here.
     *
     * @param stationId the station keeping the account
     * @param accountId the account
     * @param books     whether they keep the account's books
     * @return the invoices, the newest first
     */
    public List<InvoiceView> invoicesOn(int stationId, int accountId, boolean books) {
        var receipts = books ? Map.<Integer, @Nullable Integer>of() : reimbursements.receiptOwners(stationId);
        var issued = books ? Set.<Integer>of() : invoices.issuedAt(stationId);
        return invoices.findByAccount(stationId, accountId).stream()
                .filter(view -> !receipts.containsKey(view.invoice().id()))
                .map(view -> issued.contains(view.invoice().id()) ? view.withoutFile() : view)
                .toList();
    }

    /**
     * One invoice on an account, for the people of a partner station it is shared with. A receipt of a
     * reimbursement is there only for those keeping the account's books, and an invoice the station issued shows a
     * reader there only its row.
     *
     * @param stationId the station keeping the account
     * @param accountId the account
     * @param invoiceId the invoice
     * @param books     whether they keep the account's books
     * @return the invoice with its file
     */
    public InvoiceView requireOn(int stationId, int accountId, int invoiceId, boolean books) {
        return invoices.findView(stationId, invoiceId)
                .filter(view -> Integer.valueOf(accountId).equals(view.invoice().accountId()))
                .filter(view -> books
                        || reimbursements.findByInvoice(view.invoice().id()).isEmpty())
                .map(view -> books || !invoices.issued(view.invoice().id()) ? view : view.withoutFile())
                .orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    /**
     * Changes what is known about an invoice. A paid invoice stays as it is, and so does one the station issued,
     * whose number and file went out as they are.
     *
     * @param session the caller, who handles the invoice
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param draft   what was entered
     * @return the invoice with its file
     */
    public InvoiceView update(StationSession session, InvoiceView view, InvoiceDraft draft) {
        updateAs(keeperOf(session), view, draft);
        return requireReadable(session, view.invoice().id());
    }

    /**
     * Changes what is known about an invoice, for a keeper of its books. A paid invoice stays as it is.
     *
     * @param keeper who handles it
     * @param view   the invoice, already known to be read by the keeper
     * @param draft  what was entered
     * @return the invoice with its file
     */
    public InvoiceView updateAs(InvoiceKeeper keeper, InvoiceView view, InvoiceDraft draft) {
        var invoice = view.invoice();
        keeper.requireHandles(invoice);
        requireNotOwnReceipt(keeper, invoice);
        if (invoice.status() == InvoiceStatus.PAID) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        requireNotIssued(invoice);
        var placed = withFund(draft, fundFor(invoice, draft));
        String name = checked(keeper, invoice, placed);
        if (invoice.status() != InvoiceStatus.INBOX && !complete(placed)) {
            throw FinanceRefusal.INVOICE_INCOMPLETE.raise();
        }
        invoices.update(invoice.id(), invoice.status(), placed, name)
                .orElseThrow(FinanceRefusal.INVOICE_STATE_LOCKED::raise);
        if (invoice.status() != InvoiceStatus.INBOX && !Objects.equals(invoice.amountCents(), draft.amountCents())) {
            eventBus.publish(new FinanceInvoiceAmountChanged(keeper.stationId(), invoice.id()));
        }
        return requireView(keeper.stationId(), invoice.id());
    }

    /**
     * Takes a checked invoice out of the inbox: it waits for payment from now on.
     *
     * @param session the caller, who keeps the books of the invoice's account
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     * @return the invoice with its file
     */
    public InvoiceView approve(StationSession session, InvoiceView view) {
        approveAs(keeperOf(session), view);
        return requireReadable(session, view.invoice().id());
    }

    /**
     * Takes a checked invoice out of the inbox, for a keeper of the books of its account.
     *
     * @param keeper who handles it
     * @param view   the invoice, already known to be read by the keeper
     * @return the invoice with its file
     */
    public InvoiceView approveAs(InvoiceKeeper keeper, InvoiceView view) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.INBOX) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        Integer accountId = invoice.accountId();
        if (accountId == null || invoice.amountCents() == null || invoice.categoryId() == null) {
            throw FinanceRefusal.INVOICE_INCOMPLETE.raise();
        }
        keeper.requireKept(accountId, invoice.fundId());
        requireNotOwnReceipt(keeper, invoice);
        if (!invoices.approve(invoice.id())) {
            throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        }
        eventBus.publish(new FinanceInvoiceApproved(keeper.stationId(), invoice.id()));
        return requireView(keeper.stationId(), invoice.id());
    }

    /**
     * Cancels an open invoice, or takes a cancelled one back into the open ones. A cancelled invoice the station
     * issued stays cancelled; a new one is issued instead.
     *
     * @param session   the caller, who keeps the books of the invoice's account
     * @param view      the invoice, already checked by {@link FinanceInvoiceGuards}
     * @param cancelled whether it is cancelled from now on
     * @return the invoice with its file
     */
    public InvoiceView setCancelled(StationSession session, InvoiceView view, boolean cancelled) {
        setCancelledAs(keeperOf(session), view, cancelled);
        return requireReadable(session, view.invoice().id());
    }

    /**
     * Cancels an open invoice, or takes a cancelled one back, for a keeper of the books of its account.
     *
     * @param keeper    who handles it
     * @param view      the invoice, already known to be read by the keeper
     * @param cancelled whether it is cancelled from now on
     * @return the invoice with its file
     */
    public InvoiceView setCancelledAs(InvoiceKeeper keeper, InvoiceView view, boolean cancelled) {
        var invoice = view.invoice();
        var from = cancelled ? InvoiceStatus.OPEN : InvoiceStatus.CANCELLED;
        if (invoice.status() != from) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        keeper.requireHandles(invoice);
        requireNoReceipt(invoice);
        if (!cancelled) requireNotIssued(invoice);
        if (!invoices.setStatus(invoice.id(), from, cancelled ? InvoiceStatus.CANCELLED : InvoiceStatus.OPEN)) {
            throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        }
        return requireView(keeper.stationId(), invoice.id());
    }

    /**
     * Removes an invoice with its file. A paid invoice is part of the books and is kept until ten years after the
     * end of the financial year it was paid in. An invoice the station issued keeps its number and is never removed;
     * it is cancelled instead.
     *
     * @param session the caller, who handles the invoice
     * @param view    the invoice, already checked by {@link FinanceInvoiceGuards}
     */
    public void delete(StationSession session, InvoiceView view) {
        deleteAs(keeperOf(session), view);
    }

    /**
     * Removes an invoice with its file, for whoever handles it, as long as it need not be kept.
     *
     * @param keeper who handles it
     * @param view   the invoice, already known to be read by the keeper
     */
    public void deleteAs(InvoiceKeeper keeper, InvoiceView view) {
        var invoice = view.invoice();
        keeper.requireHandles(invoice);
        requireNoReceipt(invoice);
        requireNotIssued(invoice);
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

    /**
     * Refuses to cancel or remove the receipt of a reimbursement as an invoice: the reimbursement would lose its
     * receipt without the member learning why. Rejecting or withdrawing the reimbursement lets the receipt go.
     */
    private void requireNoReceipt(FinanceInvoice invoice) {
        if (reimbursements.findByInvoice(invoice.id()).isPresent()) throw FinanceRefusal.INVOICE_IS_RECEIPT.raise();
    }

    private void requireNotIssued(FinanceInvoice invoice) {
        if (invoices.issued(invoice.id())) throw FinanceRefusal.INVOICE_ISSUED.raise();
    }

    private LocalDate today(int stationId) {
        return StationFormat.today(stations.findById(stationId).orElse(null));
    }

    private Document document(FinanceInvoice invoice) {
        return documents.findById(invoice.documentId()).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    private InvoiceKeeper keeperOf(StationSession session) {
        var readable = access.readable(session);
        return new InvoiceKeeper(
                session.stationId(),
                readable,
                FinanceAccessService.sortsInbox(session, readable),
                session.member().id(),
                access.readableFunds(session));
    }

    /**
     * Refuses a keeper who acts on the receipt of their own reimbursement. The people of a partner station never
     * filed one here, since a reimbursement is asked from the member's own station.
     */
    private void requireNotOwnReceipt(InvoiceKeeper keeper, FinanceInvoice invoice) {
        Integer memberId = keeper.memberId();
        if (memberId != null && reimbursements.isReceiptOf(invoice.id(), memberId)) {
            throw FinanceRefusal.REIMBURSEMENT_OWN.raise();
        }
    }

    private InvoiceView requireView(int stationId, int invoiceId) {
        return invoices.findView(stationId, invoiceId).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    private String checked(InvoiceKeeper keeper, FinanceInvoice invoice, InvoiceDraft draft) {
        int stationId = keeper.stationId();
        var direction = draft.direction();
        if (direction == null) throw FinanceRefusal.INVOICE_DIRECTION_INVALID.raise();
        Integer accountId = draft.accountId();
        if (accountId != null) {
            var account = keeper.requireKept(accountId, draft.fundId());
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

    /**
     * The fund an invoice belongs to once its account is set: the one it names, the one it had where it keeps its
     * account and names none, else the account's first fund on a split account.
     */
    private @Nullable Integer fundFor(FinanceInvoice invoice, InvoiceDraft draft) {
        Integer accountId = draft.accountId();
        if (accountId == null) return null;
        Integer named = draft.fundId();
        if (named == null && accountId.equals(invoice.accountId())) named = invoice.fundId();
        if (named != null && named.equals(invoice.fundId()) && accountId.equals(invoice.accountId())) {
            access.requireFundOf(accountId, named);
            return named;
        }
        return access.fundOf(accountId, named);
    }

    private static InvoiceDraft withFund(InvoiceDraft draft, @Nullable Integer fundId) {
        return new InvoiceDraft(
                draft.direction(),
                draft.accountId(),
                draft.categoryId(),
                draft.counterpartyId(),
                draft.memberId(),
                draft.counterpartyName(),
                draft.invoiceNumber(),
                draft.invoiceDate(),
                draft.dueDate(),
                draft.amountCents(),
                draft.vatRatePermille(),
                draft.vatCents(),
                draft.note(),
                fundId);
    }

    private static boolean complete(InvoiceDraft draft) {
        return draft.accountId() != null && draft.amountCents() != null && draft.categoryId() != null;
    }

    private static void requireInRange(@Nullable LocalDate day) {
        if (day != null && (day.getYear() < FIRST_YEAR || day.getYear() > LAST_YEAR)) {
            throw FinanceRefusal.BOOKING_DATE_OUT_OF_RANGE.raise();
        }
    }

    /**
     * Who handles invoices: the accounts they read, with whether they keep their books, and whether they sort the
     * inbox. A member of the station is one; the people of a partner station are another, with the shared account
     * as the only one they read and no inbox to sort.
     *
     * @param stationId the station whose invoices are handled
     * @param readable  the accounts they read with their access
     * @param sorts     whether they sort the invoices in the inbox without an account
     * @param memberId  the member of the station acting, or null for the people of a partner station
     */
    public record InvoiceKeeper(
            int stationId,
            List<ReadableAccount> readable,
            boolean sorts,
            @Nullable Integer memberId,
            List<ReadableFund> funds) {

        /**
         * A keeper of whole accounts only, as the people of a partner station an account is shared with whole are.
         *
         * @param stationId the station the invoices belong to
         * @param readable  the accounts the keeper reaches
         * @param sorts     whether the keeper sorts the inbox
         * @param memberId  the member acting, or null for a partner station's person
         */
        public InvoiceKeeper(int stationId, List<ReadableAccount> readable, boolean sorts, @Nullable Integer memberId) {
            this(stationId, readable, sorts, memberId, List.of());
        }

        /**
         * An account whose books the keeper keeps as a whole, or of whose fund the keeper keeps the books.
         *
         * @param accountId the account
         * @param fundId    the fund a record of the account belongs to, null only on an account that is not split
         * @return the account
         */
        public FinanceAccount requireKept(int accountId, @Nullable Integer fundId) {
            var whole = readable.stream()
                    .filter(each -> each.account().id() == accountId)
                    .findFirst();
            if (whole.isPresent() && whole.get().access().books())
                return whole.get().account();
            var own = funds.stream()
                    .filter(each -> each.account().id() == accountId)
                    .filter(each -> fundId != null
                            && each.fund().id() == fundId
                            && each.access().books())
                    .findFirst();
            if (own.isPresent()) return own.get().account();
            if (whole.isEmpty()
                    && funds.stream().noneMatch(each -> each.account().id() == accountId)) {
                throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
            }
            throw FinanceRefusal.ACCOUNT_NOT_BOOKED_BY_YOU.raise();
        }

        /**
         * Refuses a keeper who may not handle an invoice: one in the inbox without an account needs a sorter, one
         * on an account a keeper of that account's books.
         *
         * @param invoice the invoice
         */
        public void requireHandles(FinanceInvoice invoice) {
            Integer accountId = invoice.accountId();
            if (accountId == null) {
                if (!sorts) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
                return;
            }
            requireKept(accountId, invoice.fundId());
        }
    }

    /** What one caller reads of a station's invoices. */
    private Reader reader(StationSession session) {
        var readable = access.readable(session);
        var reach = access.reachOf(session, readable);
        var receipts = reimbursements.receiptOwners(session.stationId());
        var handling = receipts.isEmpty() ? null : handlers.of(session);
        return new Reader(
                session.member().id(),
                reach,
                FinanceAccessService.sortsInbox(session, readable),
                receipts,
                handling,
                invoices.issuedAt(session.stationId()));
    }

    /**
     * Refuses a member who acts on the receipt of their own reimbursement: a second person changes, approves and
     * pays it, and undoes its payment.
     *
     * @param reimbursements where receipts are recorded
     * @param session        the caller
     * @param invoice        the invoice acted on
     */
    static void requireNotOwnReceipt(
            FinanceReimbursementRepository reimbursements, StationSession session, FinanceInvoice invoice) {
        if (reimbursements.isReceiptOf(invoice.id(), session.member().id())) {
            throw FinanceRefusal.REIMBURSEMENT_OWN.raise();
        }
    }

    /**
     * What a caller reads of the invoices. A receipt of a reimbursement shows only to those who handle it, so a
     * plain viewer of its account learns of it once it is booked, like any booking, and whoever handles it reads it
     * even without reading its account, as a sorter taking over an account nobody else keeps the books of. The reader's own receipt is
     * marked, so its page leaves approving and paying it to somebody else. An invoice the station issued shows a
     * reader who does not keep the books of its account only its row, without the file and what it shows of the
     * recipient.
     */
    private record Reader(
            int memberId,
            FinanceReach reach,
            boolean sorts,
            Map<Integer, @Nullable Integer> receipts,
            ReimbursementHandlers.@Nullable Handling handling,
            Set<Integer> issued) {
        boolean reads(FinanceInvoice invoice) {
            Integer accountId = invoice.accountId();
            if (receipts.containsKey(invoice.id())) {
                return handling != null && handling.handles(accountId, receipts.get(invoice.id()));
            }
            return accountId == null ? sorts : reach.reads(accountId, invoice.fundId());
        }

        boolean ownReceipt(FinanceInvoice invoice) {
            return Integer.valueOf(memberId).equals(receipts.get(invoice.id()));
        }

        InvoiceView marked(InvoiceView view) {
            var invoice = view.invoice();
            var own = view.withOwnReceipt(Integer.valueOf(memberId).equals(receipts.get(invoice.id())));
            return issued.contains(invoice.id()) && !keepsBooksOf(invoice) ? own.withoutFile() : own;
        }

        private boolean keepsBooksOf(FinanceInvoice invoice) {
            Integer accountId = invoice.accountId();
            return accountId != null && reach.books(accountId, invoice.fundId());
        }
    }
}
