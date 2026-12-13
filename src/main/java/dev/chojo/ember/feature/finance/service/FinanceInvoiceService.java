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
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceActor;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceDays;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.InvoiceAction;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceOrigin;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.InvoiceView;
import dev.chojo.ember.feature.finance.entity.ReimbursementReceipt;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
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
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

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
    private static final int NUMBER_LIMIT = 100;
    private static final int NOTE_LIMIT = 2000;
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
    private final FinanceChangeLog changes;
    private final FinanceBookingRepository bookings;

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
            DomainEventBus eventBus,
            FinanceChangeLog changes,
            FinanceBookingRepository bookings) {
        this.invoices = invoices;
        this.bookings = bookings;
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
        this.changes = changes;
    }

    /**
     * The invoices of the caller's station they read. The receipt of a reimbursement not approved yet is left out,
     * since it moves only through its reimbursement.
     *
     * @param session the caller
     * @return the invoices, the newest first
     */
    public List<InvoiceView> invoices(StationSession session) {
        var reader = reader(access.actorOf(session));
        return invoices.findByStation(session.stationId()).stream()
                .filter(view -> !reader.unapprovedReceipt(view.invoice()))
                .filter(view -> reader.reads(view.invoice()))
                .map(reader::marked)
                .collect(Collectors.collectingAndThen(Collectors.toList(), this::withUploaders));
    }

    /**
     * The invoices with the name of the member who uploaded each uploaded one, for readers of the station itself; a
     * partner station reading a shared account learns no names of the station's members this way.
     */
    private List<InvoiceView> withUploaders(List<InvoiceView> views) {
        var uploaders = views.stream()
                .filter(view -> view.origin() == InvoiceOrigin.UPLOADED)
                .map(view -> view.invoice().createdBy())
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (uploaders.isEmpty()) return views;
        var names = payees.calledNames(uploaders);
        return views.stream()
                .map(view -> {
                    Integer createdBy = view.invoice().createdBy();
                    if (view.origin() != InvoiceOrigin.UPLOADED || createdBy == null) return view;
                    return view.withUploader(names.get(createdBy));
                })
                .toList();
    }

    /**
     * Which of some invoices the caller reads, by the rule of {@link #invoices(StationSession)}: the receipt of a
     * reimbursement only for whoever sorts or handles it, and not before it is approved.
     *
     * @param session    the caller
     * @param invoiceIds the invoices, of any station
     * @return those of them at the caller's station the caller reads
     */
    public Set<Integer> readableAmong(StationSession session, Collection<Integer> invoiceIds) {
        if (invoiceIds.isEmpty()) return Set.of();
        var reader = reader(access.actorOf(session));
        return invoices.findByIds(session.stationId(), invoiceIds).stream()
                .filter(invoice -> !reader.unapprovedReceipt(invoice))
                .filter(reader::reads)
                .map(FinanceInvoice::id)
                .collect(Collectors.toSet());
    }

    /**
     * The invoices of the caller's station still waiting for somebody: the open ones on the accounts they read,
     * and the ones in the inbox when they sort it. The receipt of a reimbursement not approved yet waits on its
     * reimbursement instead.
     *
     * @param session the caller
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> waiting(StationSession session) {
        var reader = reader(access.actorOf(session));
        return invoices.findWaiting(session.stationId()).stream()
                .filter(invoice -> !reader.unapprovedReceipt(invoice))
                .filter(invoice ->
                        invoice.status() == InvoiceStatus.OPEN || reader.actor().sortsInbox())
                .filter(reader::reads)
                .toList();
    }

    /**
     * The open invoices of the caller's station they may pay: those they read, without the receipt of their own
     * reimbursement, which another person pays, and without an invoice issued for dues, which is paid at the dues.
     * An approved reimbursement waits here as its open receipt.
     *
     * @param actor the member acting
     * @return the invoices, the one due first first and those without a due date last
     */
    public List<FinanceInvoice> payable(FinanceActor actor) {
        var reader = reader(actor);
        return invoices.findWaiting(actor.stationId()).stream()
                .filter(invoice -> invoice.status() == InvoiceStatus.OPEN)
                .filter(reader::reads)
                .filter(invoice -> !reader.ownReceipt(invoice))
                .filter(invoice -> !invoice.billsDues())
                .toList();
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
        return invoices.findOpenOn(stationId, accountId).stream()
                .filter(invoice -> !invoice.billsDues())
                .toList();
    }

    /**
     * The positions an invoice the caller reads charges, where it was issued here; none for an invoice that came in.
     *
     * @param view the invoice, already read by the caller
     * @return the positions in the invoice's order
     */
    public List<FinanceInvoicePosition> positions(InvoiceView view) {
        return invoices.positionsOf(view.invoice().id());
    }

    /**
     * An invoice of the station a member reads, as they see it.
     *
     * @param actor     the member acting
     * @param invoiceId the invoice
     * @return the invoice with its file, empty for one of another station or one they do not read
     */
    public Optional<InvoiceView> findReadable(FinanceActor actor, int invoiceId) {
        var reader = reader(actor);
        return invoices.findView(actor.stationId(), invoiceId)
                .filter(view -> reader.reads(view.invoice()))
                .map(reader::marked)
                .map(view -> withUploaders(List.of(view)).getFirst())
                .map(view -> acted(reader, view));
    }

    /**
     * An invoice with what a reader may do with it and with each of its payments: a payment is taken back by whoever
     * may pay the invoice, while the year of its booking is not closed.
     */
    private InvoiceView acted(Reader reader, InvoiceView view) {
        var actions = actionsOf(reader, view.invoice());
        Integer accountId = view.invoice().accountId();
        boolean undoes = accountId != null && paysOn(reader, view.invoice());
        int lastClosed = undoes ? bookings.lastClosedYear(accountId).orElse(Integer.MIN_VALUE) : Integer.MIN_VALUE;
        return view.withActions(actions)
                .withPayments(view.payments().stream()
                        .map(payment -> payment.undoable(undoes && payment.year() > lastClosed))
                        .toList());
    }

    /** Whether the reader may pay on an invoice's account or fund: a keeper of its books, not for their own receipt. */
    private static boolean paysOn(Reader reader, FinanceInvoice invoice) {
        Integer accountId = invoice.accountId();
        return accountId != null
                && !reader.ownReceipt(invoice)
                && !invoice.billsDues()
                && reader.actor().mayKeep(accountId, invoice.fundId());
    }

    /**
     * What a reader may do with an invoice, each action allowed exactly where its request passes the checks of this
     * service and of {@link FinanceActor}. The reader's facts are read once, so the actions cost no query beyond the
     * retention of a paid invoice.
     */
    private List<InvoiceAction> actionsOf(Reader reader, FinanceInvoice invoice) {
        var actor = reader.actor();
        var status = invoice.status();
        boolean own = reader.ownReceipt(invoice);
        boolean receipt = reader.receipts().containsKey(invoice.id());
        boolean issued = reader.issued().contains(invoice.id());
        boolean handles = actor.mayHandle(invoice);
        Integer accountId = invoice.accountId();
        var allowed = EnumSet.noneOf(InvoiceAction.class);
        if (handles && !own && !receipt && status != InvoiceStatus.PAID && !issued) allowed.add(InvoiceAction.EDIT);
        if (handles && !own && !receipt && status == InvoiceStatus.INBOX && actor.keepsAnyBooks()) {
            allowed.add(InvoiceAction.APPROVE);
        }
        if (status == InvoiceStatus.OPEN
                && !own
                && !invoice.billsDues()
                && accountId != null
                && actor.mayKeep(accountId, invoice.fundId())) {
            allowed.add(InvoiceAction.PAY);
        }
        if (handles && !receipt && status == InvoiceStatus.OPEN) allowed.add(InvoiceAction.CANCEL);
        if (handles && !receipt && !issued && status == InvoiceStatus.CANCELLED) allowed.add(InvoiceAction.REOPEN);
        if (handles && !receipt && !issued && !retainedNow(invoice)) allowed.add(InvoiceAction.DELETE);
        if (issued
                && !actor.partner()
                && status != InvoiceStatus.CANCELLED
                && accountId != null
                && reader.reach().books(accountId, invoice.fundId())) {
            allowed.add(InvoiceAction.SEND);
        }
        return List.copyOf(allowed);
    }

    /**
     * Whether an invoice still has to be kept today: one with a payment until its retention ends, as
     * {@link #delete(FinanceActor, InvoiceView)} refuses it until then.
     */
    private boolean retainedNow(FinanceInvoice invoice) {
        return invoice.paidCents() > 0 && retainedOn(invoice, today(invoice.stationId()));
    }

    /**
     * Puts a file in as an invoice. Without an account it goes into the inbox, for whoever sorts it; on an account it
     * waits in that account's inbox until it is checked, for a keeper of the account's books or of the fund named. The
     * file is read only once the actor may put it in.
     *
     * @param actor     who puts it in
     * @param accountId the account it goes to, or null for the inbox
     * @param fundId    the fund of the account it goes to where the actor keeps that fund only, or null
     * @param file      the file, read when it is taken in
     * @param title     what to call it, or null to call it after its file
     * @param direction which way its money goes
     * @return the invoice with its file
     */
    public InvoiceView upload(
            FinanceActor actor,
            @Nullable Integer accountId,
            @Nullable Integer fundId,
            Supplier<DocumentIntake.Upload> file,
            @Nullable String title,
            InvoiceDirection direction) {
        if (accountId == null) {
            if (!actor.sortsInbox()) throw FinanceRefusal.INVOICE_NOT_YOURS.raise();
        } else {
            actor.requireKept(accountId, fundId);
        }
        int stationId = actor.stationId();
        var upload = file.get();
        String type = intake.take(stationId, StorageCategory.MEMBER_DOCUMENTS, upload, DocumentDoor.STATION.intake());
        Integer memberId = actor.memberId();
        var invoice = Transactions.call(() -> {
            var received = inbox.receive(
                    stationId,
                    new InvoiceArrival(
                            DocumentIntake.titleOf(title, upload),
                            upload.fileName(),
                            type,
                            upload.data(),
                            memberId == null ? Uploader.nobody() : Uploader.member(memberId),
                            direction,
                            accountId,
                            null));
            if (fundId != null) invoices.setFund(received.id(), fundId);
            var stored = invoices.findById(received.id()).orElse(received);
            changes.record(
                    actor.changedBy(),
                    invoiceEntry(stored, ChangeAction.CREATED).fields(null, invoiceFields(stored)));
            return stored;
        });
        return viewFor(actor, invoice.id());
    }

    /**
     * The file of a request, read once it is asked for and refused the way the station refuses a file it does not
     * take.
     *
     * @param stationId the station the file is for
     * @param file      the uploaded file, or null where the request carried none
     * @return the file, read when it is taken in
     */
    public Supplier<DocumentIntake.Upload> requestFile(int stationId, @Nullable UploadedFile file) {
        return () -> intake.read(stationId, file, DocumentDoor.STATION.intake());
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
        var invoice = findReadable(access.actorOf(session), invoiceId)
                .orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise)
                .invoice();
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
        var reader = reader(access.actorOf(session));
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
     * The invoices on one account, for the people of a partner station it is shared with. The receipt of a
     * reimbursement shows only to those keeping the account's books, who handle it there as its bookkeepers here do;
     * they are never the member who filed it. A receipt not approved yet shows to nobody there, since it moves only
     * through its reimbursement and carries the member's name and file. An invoice the station issued shows a reader
     * there only its row, without the file and the recipient, as it does a reader here.
     *
     * @param stationId the station keeping the account
     * @param accountId the account
     * @param books     whether they keep the account's books
     * @return the invoices, the newest first
     */
    public List<InvoiceView> invoicesOn(int stationId, int accountId, boolean books) {
        var receipts = reimbursements.receipts(stationId).keySet();
        var issued = books ? Set.<Integer>of() : invoices.issuedAt(stationId);
        return invoices.findByAccount(stationId, accountId).stream()
                .filter(view -> !receipts.contains(view.invoice().id())
                        || (books && view.invoice().status() != InvoiceStatus.INBOX))
                .map(view -> issued.contains(view.invoice().id()) ? view.withoutFile() : view.withoutIssued())
                .toList();
    }

    /**
     * One invoice on an account, for the people of a partner station it is shared with. A receipt of a
     * reimbursement is there only for those keeping the account's books, and only once it is approved, and an invoice
     * the station issued shows a reader there only its row. It carries what they may do with it.
     *
     * @param actor     the people of the partner station, as viewers unless they keep the account's books
     * @param accountId the account
     * @param invoiceId the invoice
     * @param books     whether they keep the account's books
     * @return the invoice with its file and actions
     */
    public InvoiceView requireOn(FinanceActor actor, int accountId, int invoiceId, boolean books) {
        var reader = readerOf(actor, invoiceId);
        return invoices.findView(actor.stationId(), invoiceId)
                .filter(view -> Integer.valueOf(accountId).equals(view.invoice().accountId()))
                .filter(view -> !reader.receipts().containsKey(view.invoice().id())
                        || (books && view.invoice().status() != InvoiceStatus.INBOX))
                .map(view -> books || !reader.issued().contains(view.invoice().id())
                        ? view.withoutIssued()
                        : view.withoutFile())
                .map(view -> acted(reader, view))
                .orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    /**
     * Changes what is known about an invoice. A paid invoice stays as it is, and so does one the station issued,
     * whose number and file went out as they are.
     *
     * @param actor who handles the invoice
     * @param view  the invoice, already checked by {@link FinanceInvoiceGuards} or known to be on what is shared
     * @param draft what was entered
     * @return the invoice with its file
     */
    public InvoiceView update(FinanceActor actor, InvoiceView view, InvoiceDraft draft) {
        var invoice = view.invoice();
        actor.requireHandles(invoice);
        requireNoReceipt(invoice);
        if (invoice.status() == InvoiceStatus.PAID) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        requireNotIssued(invoice);
        var placed = withFund(draft, fundFor(invoice, draft));
        String name = checked(actor, invoice, placed);
        if (invoice.status() != InvoiceStatus.INBOX && !complete(placed)) {
            throw FinanceRefusal.INVOICE_INCOMPLETE.raise();
        }
        Transactions.run(() -> {
            var current = invoices.lock(invoice.id())
                    .filter(found -> found.status() == invoice.status())
                    .orElseThrow(FinanceRefusal.INVOICE_STATE_LOCKED::raise);
            requirePaymentsKept(current, placed);
            var changed = invoices.update(invoice.id(), invoice.status(), placed, name)
                    .orElseThrow(FinanceRefusal.INVOICE_STATE_LOCKED::raise);
            changes.change(
                    actor.changedBy(),
                    invoiceEntry(changed, ChangeAction.CHANGED),
                    invoiceFields(invoice),
                    invoiceFields(changed));
        });
        if (invoice.status() != InvoiceStatus.INBOX && !Objects.equals(invoice.amountCents(), draft.amountCents())) {
            eventBus.publish(new FinanceInvoiceAmountChanged(actor.stationId(), invoice.id()));
        }
        return viewFor(actor, invoice.id());
    }

    /**
     * Refuses a change to an invoice with a payment that moves what was paid: its account, fund, category and
     * direction stay, and its amount stays above what was paid, since an invoice is settled by paying it, never by
     * lowering its amount.
     */
    private static void requirePaymentsKept(FinanceInvoice invoice, InvoiceDraft draft) {
        if (invoice.paidCents() == 0) return;
        boolean moved = !Objects.equals(invoice.accountId(), draft.accountId())
                || !Objects.equals(invoice.fundId(), draft.fundId())
                || !Objects.equals(invoice.categoryId(), draft.categoryId())
                || invoice.direction() != draft.direction();
        long amount = Objects.requireNonNullElse(draft.amountCents(), 0L);
        if (moved || amount <= invoice.paidCents()) throw FinanceRefusal.CLAIM_HAS_PAYMENTS.raise();
    }

    /**
     * Takes a checked invoice out of the inbox: it waits for payment from now on.
     *
     * @param actor who keeps the books of the invoice's account or fund
     * @param view  the invoice, already checked by {@link FinanceInvoiceGuards} or known to be on what is shared
     * @return the invoice with its file
     */
    public InvoiceView approve(FinanceActor actor, InvoiceView view) {
        var invoice = view.invoice();
        if (invoice.status() != InvoiceStatus.INBOX) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        Integer accountId = invoice.accountId();
        if (accountId == null || invoice.amountCents() == null || invoice.categoryId() == null) {
            throw FinanceRefusal.INVOICE_INCOMPLETE.raise();
        }
        actor.requireKept(accountId, invoice.fundId());
        requireNoReceipt(invoice);
        Transactions.run(() -> {
            if (!invoices.approve(invoice.id())) {
                throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
            }
            changes.record(actor.changedBy(), invoiceEntry(invoice, ChangeAction.APPROVED));
        });
        eventBus.publish(new FinanceInvoiceApproved(actor.stationId(), invoice.id()));
        return viewFor(actor, invoice.id());
    }

    /**
     * Cancels an open invoice, or takes a cancelled one back into the open ones. A cancelled invoice the station
     * issued stays cancelled; a new one is issued instead.
     *
     * @param actor     who keeps the books of the invoice's account or fund
     * @param view      the invoice, already checked by {@link FinanceInvoiceGuards} or known to be on what is shared
     * @param cancelled whether it is cancelled from now on
     * @return the invoice with its file
     */
    public InvoiceView setCancelled(FinanceActor actor, InvoiceView view, boolean cancelled) {
        var invoice = view.invoice();
        var from = cancelled ? InvoiceStatus.OPEN : InvoiceStatus.CANCELLED;
        if (invoice.status() != from) throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
        actor.requireHandles(invoice);
        requireNoReceipt(invoice);
        if (!cancelled) requireNotIssued(invoice);
        Transactions.run(() -> {
            invoices.lock(invoice.id());
            if (!invoices.setStatus(invoice.id(), from, cancelled ? InvoiceStatus.CANCELLED : InvoiceStatus.OPEN)) {
                throw FinanceRefusal.INVOICE_STATE_LOCKED.raise();
            }
            changes.record(
                    actor.changedBy(),
                    invoiceEntry(invoice, cancelled ? ChangeAction.CANCELLED : ChangeAction.REOPENED));
        });
        return viewFor(actor, invoice.id());
    }

    /**
     * Removes an invoice with its file. An invoice with a payment is part of the books and is kept until ten years
     * after the end of the financial year of its last payment; past that it goes with its claim, and its bookings
     * stay. An invoice the station issued keeps its number and is never removed;
     * it is cancelled instead.
     *
     * @param actor who handles the invoice
     * @param view  the invoice, already checked by {@link FinanceInvoiceGuards} or known to be on what is shared
     */
    public void delete(FinanceActor actor, InvoiceView view) {
        var invoice = view.invoice();
        actor.requireHandles(invoice);
        requireNoReceipt(invoice);
        requireNotIssued(invoice);
        if (retainedNow(invoice)) throw FinanceRefusal.INVOICE_RETAINED.raise();
        Transactions.run(() -> {
            documentService.delete(document(invoice));
            changes.record(
                    actor.changedBy(),
                    invoiceEntry(invoice, ChangeAction.DELETED).fields(invoiceFields(invoice), null));
        });
        log.info("Removed invoice {} of station {}", invoice.id(), invoice.stationId());
    }

    private static ChangeEntry invoiceEntry(FinanceInvoice invoice, ChangeAction action) {
        String label = !invoice.invoiceNumber().isBlank() || invoice.memberId() != null
                ? invoice.invoiceNumber()
                : invoice.counterpartyName();
        return ChangeEntry.of(invoice.stationId(), ChangeSubject.INVOICE, invoice.id(), action, label)
                .on(invoice.accountId(), invoice.fundId())
                .about(invoice.memberId());
    }

    private static Map<String, Object> invoiceFields(FinanceInvoice invoice) {
        var fields = new LinkedHashMap<String, Object>();
        fields.put("direction", invoice.direction().name());
        if (invoice.memberId() == null) fields.put("party", invoice.counterpartyName());
        fields.put("invoiceNumber", invoice.invoiceNumber());
        LocalDate invoiceDate = invoice.invoiceDate();
        LocalDate dueDate = invoice.dueDate();
        fields.put("invoiceDate", invoiceDate == null ? null : invoiceDate.toString());
        fields.put("dueDate", dueDate == null ? null : dueDate.toString());
        fields.put("amountCents", invoice.amountCents());
        fields.put("accountId", invoice.accountId());
        fields.put("fundId", invoice.fundId());
        fields.put("categoryId", invoice.categoryId());
        return fields;
    }

    /**
     * Whether an invoice with a payment still has to be kept on a day: until ten years after the end of the
     * financial year of its last payment, as the tax code asks of bookkeeping records.
     *
     * @param invoice the invoice, with a payment
     * @param day     the day asked about
     * @return true while it has to be kept
     */
    boolean retainedOn(FinanceInvoice invoice, LocalDate day) {
        var lastPayment = invoices.lastPaymentOn(invoice.id());
        if (lastPayment.isEmpty()) return false;
        LocalDate paidOn = lastPayment.get();
        var yearEnd = categories.settings(invoice.stationId()).yearOf(paidOn).end();
        return day.isBefore(yearEnd.plusYears(RETENTION_YEARS));
    }

    /**
     * Refuses to change, approve, cancel or remove the receipt of a reimbursement as an invoice: the reimbursement
     * would move on or lose its receipt past whoever sorts and handles it, without the member learning why. Its receipt
     * moves through the reimbursement only.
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

    /**
     * An invoice as the actor sees it once they acted on it: as a member reads it, or whole for the people of a partner
     * station, who reached it through what is shared.
     */
    private InvoiceView viewFor(FinanceActor actor, int invoiceId) {
        if (actor.partner()) {
            var view = requireView(actor.stationId(), invoiceId).withoutIssued();
            return acted(readerOf(actor, invoiceId), view);
        }
        return findReadable(actor, invoiceId).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    private InvoiceView requireView(int stationId, int invoiceId) {
        return invoices.findView(stationId, invoiceId).orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
    }

    private String checked(FinanceActor actor, FinanceInvoice invoice, InvoiceDraft draft) {
        int stationId = actor.stationId();
        var direction = draft.direction();
        if (direction == null) throw FinanceRefusal.INVOICE_DIRECTION_INVALID.raise();
        Integer accountId = draft.accountId();
        if (accountId != null) {
            var account = actor.requireKept(accountId, draft.fundId());
            if (account.archived() && !accountId.equals(invoice.accountId())) {
                throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
            }
        }
        Integer categoryId = draft.categoryId();
        if (categoryId != null) {
            FinanceCategoryService.requireUsable(
                    categories,
                    stationId,
                    categoryId,
                    direction.categoryDirection(),
                    invoice.categoryId(),
                    FinanceRefusal.INVOICE_CATEGORY_DIRECTION);
        }
        Long amount = draft.amountCents();
        if (amount != null && amount <= 0) throw FinanceRefusal.INVOICE_AMOUNT_NOT_POSITIVE.raise();
        if (amount != null) FinanceAmounts.requireWithinLimit(amount);
        Integer rate = draft.vatRatePermille();
        Long vat = draft.vatCents();
        if ((rate != null && (rate < 0 || rate > 1000))
                || (vat != null && (vat < 0 || (amount != null && vat > amount)))) {
            throw FinanceRefusal.INVOICE_VAT_INVALID.raise();
        }
        FinanceDays.requireDayInRange(draft.invoiceDate());
        FinanceDays.requireDayInRange(draft.dueDate());
        if (Objects.requireNonNullElse(draft.invoiceNumber(), "").length() > NUMBER_LIMIT
                || Objects.requireNonNullElse(draft.note(), "").length() > NOTE_LIMIT) {
            throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        }
        return payees.nameOf(stationId, draft.counterpartyId(), draft.memberId(), draft.counterpartyName());
    }

    /**
     * The fund an invoice belongs to once its account is set: the one it names, the one it had where it keeps its
     * account and names none, else the account's first fund.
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

    /**
     * What the people of a partner station know of one invoice for its actions: whether it is a receipt and whose,
     * and whether the station issued it, read for that invoice alone rather than for the whole station. It answers
     * nothing about what else they read.
     */
    private Reader readerOf(FinanceActor actor, int invoiceId) {
        var receipts = new HashMap<Integer, ReimbursementReceipt>();
        reimbursements
                .findByInvoice(invoiceId)
                .ifPresent(found -> receipts.put(
                        invoiceId, new ReimbursementReceipt(found.memberId(), found.accountId(), found.fundId())));
        Set<Integer> issued = invoices.issued(invoiceId) ? Set.of(invoiceId) : Set.of();
        return new Reader(actor, actor.reach(), receipts, null, issued);
    }

    /** What one member reads of a station's invoices. */
    private Reader reader(FinanceActor actor) {
        var receipts = reimbursements.receipts(actor.stationId());
        var keepers = receipts.isEmpty() ? null : handlers.keepers(actor.stationId());
        return new Reader(actor, actor.reach(), receipts, keepers, invoices.issuedAt(actor.stationId()));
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
     * What a caller reads of the invoices. A receipt of a reimbursement shows only to those who sort or handle it, so
     * a plain viewer of its account learns of it once it is booked, like any booking: to whoever sorts reimbursements
     * while it is not approved, and to whoever handles it on its account and fund, even without reading the account,
     * as a sorter taking over an account nobody else keeps the books of. The reader's own receipt is marked, so its
     * page leaves approving and paying it to somebody else. An invoice the station issued shows a reader who does not
     * keep the books of its account only its row, without the file and what it shows of the recipient.
     */
    private record Reader(
            FinanceActor actor,
            FinanceReach reach,
            Map<Integer, ReimbursementReceipt> receipts,
            ReimbursementHandlers.@Nullable Keepers keepers,
            Set<Integer> issued) {
        boolean reads(FinanceInvoice invoice) {
            Integer accountId = invoice.accountId();
            var receipt = receipts.get(invoice.id());
            if (receipt != null) {
                if (actor.sortsInbox() && invoice.status() == InvoiceStatus.INBOX) return true;
                return keepers != null
                        && keepers.handles(actor, receipt.accountId(), receipt.fundId(), receipt.memberId());
            }
            return accountId == null ? actor.sortsInbox() : reach.reads(accountId, invoice.fundId());
        }

        boolean unapprovedReceipt(FinanceInvoice invoice) {
            return invoice.status() == InvoiceStatus.INBOX && receipts.containsKey(invoice.id());
        }

        boolean ownReceipt(FinanceInvoice invoice) {
            Integer memberId = actor.memberId();
            var receipt = receipts.get(invoice.id());
            return memberId != null && receipt != null && memberId.equals(receipt.memberId());
        }

        InvoiceView marked(InvoiceView view) {
            var invoice = view.invoice();
            var own = view.withOwnReceipt(ownReceipt(invoice));
            return issued.contains(invoice.id()) && !keepsBooksOf(invoice) ? own.withoutFile() : own;
        }

        private boolean keepsBooksOf(FinanceInvoice invoice) {
            Integer accountId = invoice.accountId();
            return accountId != null && reach.books(accountId, invoice.fundId());
        }
    }
}
