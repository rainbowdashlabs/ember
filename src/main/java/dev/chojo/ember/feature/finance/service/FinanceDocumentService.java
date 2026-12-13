/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.account.repository.AccountRepository;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.repository.DocumentRepository;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.DuesStatus;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceDays;
import dev.chojo.ember.feature.finance.entity.FinanceDocument;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentMail;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentRecipient;
import dev.chojo.ember.feature.finance.entity.FinanceDuesEntry;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.FinanceParty;
import dev.chojo.ember.feature.finance.entity.FinanceReach;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceIssueExtras;
import dev.chojo.ember.feature.finance.entity.InvoicePositionDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReceiptKind;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceFeatureLinkRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.generator.entity.DocumentTemplate;
import dev.chojo.ember.feature.generator.entity.ExemptionStatement;
import dev.chojo.ember.feature.generator.entity.FinanceFacts;
import dev.chojo.ember.feature.generator.entity.GenerationContext;
import dev.chojo.ember.feature.generator.entity.MissingValue;
import dev.chojo.ember.feature.generator.entity.PlaceholderContributor;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentGeneratorService;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.mail.entity.MailAttachment;
import dev.chojo.ember.feature.mail.service.EmailService;
import dev.chojo.ember.feature.mail.service.MailTemplateRenderer;
import dev.chojo.ember.feature.members.repository.StationMemberRepository;
import dev.chojo.ember.feature.members.service.GuardianPolicy;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.owner.Owner;
import dev.chojo.ember.util.MailAddress;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Invoices and donation receipts a holder issues, drawn from the station's finance templates.
 *
 * <p>Each document takes the next number of its holder's series in the year it is issued: invoices count on
 * their own ({@code RE-2026-0012}), both kinds of donation receipt together ({@code SP-2026-0007}). A number is
 * handed out in the same transaction that files the document, so a document that cannot be drawn takes none,
 * and a number once filed is never handed out again. The PDF is filed as a document of kind invoice and kept;
 * it is not sealed.
 *
 * <p>An invoice is also an outgoing invoice on the account it is paid into, open until a booking settles it; one
 * issued for dues is settled by paying the dues. A donation receipt confirms income bookings in a category of
 * donations of a holder that may issue receipts, and a confirmed booking stays as it is. A collective receipt
 * confirms every donation of one donor in a calendar year that no receipt confirms yet.
 *
 * <p>Documents are for bookkeepers only: whoever keeps the books of every account a document concerns issues,
 * reads and mails it. A viewer of such an account sees an issued invoice as a row among the invoices, without its
 * file. Mail goes out through the station's own outgoing mail with the PDF attached, and every mailing is logged.
 *
 * <p>Issuing takes the lock on the bookings of every account concerned, the same lock changing or removing a
 * booking and paying dues take first, and checks what it confirms or bills again under that lock. A donation is
 * confirmed by one receipt only, which the database holds to as well.
 */
@Singleton
public class FinanceDocumentService {
    private static final Logger log = LoggerFactory.getLogger(FinanceDocumentService.class);
    private static final int PURPOSE_LIMIT = 200;
    private static final int ADDRESS_LIMIT = 500;
    private static final int NAME_LIMIT = 200;
    private static final int EMAIL_LIMIT = MailAddress.LIMIT;
    private static final String PDF = "application/pdf";

    private final FinanceDocumentRepository documents;
    private final FinanceAccessService access;
    private final FinanceAccountRepository accounts;
    private final FinanceBookingRepository bookings;
    private final FinanceHolderRepository holders;
    private final FinanceCategoryRepository categories;
    private final FinanceInvoiceRepository invoices;
    private final FinanceDuesRepository dues;
    private final FinanceAddressBookRepository book;
    private final PayeeNames payees;
    private final StationMemberRepository members;
    private final AccountRepository people;
    private final DocumentTemplateService templates;
    private final DocumentGeneratorService generator;
    private final DocumentService files;
    private final DocumentRepository fileRecords;
    private final EmailService mail;
    private final MailTemplateRenderer mailTexts;
    private final StationRepository stations;
    private final FinanceClaimService claims;
    private final GuardianPolicy guardians;
    private final FinanceInvoiceFeatureLinkRepository featureLinks;

    @Inject
    public FinanceDocumentService(
            FinanceDocumentRepository documents,
            FinanceAccessService access,
            FinanceAccountRepository accounts,
            FinanceBookingRepository bookings,
            FinanceHolderRepository holders,
            FinanceCategoryRepository categories,
            FinanceInvoiceRepository invoices,
            FinanceDuesRepository dues,
            FinanceAddressBookRepository book,
            PayeeNames payees,
            StationMemberRepository members,
            AccountRepository people,
            DocumentTemplateService templates,
            DocumentGeneratorService generator,
            DocumentService files,
            DocumentRepository fileRecords,
            EmailService mail,
            MailTemplateRenderer mailTexts,
            StationRepository stations,
            FinanceClaimService claims,
            GuardianPolicy guardians,
            FinanceInvoiceFeatureLinkRepository featureLinks) {
        this.documents = documents;
        this.access = access;
        this.accounts = accounts;
        this.bookings = bookings;
        this.holders = holders;
        this.categories = categories;
        this.invoices = invoices;
        this.dues = dues;
        this.book = book;
        this.payees = payees;
        this.members = members;
        this.people = people;
        this.templates = templates;
        this.generator = generator;
        this.files = files;
        this.fileRecords = fileRecords;
        this.mail = mail;
        this.mailTexts = mailTexts;
        this.stations = stations;
        this.claims = claims;
        this.guardians = guardians;
        this.featureLinks = featureLinks;
    }

    /**
     * The guardians of a member, whom a donation receipt for the member's donations can name as donor: a guardian
     * usually pays the dues of a child.
     *
     * @param session  the caller, who keeps the books of an account
     * @param memberId the member who donated
     * @return their guardians still at the station, in the order the member lists them
     */
    public List<FinanceReceiptDonor> receiptGuardians(StationSession session, int memberId) {
        access.requireKeepsBooks(session);
        requireRecipient(session, memberId);
        return members.findManagers(memberId).stream()
                .map(guardian -> new FinanceReceiptDonor(
                        guardian.id(), payees.nameOf(session.stationId(), null, guardian.id(), null)))
                .toList();
    }

    /** Refuses a member of another station as the one a receipt is addressed to. */
    private int requireRecipient(StationSession session, int memberId) {
        return members.findById(memberId)
                .filter(member -> member.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.FINANCE_RECIPIENT_MISSING::raise)
                .id();
    }

    /**
     * The guardian a receipt for a member's donations shows as donor, refused unless they look after that member.
     */
    private int guardianOf(@Nullable Integer memberId, int guardianId) {
        boolean looksAfter = memberId != null
                && members.findManagers(memberId).stream().anyMatch(guardian -> guardian.id() == guardianId);
        if (!looksAfter) throw FinanceRefusal.RECEIPT_DONOR_NOT_GUARDIAN.raise();
        return guardianId;
    }

    /**
     * The holders a collective receipt can be issued for: those that may issue donation receipts and have an
     * account the caller keeps the books of. A holder whose notice is older than its kind allows today is marked, so
     * it is shown but not offered.
     *
     * @param session the caller
     * @return the holders by name
     */
    public List<FinanceReceiptHolder> receiptHolders(StationSession session) {
        var today = today(session);
        var holderIds = bookkeptHolders(session, false);
        return holders.findByStation(session.stationId()).stream()
                .filter(holder -> holderIds.contains(holder.id()))
                .filter(FinanceHolder::mayIssueDonationReceipts)
                .map(holder -> new FinanceReceiptHolder(holder.id(), holder.name(), !holder.exemptionCurrentOn(today)))
                .sorted(Comparator.comparing(FinanceReceiptHolder::name))
                .toList();
    }

    /**
     * The holders an invoice can be issued for: those of the accounts and funds the caller keeps the books of, each
     * with whether it is liable to VAT, which decides whether its positions may carry VAT, and whether its VAT note is
     * entered, which a holder not liable needs to issue invoices.
     *
     * @param session the caller
     * @return the holders by name
     */
    public List<FinanceInvoiceHolder> invoiceHolders(StationSession session) {
        var holderIds = bookkeptHolders(session, true);
        return holders.findByStation(session.stationId()).stream()
                .filter(holder -> holderIds.contains(holder.id()))
                .map(holder -> new FinanceInvoiceHolder(
                        holder.id(),
                        holder.name(),
                        holder.vatLiable(),
                        !Texts.strip(holder.vatNote()).isEmpty()))
                .sorted(Comparator.comparing(FinanceInvoiceHolder::name))
                .toList();
    }

    /**
     * The holders of the accounts the caller keeps the books of as a whole, and with funds also of the funds they keep
     * the books of: invoices are issued within a fund, donation receipts by whoever keeps a whole account's books.
     */
    private Set<Integer> bookkeptHolders(StationSession session, boolean withFunds) {
        var holderIds = new HashSet<Integer>();
        var readable = access.readable(session);
        readable.stream()
                .filter(account -> account.access().books())
                .forEach(account -> holderIds.addAll(access.holdersOf(account.account())));
        if (!withFunds) return holderIds;
        access.readableFunds(session, readable).stream()
                .filter(fund -> fund.access().books())
                .forEach(fund -> holderIds.add(fund.fund().holderId()));
        return holderIds;
    }

    /**
     * The donation receipts the caller reads: those of whose accounts or funds they keep all the books, each with the
     * bookings it confirms. Issued invoices are listed with the invoices instead.
     *
     * @param session the caller
     * @return the receipts, the newest first
     */
    public List<FinanceDocument> documents(StationSession session) {
        var reach = access.reachOf(session);
        var places = documents.placesByDocument(session.stationId());
        var receipts = documents.findByStation(session.stationId()).stream()
                .filter(document -> document.kind() != FinanceDocumentKind.INVOICE)
                .filter(document -> keepsAll(reach, places.getOrDefault(document.id(), Set.of())))
                .toList();
        var confirmed =
                documents.bookingsOf(receipts.stream().map(FinanceDocument::id).toList());
        return receipts.stream()
                .map(document -> document.withBookings(confirmed.getOrDefault(document.id(), List.of())))
                .toList();
    }

    /**
     * The documents addressed to a member or an address book entry of whose accounts and funds the reader keeps all
     * the books, invoices and donation receipts alike.
     *
     * @param reach     what the reader reaches
     * @param stationId the reader's station
     * @param party     the member or the address book entry
     * @return the documents, the newest first
     */
    public List<FinanceDocument> documentsOf(FinanceReach reach, int stationId, FinanceParty party) {
        var addressed = documents.findByParty(stationId, party);
        if (addressed.isEmpty()) return addressed;
        var places = documents.placesByDocument(
                addressed.stream().map(FinanceDocument::id).toList());
        return addressed.stream()
                .filter(document -> keepsAll(reach, places.getOrDefault(document.id(), Set.of())))
                .toList();
    }

    /**
     * The documents issued on one account and on no other, for those keeping its books at a partner station it is
     * shared with. A document also concerning another account stays out, since they keep the books of the shared
     * account only.
     *
     * @param account the shared account
     * @return the documents, the newest first
     */
    public List<FinanceDocument> documentsOn(FinanceAccount account) {
        return documents.findOnlyOn(account.stationId(), account.id());
    }

    /**
     * One document issued on one account and on no other.
     *
     * @param account    the shared account
     * @param documentId the document
     * @return the document
     */
    public FinanceDocument requireOn(FinanceAccount account, int documentId) {
        var document = documents
                .findById(account.stationId(), documentId)
                .orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
        if (!onlyOn(accountsOf(document), account.id())) throw FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE.raise();
        return document;
    }

    private static boolean onlyOn(Set<Integer> concerned, int accountId) {
        return concerned.equals(Set.of(accountId));
    }

    /**
     * Whether the caller keeps the books of every account or fund a document concerns.
     *
     * @param session  the caller
     * @param document the document
     * @return true when they keep all of those books
     */
    public boolean keepsBooksOf(StationSession session, FinanceDocument document) {
        return keepsAll(access.reachOf(session), documents.placesOf(document.id()));
    }

    /**
     * Whether a reader keeping the books of some accounts keeps those of every account a document concerns. The
     * people of a partner station keep the books of the shared account only.
     *
     * @param bookkept the accounts whose books the reader keeps
     * @param document the document
     * @return true when they keep all of those books
     */
    public boolean keepsBooksOf(Set<Integer> bookkept, FinanceDocument document) {
        return keepsAll(bookkept, accountsOf(document));
    }

    /**
     * The accounts whose books a member keeps.
     *
     * @param session the member
     * @return the ids of the accounts
     */
    public Set<Integer> bookkeptBy(StationSession session) {
        return bookkeptAccountIds(session);
    }

    /**
     * The PDF of a document.
     *
     * @param document the document, already checked by {@link FinanceDocumentGuards}
     * @return the bytes
     */
    public byte[] file(FinanceDocument document) {
        var stored = fileRecords
                .findById(document.documentId())
                .orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
        return files.read(stored).orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
    }

    /**
     * When a document was mailed and to whom.
     *
     * @param document the document, already checked by {@link FinanceDocumentGuards}
     * @return the mails, the latest first
     */
    public List<FinanceDocumentMail> mails(FinanceDocument document) {
        return documents.mailsOf(document.id());
    }

    /**
     * Issues an invoice: draws it, files it, and records it as an open outgoing invoice on the account it is
     * paid into.
     *
     * @param session the caller, who keeps the books of the account
     * @param request what the invoice states
     * @return the document
     */
    public FinanceDocument issueInvoice(StationSession session, FinanceInvoiceIssue request) {
        return issueInvoice(session, request, InvoiceIssueExtras.NONE);
    }

    /**
     * Issues an invoice for another feature, such as the rental of gear, as {@link #issueInvoice(StationSession,
     * FinanceInvoiceIssue)} does: the caller still has to keep the books of the account or fund. The feature's own
     * values print on the template where the invoice leaves a key without one, and its mark goes on the invoice in
     * the same transaction, so the list of outgoing invoices links it to the feature's page.
     *
     * @param session the caller, who keeps the books of the account or fund
     * @param request what the invoice states
     * @param extras  what the issuing feature adds
     * @return the document; its {@link FinanceDocument#invoiceId()} is the invoice
     */
    public FinanceDocument issueInvoice(
            StationSession session, FinanceInvoiceIssue request, InvoiceIssueExtras extras) {
        var readable = access.requireBookkeeperOfFund(session, request.accountId(), request.fundId());
        return issueOn(session, readable.account(), request, extras);
    }

    /**
     * Issues an invoice for another feature on an account and fund the feature vouches for, such as the rental's
     * invoicing setting a bookkeeper of that fund chose, so the caller need not keep its books. Everything else is
     * checked as {@link #issueInvoice(StationSession, FinanceInvoiceIssue, InvoiceIssueExtras)} checks it, and the
     * caller is recorded as the one who issued it.
     *
     * @param session the caller, whom the feature lets issue its invoices
     * @param request what the invoice states, on the account and fund the feature vouches for
     * @param extras  what the issuing feature adds
     * @return the document; its {@link FinanceDocument#invoiceId()} is the invoice
     */
    public FinanceDocument issueVouchedInvoice(
            StationSession session, FinanceInvoiceIssue request, InvoiceIssueExtras extras) {
        var account = access.requireAccountHere(session, request.accountId());
        Integer fundId = request.fundId();
        if (fundId != null) access.requireFundOf(account.id(), fundId);
        return issueOn(session, account, request, extras);
    }

    private FinanceDocument issueOn(
            StationSession session, FinanceAccount account, FinanceInvoiceIssue request, InvoiceIssueExtras extras) {
        if (account.archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        int categoryId = incomeCategory(session.stationId(), request.categoryId());
        var positions = FinanceInvoicePositions.checked(request.positions());
        var template = requireTemplate(session, FinanceDocumentKind.INVOICE);
        var recipient = recipientOf(session.stationId(), request.recipient());
        var issuedOn = issuedOn(session, request.issuedOn());
        Integer fundId = access.fundOf(account.id(), request.fundId());
        int id = Transactions.call(() -> fileInvoice(
                session,
                template,
                account,
                fundId,
                categoryId,
                recipient,
                positions,
                checkedText(request.purpose(), PURPOSE_LIMIT),
                issuedOn,
                request.dueDate(),
                null,
                extras));
        return reread(session, id);
    }

    /**
     * Issues an invoice for dues, for what is still owed, addressed to the member. Paying the dues in full
     * settles it. Dues collected on a partner's account take no invoice here, since its holder is the partner's.
     *
     * @param session the caller, who keeps the books of the plan's account
     * @param entry   the dues, already checked by {@link FinanceDuesGuards}
     * @param request how it is issued
     * @return the document
     */
    public FinanceDocument issueDuesInvoice(
            StationSession session, FinanceDuesEntry entry, FinanceDuesInvoiceIssue request) {
        Integer accountId = entry.accountId();
        if (accountId == null) throw FinanceRefusal.DUES_INVOICE_PARTNER.raise();
        var account = access.requireBookkeeperOfFund(session, accountId, entry.fundId())
                .account();
        requireBillable(entry);
        var plan = dues.findPlan(session.stationId(), entry.planId())
                .orElseThrow(FinanceRefusal.DUES_PLAN_NOT_HERE::raise);
        var template = requireTemplate(session, FinanceDocumentKind.INVOICE);
        Integer memberId = entry.memberId();
        var recipient = recipientOf(
                session.stationId(),
                new FinanceDocumentRecipient(
                        memberId,
                        null,
                        memberId == null ? entry.memberName() : null,
                        request.address(),
                        request.email()));
        var issuedOn = issuedOn(session, request.issuedOn());
        LocalDate dueDate = request.dueDate() != null ? request.dueDate() : laterOf(plan.dueOn(), issuedOn);
        int id = Transactions.call(() -> {
            bookings.lockAccount(accountId);
            dues.lockEntry(entry.id());
            Integer planFund = plan.fundId();
            Integer planCategory = plan.categoryId();
            if (planCategory == null) throw FinanceRefusal.DUES_INVOICE_PARTNER.raise();
            var current = dues.findEntry(session.stationId(), entry.id())
                    .orElseThrow(FinanceRefusal.DUES_ENTRY_NOT_HERE::raise);
            requireBillable(current);
            int filed = fileInvoice(
                    session,
                    template,
                    account,
                    planFund != null ? planFund : access.fundOf(account.id(), null),
                    planCategory,
                    recipient,
                    FinanceInvoicePositions.single(current.planName(), current.leftCents()),
                    FinanceDuesService.purposeOf(current),
                    issuedOn,
                    dueDate,
                    claims.ofDuesEntry(current.id()).id(),
                    InvoiceIssueExtras.NONE);
            return filed;
        });
        return reread(session, id);
    }

    /** Refuses dues that are not open or already have an invoice. */
    private static void requireBillable(FinanceDuesEntry entry) {
        if (entry.status() != DuesStatus.OPEN) throw FinanceRefusal.DUES_NOT_OPEN.raise();
        if (entry.documentId() != null) throw FinanceRefusal.DUES_INVOICE_EXISTS.raise();
    }

    /**
     * Issues a donation receipt for one donation: an income booking in a category of donations, which no
     * receipt confirms yet, of a holder that may issue receipts.
     *
     * @param session the caller, who keeps the books of the booking's account
     * @param booking the donation, already checked by {@link FinanceBookingGuards}
     * @param request how it is issued
     * @return the document
     */
    public FinanceDocument issueDonationReceipt(
            StationSession session, FinanceBooking booking, FinanceReceiptIssue request) {
        var account = access.requireBookkeeper(session, booking.accountId());
        requireDonation(booking);
        var issuedOn = issuedOn(session, null);
        requireDonatedBy(List.of(booking), issuedOn);
        var holder = receiptHolder(access.holderOf(account, booking.fundId()), issuedOn);
        if (documents.confirms(booking.id())) throw FinanceRefusal.DONATION_ALREADY_CONFIRMED.raise();
        var template = requireTemplate(session, FinanceDocumentKind.DONATION_RECEIPT);
        var recipient = recipientOf(
                session.stationId(),
                request.guardianId() == null
                        ? new FinanceDocumentRecipient(
                                booking.memberId(),
                                booking.counterpartyId(),
                                booking.memberId() == null && booking.counterpartyId() == null
                                        ? booking.counterpartyName()
                                        : null,
                                request.address(),
                                request.email())
                        : new FinanceDocumentRecipient(
                                guardianOf(booking.memberId(), Objects.requireNonNull(request.guardianId())),
                                null,
                                null,
                                request.address(),
                                request.email()));
        int id = Transactions.call(() -> {
            bookings.lockAccount(booking.accountId());
            var current = bookings.findById(booking.id()).orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
            requireDonation(current);
            if (documents.confirms(current.id())) throw FinanceRefusal.DONATION_ALREADY_CONFIRMED.raise();
            requireDonatedBy(List.of(current), issuedOn);
            return fileReceipt(
                    session,
                    template,
                    holder,
                    FinanceDocumentKind.DONATION_RECEIPT,
                    recipient,
                    List.of(current),
                    current.purpose(),
                    issuedOn,
                    null);
        });
        return reread(session, id);
    }

    /**
     * Issues a collective donation receipt: every donation of one donor to a holder in a calendar year that no
     * receipt confirms yet, on any account of the holder. A caller who does not keep the books of every account
     * those donations are on gets the same refusal as when there is nothing to confirm, so nobody learns from it
     * who donated.
     *
     * @param session the caller, who keeps the books of every account the donations are on
     * @param request the holder, the donor, the year and how it is issued
     * @return the document
     */
    public FinanceDocument issueCollectiveReceipt(StationSession session, FinanceCollectiveReceiptIssue request) {
        access.requireKeepsBooks(session);
        var holder = holders.findById(request.holderId())
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        var issuedOn = issuedOn(session, null);
        receiptHolder(holder.id(), issuedOn);
        FinanceDays.requireInRange(request.year());
        if ((request.memberId() == null) == (request.counterpartyId() == null)) {
            throw FinanceRefusal.FINANCE_RECIPIENT_MISSING.raise();
        }
        var template = requireTemplate(session, FinanceDocumentKind.COLLECTIVE_RECEIPT);
        Integer guardian = request.guardianId();
        var recipient = recipientOf(
                session.stationId(),
                new FinanceDocumentRecipient(
                        guardian == null
                                ? request.memberId()
                                : Integer.valueOf(guardianOf(request.memberId(), guardian)),
                        guardian == null ? request.counterpartyId() : null,
                        null,
                        request.address(),
                        request.email()));
        var kept = bookkeptAccountIds(session);
        return fileCollective(
                session,
                template,
                holder,
                recipient,
                request.year(),
                issuedOn,
                () -> documents.unconfirmedDonations(
                        holder.id(), request.memberId(), request.counterpartyId(), request.year()),
                donations -> donations.stream().map(FinanceBooking::accountId).allMatch(kept::contains));
    }

    /**
     * Issues the collective donation receipt a member draws for themselves: every donation of the caller and of every
     * child in their care who has not left, to the holder in a calendar year, that no receipt confirms yet, on one
     * receipt with the caller as donor, issued today on the station's collective receipt template. The attachment
     * shows a child's name on the lines given for them. Nobody needs to keep the books of the accounts the donations
     * are on; the receipt is filed and numbered like any other.
     *
     * @param session the caller, who is the donor
     * @param request the holder, the template, the year and the address printed
     * @return the document
     */
    public FinanceDocument issueOwnCollectiveReceipt(StationSession session, OwnCollectiveReceipt request) {
        int me = session.member().id();
        var givers = guardians.householdOf(me);
        var issuedOn = issuedOn(session, null);
        var holder = requireReceiptHolder(session, request.holderId(), issuedOn);
        FinanceDays.requireInRange(request.year());
        var template = requireTemplate(session, FinanceDocumentKind.COLLECTIVE_RECEIPT);
        var recipient =
                recipientOf(session.stationId(), new FinanceDocumentRecipient(me, null, null, request.address(), null));
        return fileCollective(
                session,
                template,
                holder,
                recipient,
                request.year(),
                issuedOn,
                () -> documents.unconfirmedDonationsOf(holder.id(), givers, request.year()),
                donations -> true);
    }

    /**
     * The station's collective receipt template in use, which every holder's collective receipts are drawn from,
     * a member's own included.
     *
     * @param stationId the station
     * @return the template, empty where the station uses none
     */
    public Optional<DocumentTemplate> collectiveTemplate(int stationId) {
        return templates.financeTemplate(new Owner.Station(stationId), TemplateFinanceKind.COLLECTIVE_RECEIPT);
    }

    /**
     * The values a receipt template uses that the holder or the station leave empty, which would refuse the
     * receipt as incomplete, checked the same way issuing checks them, with every value of the donor and the
     * donations given.
     *
     * @param session  the caller
     * @param holder   the holder issuing the receipt
     * @param template its receipt template
     * @return the labels of the missing values, empty when nothing is missing
     */
    public List<String> missingForReceipt(StationSession session, FinanceHolder holder, DocumentTemplate template) {
        var today = issuedOn(session, null);
        var facts = new FinanceFacts(
                FinanceDocumentKind.COLLECTIVE_RECEIPT.reference(today.getYear(), 1),
                today,
                null,
                1,
                "",
                "-",
                "-",
                today.getYear(),
                List.of(new FinanceFacts.Donation(today, 1, false)),
                issuerOf(holder),
                null,
                null,
                null);
        var context = GenerationContext.forFinance(session.member().id(), template.issuer(), facts);
        return generator.prepareFinance(template, session.stationId(), context).missing().stream()
                .map(MissingValue::label)
                .toList();
    }

    /**
     * Files a collective receipt for the donations no receipt confirms yet, read under the lock on the holder's
     * accounts. No donations, or donations the caller may not confirm, are refused alike, so nobody learns from it
     * who donated.
     */
    private FinanceDocument fileCollective(
            StationSession session,
            DocumentTemplate template,
            FinanceHolder holder,
            Recipient recipient,
            int year,
            LocalDate issuedOn,
            Supplier<List<FinanceBooking>> unconfirmed,
            Predicate<List<FinanceBooking>> confirmable) {
        int id = Transactions.call(() -> {
            accounts.findByStation(session.stationId()).stream()
                    .filter(account -> access.holdersOf(account).contains(holder.id()))
                    .map(FinanceAccount::id)
                    .sorted()
                    .forEach(bookings::lockAccount);
            var donations = unconfirmed.get();
            if (donations.isEmpty() || !confirmable.test(donations)) {
                throw FinanceRefusal.NO_DONATIONS_TO_CONFIRM.raise();
            }
            requireDonatedBy(donations, issuedOn);
            return fileReceipt(
                    session,
                    template,
                    holder,
                    FinanceDocumentKind.COLLECTIVE_RECEIPT,
                    recipient,
                    donations,
                    "",
                    issuedOn,
                    year);
        });
        return reread(session, id);
    }

    /**
     * Mails a document with its PDF attached through the station's outgoing mail, and logs it. A cancelled invoice
     * is not mailed any more.
     *
     * @param session  the caller, who keeps the books of every account the document concerns
     * @param document the document, already checked by {@link FinanceDocumentGuards}
     * @param to       the address to send to, the recipient's known one when left out
     * @return the document with its latest mail
     */
    public FinanceDocument send(StationSession session, FinanceDocument document, @Nullable String to) {
        if (!keepsBooksOf(session, document)) throw FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE.raise();
        return sendOut(session, document, to);
    }

    /**
     * Mails a document of another feature that the feature vouches for, such as the invoice of a loan its lending
     * managers send, so the caller need not keep the books of its account. Everything else is checked as {@link
     * #send(StationSession, FinanceDocument, String)} checks it.
     *
     * @param session  the caller, whom the feature lets send its documents
     * @param document the document, of the caller's station
     * @param to       where it goes, or null for the recipient's address
     * @return the document after sending
     */
    public FinanceDocument sendVouched(StationSession session, FinanceDocument document, @Nullable String to) {
        if (document.stationId() != session.stationId()) throw FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE.raise();
        return sendOut(session, document, to);
    }

    private FinanceDocument sendOut(StationSession session, FinanceDocument document, @Nullable String to) {
        if (document.invoiceStatus() == InvoiceStatus.CANCELLED)
            throw FinanceRefusal.INVOICE_CANCELLED_NOT_SENT.raise();
        String address = to == null || to.isBlank() ? document.recipientEmail() : to.strip();
        if (!MailAddress.isValid(address)) throw FinanceRefusal.FINANCE_MAIL_ADDRESS_MISSING.raise();
        if (!mail.canStationSend(session.stationId())) throw FinanceRefusal.STATION_SENDS_NO_MAIL.raise();
        var holder = holders.findById(document.holderId()).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        String locale =
                StationFormat.languageOf(stations.findById(session.stationId()).orElse(null));
        String kindLabel = Objects.requireNonNullElse(
                mailTexts.body("financeKind." + document.kind().name(), locale),
                document.kind().name());
        var attachment = new MailAttachment(fileNameOf(document), MailAttachment.PDF, file(document));
        Transactions.run(() -> {
            mail.sendFinanceDocument(
                    session.stationId(),
                    address,
                    document.recipientName(),
                    holder.name(),
                    kindLabel,
                    document.reference(),
                    attachment,
                    locale);
            documents.addMail(document.id(), address, session.member().id());
        });
        log.info("Mailed finance document {} of station {}", document.id(), session.stationId());
        return reread(session, document.id());
    }

    private int fileInvoice(
            StationSession session,
            DocumentTemplate template,
            FinanceAccount account,
            @Nullable Integer fundId,
            int categoryId,
            Recipient recipient,
            FinanceInvoicePositions.Checked positions,
            String purpose,
            LocalDate issuedOn,
            @Nullable LocalDate dueDate,
            @Nullable Integer billsClaim,
            InvoiceIssueExtras extras) {
        var totals = positions.totals();
        long amount = totals.grossCents();
        var holder =
                holders.findById(access.holderOf(account, fundId)).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        requireVatFits(holder, positions);
        var kind = FinanceDocumentKind.INVOICE;
        int year = issuedOn.getYear();
        int number = documents.nextNumber(holder.id(), kind.series(), year);
        String reference = kind.reference(year, number);
        String iban = account.iban();
        var facts = new FinanceFacts(
                reference,
                issuedOn,
                dueDate,
                amount,
                purpose,
                recipient.name(),
                recipient.address(),
                null,
                List.of(),
                issuerOf(holder),
                iban == null ? null : new Iban(iban).grouped(),
                account.bankName(),
                positions.facts());
        var stored = draw(session, template, facts, extras.placeholders());
        int me = session.member().id();
        var draft = new InvoiceDraft(
                InvoiceDirection.OUTGOING,
                account.id(),
                categoryId,
                recipient.counterpartyId(),
                recipient.memberId(),
                recipient.name(),
                reference,
                issuedOn,
                dueDate,
                amount,
                totals.vatCents() > 0 ? totals.singleRatePermille() : null,
                totals.vatCents() > 0 ? totals.vatCents() : null,
                purpose,
                fundId);
        FinanceInvoice invoice;
        if (billsClaim != null) {
            invoice = invoices.createBilling(session.stationId(), stored, billsClaim, me);
            invoices.describe(invoice.id(), draft);
        } else {
            invoice = invoices.create(
                    session.stationId(), stored, InvoiceDirection.OUTGOING, me, account.id(), categoryId);
            invoices.update(invoice.id(), InvoiceStatus.INBOX, draft, recipient.name())
                    .orElseThrow(FinanceRefusal.INVOICE_NOT_HERE::raise);
            if (!invoices.approve(invoice.id())) throw FinanceRefusal.INVOICE_NOT_HERE.raise();
        }
        int id = documents.create(issued(
                session,
                holder,
                kind,
                year,
                number,
                reference,
                stored,
                invoice.id(),
                recipient,
                amount,
                issuedOn,
                purpose,
                template));
        documents.addPositions(id, positions.positions());
        var link = extras.link();
        if (link != null) featureLinks.add(invoice.id(), link);
        log.info("Issued invoice {} as finance document {}", reference, id);
        return id;
    }

    /**
     * Refuses VAT on an invoice of a holder not liable to it, since stating VAT the holder does not owe makes it owed
     * (§ 14c UStG), and refuses such an invoice while the holder's VAT note, which it prints instead, is not entered.
     */
    private static void requireVatFits(FinanceHolder holder, FinanceInvoicePositions.Checked positions) {
        if (holder.vatLiable()) return;
        if (positions.positions().stream().anyMatch(position -> position.vatRate() > 0)) {
            throw FinanceRefusal.INVOICE_VAT_NOT_LIABLE.raise();
        }
        String note = holder.vatNote();
        if (note == null || note.isBlank()) throw FinanceRefusal.INVOICE_VAT_NOTE_MISSING.raise();
    }

    private int fileReceipt(
            StationSession session,
            DocumentTemplate template,
            FinanceHolder holder,
            FinanceDocumentKind kind,
            Recipient recipient,
            List<FinanceBooking> donations,
            String purpose,
            LocalDate issuedOn,
            @Nullable Integer year) {
        int issuedYear = issuedOn.getYear();
        int number = documents.nextNumber(holder.id(), kind.series(), issuedYear);
        String reference = kind.reference(issuedYear, number);
        long amount = donations.stream().mapToLong(FinanceBooking::amountCents).sum();
        var membershipFeeCategories = categories.findByStation(session.stationId()).stream()
                .filter(category -> category.receiptKind() == ReceiptKind.MEMBERSHIP_FEE)
                .map(FinanceCategory::id)
                .collect(Collectors.toSet());
        var facts = new FinanceFacts(
                reference,
                issuedOn,
                null,
                amount,
                purpose,
                recipient.name(),
                recipient.address(),
                year,
                donations.stream()
                        .map(booking -> new FinanceFacts.Donation(
                                booking.bookedOn(),
                                booking.amountCents(),
                                membershipFeeCategories.contains(booking.categoryId()),
                                givenFor(session.stationId(), booking, recipient)))
                        .toList(),
                issuerOf(holder),
                null,
                null,
                null);
        var stored = draw(session, template, facts);
        int id = documents.create(issued(
                session,
                holder,
                kind,
                issuedYear,
                number,
                reference,
                stored,
                null,
                recipient,
                amount,
                issuedOn,
                purpose,
                template));
        for (var booking : donations) {
            if (!documents.addBooking(id, booking.id())) throw FinanceRefusal.DONATION_ALREADY_CONFIRMED.raise();
        }
        log.info("Issued donation receipt {} as finance document {}", reference, id);
        return id;
    }

    /**
     * The name of the member a donation was given for, where that member is not the receipt's donor, such as a child
     * whose guardian is the donor; null otherwise.
     */
    private @Nullable String givenFor(int stationId, FinanceBooking booking, Recipient recipient) {
        Integer memberId = booking.memberId();
        if (memberId == null || memberId.equals(recipient.memberId())) return null;
        return payees.nameOf(stationId, null, memberId, null);
    }

    /** Draws a document from its template, refusing one with values missing, and files its PDF. */
    private int draw(StationSession session, DocumentTemplate template, FinanceFacts facts) {
        return draw(session, template, facts, PlaceholderContributor.NONE);
    }

    /** Draws a document as {@link #draw(StationSession, DocumentTemplate, FinanceFacts)} does, with added values. */
    private int draw(
            StationSession session, DocumentTemplate template, FinanceFacts facts, PlaceholderContributor extra) {
        templates.requireFitForPurpose(template);
        var context = GenerationContext.forFinance(session.member().id(), template.issuer(), facts);
        var prepared = generator.prepareFinance(template, session.stationId(), context, extra);
        generator.requireComplete(prepared, FinanceRefusal.FINANCE_DOCUMENT_INCOMPLETE);
        var rendered = generator.render(prepared);
        return files.storeInvoice(
                        session.stationId(),
                        rendered.title(),
                        rendered.fileName(),
                        PDF,
                        rendered.pdf(),
                        Uploader.member(session.member().id()))
                .id();
    }

    private static FinanceDocumentRepository.Issued issued(
            StationSession session,
            FinanceHolder holder,
            FinanceDocumentKind kind,
            int year,
            int number,
            String reference,
            int storedId,
            @Nullable Integer invoiceId,
            Recipient recipient,
            long amount,
            LocalDate issuedOn,
            String purpose,
            DocumentTemplate template) {
        return new FinanceDocumentRepository.Issued(
                session.stationId(),
                holder.id(),
                kind,
                year,
                number,
                reference,
                storedId,
                invoiceId,
                recipient.memberId(),
                recipient.counterpartyId(),
                recipient.name(),
                recipient.address(),
                recipient.email(),
                amount,
                issuedOn,
                purpose,
                template.id(),
                session.member().id());
    }

    /**
     * The station's template in use for a kind of document, which every document of that kind is drawn from;
     * refused with the kind's own refusal where the station has none set up.
     */
    private DocumentTemplate requireTemplate(StationSession session, FinanceDocumentKind kind) {
        return templates
                .financeTemplate(new Owner.Station(session.stationId()), kind.template())
                .orElseThrow(() -> switch (kind) {
                    case INVOICE -> FinanceRefusal.INVOICE_TEMPLATE_MISSING.raise();
                    case DONATION_RECEIPT -> FinanceRefusal.DONATION_RECEIPT_TEMPLATE_MISSING.raise();
                    case COLLECTIVE_RECEIPT -> FinanceRefusal.COLLECTIVE_RECEIPT_TEMPLATE_MISSING.raise();
                });
    }

    private int incomeCategory(int stationId, @Nullable Integer categoryId) {
        if (categoryId == null) throw FinanceRefusal.BOOKING_CATEGORY_MISSING.raise();
        return FinanceCategoryService.requireUsable(
                        categories,
                        stationId,
                        categoryId,
                        CategoryDirection.INCOME,
                        null,
                        FinanceRefusal.BOOKING_CATEGORY_DIRECTION)
                .id();
    }

    private void requireDonation(FinanceBooking booking) {
        Integer categoryId = booking.categoryId();
        boolean donation = booking.amountCents() > 0
                && categoryId != null
                && categories
                        .findById(categoryId)
                        .map(category -> category.donation())
                        .orElse(false);
        if (!donation) throw FinanceRefusal.BOOKING_NOT_A_DONATION.raise();
    }

    /**
     * A holder of the caller's station that issues donation receipts on a day: one with an exemption notice that is at
     * most five years old then.
     *
     * @param session  the caller
     * @param holderId the holder
     * @param issuedOn the day the receipt is issued
     * @return the holder
     */
    public FinanceHolder requireReceiptHolder(StationSession session, int holderId, LocalDate issuedOn) {
        var holder = holders.findById(holderId)
                .filter(found -> found.stationId() == session.stationId())
                .orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        return receiptHolder(holder.id(), issuedOn);
    }

    /**
     * The day a receipt drawn now is issued on: today in the station's time zone.
     *
     * @param session the caller
     * @return the day
     */
    public LocalDate today(StationSession session) {
        return issuedOn(session, null);
    }

    /**
     * Refuses a holder that issues no donation receipts on a day: one without an exemption notice, or with one more
     * than five years old on that day. Every receipt path, a bookkeeper's single and collective ones and a member's
     * own, goes through here.
     */
    private FinanceHolder receiptHolder(int holderId, LocalDate issuedOn) {
        var holder = holders.findById(holderId).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        if (!holder.mayIssueDonationReceipts()) throw FinanceRefusal.DONATION_RECEIPTS_NOT_ALLOWED.raise();
        if (!holder.exemptionCurrentOn(issuedOn)) throw FinanceRefusal.EXEMPTION_NOTICE_EXPIRED.raise();
        return holder;
    }

    private Recipient recipientOf(int stationId, @Nullable FinanceDocumentRecipient asked) {
        if (asked == null) throw FinanceRefusal.FINANCE_RECIPIENT_MISSING.raise();
        String address = optionalText(asked.address(), ADDRESS_LIMIT);
        String email = optionalText(asked.email(), EMAIL_LIMIT);
        Integer memberId = asked.memberId();
        Integer counterpartyId = asked.counterpartyId();
        String name = payees.nameOf(stationId, counterpartyId, memberId, asked.name());
        if (name.isBlank()) throw FinanceRefusal.FINANCE_RECIPIENT_MISSING.raise();
        if (counterpartyId != null) {
            var entry = book.findById(counterpartyId).orElseThrow(FinanceRefusal.COUNTERPARTY_NOT_HERE::raise);
            if (address.isEmpty()) address = entry.address();
            if (email.isEmpty()) email = Objects.requireNonNullElse(entry.email(), "");
        }
        if (memberId != null && email.isEmpty()) email = emailOfMember(memberId);
        if (name.length() > NAME_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return new Recipient(memberId, counterpartyId, name, address, email);
    }

    private String emailOfMember(int memberId) {
        return members.findById(memberId)
                .map(member -> member.accountId())
                .flatMap(accountId -> accountId == null ? Optional.<Account>empty() : people.findById(accountId))
                .map(Account::email)
                .filter(Account::isRealEmail)
                .orElse("");
    }

    private Set<Integer> accountsOf(FinanceDocument document) {
        if (document.invoiceId() != null) {
            Integer accountId = document.accountId();
            return accountId == null ? Set.of() : Set.of(accountId);
        }
        return new HashSet<>(documents.accountsOf(document.id()));
    }

    private Set<Integer> bookkeptAccountIds(StationSession session) {
        var ids = new HashSet<Integer>();
        access.readable(session).stream()
                .filter(readable -> readable.access().books())
                .forEach(readable -> ids.add(readable.account().id()));
        return ids;
    }

    private static boolean keepsAll(Set<Integer> kept, Set<Integer> concerned) {
        return !concerned.isEmpty() && kept.containsAll(concerned);
    }

    /** Whether a member keeps the books of every place a document concerns: its whole account or its fund. */
    private static boolean keepsAll(FinanceReach reach, Set<FinanceDocumentRepository.Place> places) {
        return !places.isEmpty() && places.stream().allMatch(place -> reach.books(place.accountId(), place.fundId()));
    }

    private FinanceDocument reread(StationSession session, int id) {
        return documents.findById(session.stationId(), id).orElseThrow(FinanceRefusal.FINANCE_DOCUMENT_NOT_HERE::raise);
    }

    private LocalDate issuedOn(StationSession session, @Nullable LocalDate asked) {
        var day = asked != null
                ? asked
                : StationFormat.today(stations.findById(session.stationId()).orElse(null));
        FinanceDays.requireInRange(day.getYear());
        return day;
    }

    /** Refuses donations booked after the day a receipt is issued, which it could not confirm as received. */
    private static void requireDonatedBy(List<FinanceBooking> donations, LocalDate issuedOn) {
        if (donations.stream().anyMatch(donation -> donation.bookedOn().isAfter(issuedOn))) {
            throw FinanceRefusal.DONATION_AFTER_TODAY.raise();
        }
    }

    private String fileNameOf(FinanceDocument document) {
        return document.fileName().isBlank() ? document.reference() + ".pdf" : document.fileName();
    }

    private static LocalDate laterOf(LocalDate first, LocalDate second) {
        return first.isAfter(second) ? first : second;
    }

    private static FinanceFacts.Issuer issuerOf(FinanceHolder holder) {
        return new FinanceFacts.Issuer(
                holder.name(),
                holder.address(),
                holder.taxNumber(),
                holder.taxOffice(),
                statementOf(holder.exemptionKind()),
                holder.exemptionNoticeDate(),
                holder.exemptionPeriodFrom(),
                holder.exemptionPeriodTo(),
                holder.exemptPurposes(),
                holder.signatory(),
                holder.vatNote());
    }

    /** The official sentence a kind of notice is stated with on a donation receipt. */
    private static @Nullable ExemptionStatement statementOf(@Nullable ExemptionKind kind) {
        if (kind == null) return null;
        return switch (kind) {
            case EXEMPTION_NOTICE -> ExemptionStatement.EXEMPTION_NOTICE;
            case TAX_ASSESSMENT_ANNEX -> ExemptionStatement.TAX_ASSESSMENT_ANNEX;
            case SEPARATE_FINDING_60A -> ExemptionStatement.SEPARATE_FINDING;
        };
    }

    private static String checkedText(@Nullable String typed, int limit) {
        String text = Texts.strip(typed);
        if (text.length() > limit) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        return text;
    }

    private static String optionalText(@Nullable String typed, int limit) {
        return checkedText(typed, limit);
    }

    /**
     * Whom a document goes to, as it is printed and mailed.
     *
     * @param memberId       the member, or null
     * @param counterpartyId the address book entry, or null
     * @param name           the name printed
     * @param address        the postal address printed, empty where none is known
     * @param email          where it is mailed by default, empty where none is known
     */
    private record Recipient(
            @Nullable Integer memberId, @Nullable Integer counterpartyId, String name, String address, String email) {}

    /**
     * A holder that issues donation receipts.
     *
     * @param id      the holder
     * @param name    its name
     * @param expired whether its notice is older than its kind allows today, so it issues no receipt until a newer
     *                notice is entered
     */
    public record FinanceReceiptHolder(int id, String name, boolean expired) {}

    /**
     * A holder an invoice can be issued for.
     *
     * @param id        the holder
     * @param name      its name
     * @param vatLiable whether it is liable to VAT, so its positions may carry 7 or 19 %
     * @param vatNote   whether its VAT note is entered, which a holder not liable prints on every invoice
     */
    public record FinanceInvoiceHolder(int id, String name, boolean vatLiable, boolean vatNote) {}

    /**
     * A guardian a donation receipt for a member can name as donor instead of the member.
     *
     * @param memberId the guardian
     * @param name     their official name
     */
    public record FinanceReceiptDonor(int memberId, String name) {}

    /**
     * An invoice as it is to be issued.
     *
     * @param accountId   the account it is paid into, one the caller keeps the books of
     * @param categoryId  the category of income it is booked on once paid
     * @param recipient   whom it goes to
     * @param positions   what it charges, one position at least, in the order printed; their gross total is what is
     *                    owed
     * @param purpose     the reference a payer quotes on the transfer and the invoice prints as its purpose, or null
     * @param issuedOn    the day it is issued, today when left out
     * @param dueDate     the day it is due, or null
     * @param fundId     the fund of the account the invoice belongs to and whose holder issues it; the first
     *                   fund when left out
     */
    public record FinanceInvoiceIssue(
            int accountId,
            @Nullable Integer categoryId,
            @Nullable FinanceDocumentRecipient recipient,
            @Nullable List<InvoicePositionDraft> positions,
            @Nullable String purpose,
            @Nullable LocalDate issuedOn,
            @Nullable LocalDate dueDate,
            @Nullable Integer fundId) {}

    /**
     * How an invoice for dues is issued.
     *
     * @param issuedOn   the day it is issued, today when left out
     * @param dueDate    the day it is due, the plan's due date or the day of issue, whichever is later, when left
     *                   out
     * @param address    the member's postal address to print, or null
     * @param email      where it is mailed, the member's own address when left out
     */
    public record FinanceDuesInvoiceIssue(
            @Nullable LocalDate issuedOn,
            @Nullable LocalDate dueDate,
            @Nullable String address,
            @Nullable String email) {}

    /**
     * How a donation receipt is issued. It is always issued on the station's today, so it is never dated before the
     * donation it confirms and takes its number from the year it is really issued in.
     *
     * @param address    the donor's postal address to print, the address book's when left out
     * @param email      where it is mailed, the donor's known address when left out
     * @param guardianId a guardian of the member the booking is recorded for, shown as donor instead, or null
     */
    public record FinanceReceiptIssue(
            @Nullable String address,
            @Nullable String email,
            @Nullable Integer guardianId) {

        /** A receipt showing the donor the booking is recorded for. */
        public FinanceReceiptIssue(@Nullable String address, @Nullable String email) {
            this(address, email, null);
        }
    }

    /**
     * A collective donation receipt as it is to be issued.
     *
     * @param holderId       the holder the donations went to
     * @param memberId       the donor as a member, or null
     * @param counterpartyId the donor as an address book entry, or null; exactly one of the two is given
     * @param year           the calendar year of the donations, issued on the station's today
     * @param address        the donor's postal address to print, the address book's when left out
     * @param email          where it is mailed, the donor's known address when left out
     * @param guardianId     a guardian of the member, to be named as donor instead, or null
     */
    public record FinanceCollectiveReceiptIssue(
            int holderId,
            @Nullable Integer memberId,
            @Nullable Integer counterpartyId,
            int year,
            @Nullable String address,
            @Nullable String email,
            @Nullable Integer guardianId) {

        /** A collective receipt naming the donor themselves. */
        public FinanceCollectiveReceiptIssue(
                int holderId,
                @Nullable Integer memberId,
                @Nullable Integer counterpartyId,
                int year,
                @Nullable String address,
                @Nullable String email) {
            this(holderId, memberId, counterpartyId, year, address, email, null);
        }
    }

    /**
     * A collective donation receipt a member draws for their own donations and those of the children in their care.
     *
     * @param holderId   the holder the donations went to
     * @param year       the calendar year of the donations
     * @param address    the postal address printed, read from the caller's profile
     */
    public record OwnCollectiveReceipt(int holderId, int year, String address) {}
}
