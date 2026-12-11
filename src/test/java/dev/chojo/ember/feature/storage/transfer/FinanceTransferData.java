/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.storage.transfer;

import dev.chojo.ember.feature.documents.entity.Document;
import dev.chojo.ember.feature.documents.entity.Uploader;
import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.events.entity.EventGroupDetails;
import dev.chojo.ember.feature.events.entity.RegistrationDeadline;
import dev.chojo.ember.feature.events.entity.StationEvent;
import dev.chojo.ember.feature.events.repository.EventGroupRepository;
import dev.chojo.ember.feature.events.repository.EventRepository;
import dev.chojo.ember.feature.federation.repository.FederationRepository;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BudgetDraft;
import dev.chojo.ember.feature.finance.entity.BudgetVisibility;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.DuesJoinRule;
import dev.chojo.ember.feature.finance.entity.ExemptionKind;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceDocumentKind;
import dev.chojo.ember.feature.finance.entity.FinanceDuesRate;
import dev.chojo.ember.feature.finance.entity.FinanceInvoicePosition;
import dev.chojo.ember.feature.finance.entity.FinanceSettings;
import dev.chojo.ember.feature.finance.entity.FinanceShareLevel;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.entity.InvoiceDraft;
import dev.chojo.ember.feature.finance.entity.InvoiceReading;
import dev.chojo.ember.feature.finance.entity.InvoiceStatus;
import dev.chojo.ember.feature.finance.entity.ReadingSource;
import dev.chojo.ember.feature.finance.entity.StatementEntry;
import dev.chojo.ember.feature.finance.entity.StatementFileFormat;
import dev.chojo.ember.feature.finance.entity.StatementOutcome;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDocumentRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesFeeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceEventBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinancePartnerRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.finance.repository.FinanceStatementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.finance.service.FinanceReceiptTemplates;
import dev.chojo.ember.feature.finance.service.FinanceStatementService;
import dev.chojo.ember.feature.generator.entity.TemplateFinanceKind;
import dev.chojo.ember.feature.generator.service.DocumentTemplateService;
import dev.chojo.ember.feature.generator.service.TemplateRequestBuilder;
import dev.chojo.ember.feature.inventory.entity.InventoryType;
import dev.chojo.ember.feature.inventory.repository.InventoryRepository;
import dev.chojo.ember.feature.inventory.repository.ProcurementRepository;
import dev.chojo.ember.feature.mailimport.entity.MailRuleAction;
import dev.chojo.ember.feature.mailimport.entity.MailRuleFinance;
import dev.chojo.ember.feature.mailimport.entity.MailSecurity;
import dev.chojo.ember.feature.mailimport.entity.MailTitleSource;
import dev.chojo.ember.feature.mailimport.repository.MailMailboxRepository;
import dev.chojo.ember.feature.mailimport.repository.MailRuleRepository;
import dev.chojo.ember.feature.members.entity.ProfileFieldConfig;
import dev.chojo.ember.feature.members.repository.MemberGroupRepository;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.members.repository.UserTagRepository;
import dev.chojo.ember.feature.question.FieldType;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.feature.storage.credential.EncryptedBlob;
import dev.chojo.ember.owner.Owner;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * The finances of a station as the transfer test builds them: a holder with a bank account and a cash box, two
 * categories, an address book entry, a member's bank details, bookings including a transfer, a paid invoice with its
 * stamped copy and what was read from it, a reimbursement with the account and fund it is assigned to, a dues plan with
 * an entry paid in full at an amount set by hand and its invoice with the position it charges, an issued donation
 * receipt with its number, a closed year of the bank account that was reopened once before it was closed again, a bank
 * statement whose only line is confirmed with the CSV layout kept for the account, and a mail rule that files invoices
 * for the bank account. Who keeps the books of the accounts and who views the bank account is set by member, group and
 * tag, a budget for gear on the bank account has a part for boots and an owner, the dues plan charges a group a rate of
 * its own, the dues category has a sub-category, a standing membership fee paid by the group with a rate for the tag
 * has opened its period of the year on the bank account, a one-time budget for a new station house runs above the range
 * of an int, and the station's financial year starts in July with its budgets visible to all members and the address of
 * a donor read from two text profile fields. The holder has the starter template for receipts members draw themselves,
 * and its exemption notice covers the assessment period 2022 to 2024; it is liable to VAT. The mail rule stays behind
 * with its mailbox. The bank account is shared with a partner station to keep its books, the gear budget is given to
 * it, an account and a budget that partner shares with the station have the member and the group named for them, and a
 * change the partner's people made is recorded on the bank account. The member's boots were ordered as a procurement
 * that names the paid invoice, carries its price and is ordered against the boots part of the gear budget, and a second
 * pair was paid for by the reimbursement. The cash box has two funds: the first it started with takes the
 * transfer, the youth fund has a share of the opening balance, a viewer named by tag and a booking of its own. A summer
 * camp spends the gear budget, an event group spends its part, and the reimbursement names the camp.
 *
 * @param invoiceFile     the bytes of the paid invoice's file
 * @param paidCopy        the bytes of its stamped copy
 * @param receiptFile     the bytes of the issued donation receipt
 * @param lastBooking     the highest booking number of the bank account in the year
 * @param lastReceipt     the highest receipt number of the holder in the year
 * @param statementEntries the lines of the confirmed bank statement, as its file listed them
 * @param transferId      the id the two bookings of the transfer from the bank account to the cash box share
 * @param partnerUid      the partner station the finances are shared with, found again by it
 */
record FinanceTransferData(
        byte[] invoiceFile,
        byte[] paidCopy,
        byte[] receiptFile,
        int lastBooking,
        int lastReceipt,
        List<StatementEntry> statementEntries,
        UUID transferId,
        UUID partnerUid) {
    static final int YEAR = 2026;
    static final LocalDate DAY = LocalDate.of(YEAR, 5, 4);
    static final int CLOSED_YEAR = YEAR - 1;
    static final String YOUTH_FUND = "Jugendkasse";
    static final String CAMP_EVENT = "Sommerlager";
    static final String COURSE_GROUP = "Grundlehrgang";
    static final long YOUTH_SHARE = 2500;
    static final long COUNTED = 81240;
    static final String REOPEN_REASON = "Beleg nachgetragen";
    static final String STATEMENT_PRESET = "SPARKASSE";
    static final String FEE_PURPOSE = "Kontoführung Mai";
    static final String DUES_INVOICE = "RE-2026-0001";
    static final FinanceInvoicePosition DUES_POSITION =
            new FinanceInvoicePosition("Beitrag 2026", new BigDecimal("1.5"), "Halbjahr", 4000, 0);
    static final String GROUP = "Kassenprüfung";
    static final String TAG = "Kasse";
    static final String FRAME = "Ausrüstung 2026";
    static final String PART = "Stiefel 2026";
    static final String SUB_CATEGORY = "Jugendbeiträge";
    static final long GROUP_RATE = 2400;
    static final String STANDING_FEE = "Mitgliedsbeitrag";
    static final long TAG_RATE = 1200;
    static final FinanceSettings SETTINGS = new FinanceSettings(7, BudgetVisibility.MEMBERS);
    static final int PERIOD_FROM = 2022;
    static final int PERIOD_TO = 2024;
    static final List<String> ADDRESS_FIELDS = List.of("Anschrift Straße", "Anschrift Ort");
    static final String BIG_BUDGET = "Neues Gerätehaus";
    static final long BIG_BUDGET_CENTS = 5_000_000_000L;
    static final UUID PARTNER_ACCOUNT = UUID.fromString("6f1d1c7e-2b9a-4d38-9c55-1f2e3d4c5b6a");
    static final String PARTNER_ACCOUNT_NAME = "Jugendkasse";
    static final int PARTNER_BUDGET = 77;
    static final String PARTNER_BUDGET_NAME = "Zeltlager";
    static final String PARTNER_ACTOR = "Paula Partner";
    static final String BOOTS_INVENTORY = "Stiefel";

    /**
     * Builds the finances of a station.
     *
     * @param station   the station
     * @param memberId  a member of it, who keeps the books and pays dues
     * @param accountId the member's account, who writes the receipt template
     * @param documents files the documents
     * @param templates keeps the receipt template
     * @param restrictions keeps who reaches the accounts and owns the budget
     * @param groups    keeps the group
     * @param tags      keeps the tag
     * @return what the test compares on the destination
     */
    static FinanceTransferData seed(
            Station station,
            int memberId,
            int accountId,
            DocumentService documents,
            DocumentTemplateService templates,
            RestrictionService restrictions,
            MemberGroupRepository groups,
            UserTagRepository tags) {
        int stationId = station.id();
        var holders = new FinanceHolderRepository();
        var accounts = new FinanceAccountRepository();
        var categories = new FinanceCategoryRepository();
        var bookings = new FinanceBookingRepository();
        var invoices = new FinanceInvoiceRepository();
        var dues = new FinanceDuesRepository();
        var financeDocuments = new FinanceDocumentRepository();
        var book = new FinanceAddressBookRepository();

        var holder = holders.create(
                stationId,
                new HolderDraft(
                        "Förderverein",
                        "Wachstraße 1",
                        "12/345",
                        "Finanzamt",
                        ExemptionKind.EXEMPTION_NOTICE,
                        DAY,
                        PERIOD_FROM,
                        PERIOD_TO,
                        "Feuerschutz",
                        null,
                        null,
                        true));
        new FinanceReceiptTemplates(templates).ensureStarter(stationId);
        var giro = accounts.create(
                stationId,
                new AccountDraft(
                        holder.id(), "Girokonto", AccountKind.BANK, "DE89370400440532013000", null, null, false));
        var cash = accounts.create(
                stationId, new AccountDraft(holder.id(), "Kasse", AccountKind.CASH, null, null, null, false));
        var fees = categories.create(stationId, new CategoryDraft(null, "Beiträge", CategoryDirection.INCOME));
        var gifts = categories.create(stationId, new CategoryDraft(null, "Spenden", CategoryDirection.INCOME, true));
        var gear = categories.create(stationId, new CategoryDraft(null, "Ausrüstung", CategoryDirection.EXPENSE));
        var bakery = book.create(
                stationId, new CounterpartyDraft("Bäckerei Korn", null, null, "Markt 1", "korn@example.org", ""));
        book.saveBank(memberId, "Dora Donor", "DE02120300000000202051", null);
        categories.create(stationId, new CategoryDraft(fees.id(), SUB_CATEGORY, CategoryDirection.INCOME));
        var profileFields = new ProfileFieldRepository();
        var addressFieldIds = ADDRESS_FIELDS.stream()
                .map(name -> profileFields
                        .create(stationId, name, FieldType.TEXT, ProfileFieldConfig.empty(), false, false, null)
                        .id())
                .toList();
        categories.saveSettings(
                stationId,
                new FinanceSettings(SETTINGS.yearStartMonth(), SETTINGS.budgetVisibility(), addressFieldIds));

        int group = groups.create(stationId, GROUP).id();
        groups.addMember(group, memberId);
        int tag = tags.create(stationId, TAG).id();
        tags.addMember(tag, memberId);
        var keepers =
                new RestrictionAudience(List.of(), List.of(group), List.of(), List.of(memberId), RestrictionMode.OR);
        restrictions.setAudience(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, giro.id(), keepers);
        restrictions.setAudience(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, cash.id(), keepers);
        restrictions.setAudience(
                RestrictionType.FINANCE_ACCOUNT_VIEWERS,
                giro.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(tag), List.of(), RestrictionMode.OR));
        var funds = new FinanceFundRepository();
        var youth = funds.create(cash.id(), holder.id(), YOUTH_FUND, YOUTH_SHARE);
        restrictions.setAudience(
                RestrictionType.FINANCE_FUND_VIEWERS,
                youth.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(tag), List.of(), RestrictionMode.OR));
        bookings.create(new FinanceBooking(
                0,
                stationId,
                cash.id(),
                youth.id(),
                YEAR,
                bookings.nextNumber(cash.id(), YEAR),
                DAY,
                700,
                fees.id(),
                null,
                null,
                "Zeltlager",
                "Zuschuss",
                null,
                null,
                Instant.EPOCH,
                Instant.EPOCH));
        var budgets = new FinanceBudgetRepository();
        var frame =
                budgets.create(stationId, new BudgetDraft(gear.id(), giro.id(), null, FRAME, YEAR, 100_000, 0, null));
        var part = budgets.create(
                stationId, new BudgetDraft(gear.id(), giro.id(), frame.id(), PART, YEAR, 20_000, 0, null));
        budgets.create(
                stationId, new BudgetDraft(gear.id(), giro.id(), null, BIG_BUDGET, YEAR, BIG_BUDGET_CENTS, 0, null));
        restrictions.setAudience(
                RestrictionType.FINANCE_BUDGET_OWNERS,
                frame.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(memberId), RestrictionMode.OR));

        var partnerUid = UUID.randomUUID();
        var partner = new FederationRepository().createPartner(stationId, partnerUid, null, null, null);
        var shares = new FinanceShareRepository();
        shares.share(giro.id(), partner.id(), FinanceShareLevel.MANAGER);
        shares.setGiven(frame.id(), List.of(partner.id()));
        var mirrors = new FinancePartnerRepository();
        var mirror = mirrors.noteAccount(
                stationId, partner.id(), PARTNER_ACCOUNT, PARTNER_ACCOUNT_NAME, FinanceShareLevel.MANAGER);
        restrictions.setAudience(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_BOOKKEEPERS,
                mirror.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(memberId), RestrictionMode.OR));
        restrictions.setAudience(
                RestrictionType.FINANCE_PARTNER_ACCOUNT_VIEWERS,
                mirror.id(),
                new RestrictionAudience(List.of(), List.of(group), List.of(), List.of(), RestrictionMode.OR));
        var givenToUs = mirrors.noteBudget(stationId, partner.id(), PARTNER_BUDGET, PARTNER_BUDGET_NAME);
        restrictions.setAudience(
                RestrictionType.FINANCE_PARTNER_BUDGET_OWNERS,
                givenToUs.id(),
                new RestrictionAudience(List.of(), List.of(), List.of(), List.of(memberId), RestrictionMode.OR));
        new FinanceChangeRepository()
                .record(
                        new ChangeActor.Partner(partnerUid, "Partnerwache", PARTNER_ACTOR),
                        ChangeEntry.of(stationId, ChangeSubject.INVOICE, null, ChangeAction.PAID, "B-1")
                                .on(giro.id(), null));

        var gift = book(bookings, giro.id(), gifts.id(), 12050, null, bakery.id(), "Spende");
        var transfer = UUID.randomUUID();
        book(bookings, giro.id(), null, -5000, null, null, "Kasse", transfer);
        book(bookings, cash.id(), null, 5000, null, null, "Kasse", transfer);
        var duesPayment = book(bookings, giro.id(), fees.id(), 6000, memberId, null, "Beitrag 2026");
        var paidOut = book(bookings, giro.id(), gear.id(), -4590, memberId, null, "Stiefel");

        byte[] invoiceFile = "%PDF-1.4 invoice\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        byte[] paidCopy = "%PDF-1.4 invoice paid\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        var invoiceDocument = documents.storeInvoice(
                stationId, "Beleg Stiefel", "stiefel.pdf", "application/pdf", invoiceFile, Uploader.member(memberId));
        var invoice = invoices.create(stationId, invoiceDocument.id(), InvoiceDirection.INCOMING, memberId, null, null);
        invoices.prefill(
                invoice.id(),
                new InvoiceReading(
                        ReadingSource.PAYMENT_CODE,
                        "B-1",
                        DAY,
                        null,
                        4590L,
                        null,
                        null,
                        "Dora Donor",
                        "DE02120300000000202051",
                        null),
                null,
                null);
        invoices.update(
                        invoice.id(),
                        InvoiceStatus.INBOX,
                        new InvoiceDraft(
                                InvoiceDirection.INCOMING,
                                giro.id(),
                                gear.id(),
                                null,
                                memberId,
                                null,
                                "B-1",
                                DAY,
                                DAY,
                                4590L,
                                null,
                                null,
                                "Stiefel"),
                        "Dora Donor")
                .orElseThrow();
        invoices.approve(invoice.id());
        new FinanceClaimRepository()
                .addPayment(
                        paidOut.id(),
                        invoices.findById(invoice.id()).orElseThrow().claimId());
        documents.storePaidCopy(invoiceDocument, paidCopy);
        invoices.markPaidCopy(invoice.id(), paidOut.id());
        var camp = new EventRepository()
                .create(
                        stationId,
                        CAMP_EVENT,
                        "",
                        StationEvent.EventType.ONE_TIME,
                        null,
                        Instant.parse("2026-08-01T08:00:00Z"),
                        Instant.parse("2026-08-07T16:00:00Z"),
                        null,
                        false,
                        RegistrationDeadline.none(),
                        false,
                        null,
                        null,
                        null,
                        null);
        var course = new EventGroupRepository()
                .create(stationId, new EventGroupDetails(COURSE_GROUP, null, null, null, false, null));
        var eventBudgets = new FinanceEventBudgetRepository();
        eventBudgets.setForEvent(camp.id(), frame.id());
        eventBudgets.setForGroup(course.id(), part.id());
        var reimbursementId = new FinanceReimbursementRepository()
                .create(stationId, memberId, invoice.id(), "Stiefel", 4590, camp.id());
        new FinanceReimbursementRepository()
                .assign(
                        reimbursementId,
                        giro.id(),
                        new FinanceFundRepository()
                                .findByAccount(giro.id())
                                .getFirst()
                                .id());
        var procurements = new ProcurementRepository();
        var boots = new InventoryRepository().create(stationId, BOOTS_INVENTORY, InventoryType.INTERNAL, false);
        var bootsOrder = procurements.create(stationId, boots.id(), memberId, null, null, null, null, null);
        procurements.setInvoice(bootsOrder.id(), invoice.id());
        procurements.setPrice(bootsOrder.id(), 4590L);
        procurements.setBudget(bootsOrder.id(), part.id());
        var reimbursedOrder = procurements.create(stationId, boots.id(), memberId, null, null, null, null, null);
        procurements.setReimbursement(reimbursedOrder.id(), reimbursementId);

        int plan = dues.createPlan(stationId, giro.id(), fees.id(), "Beitrag 2026", YEAR, 6000, DAY, memberId);
        int entry = dues.createEntry(plan, memberId, "Dora Donor", 6000).orElseThrow();
        new FinanceClaimRepository()
                .addPayment(
                        duesPayment.id(),
                        new FinanceClaimRepository()
                                .findByDuesEntry(entry)
                                .orElseThrow()
                                .id());
        dues.setMinimum(entry, 6000);
        dues.setRates(plan, List.of(FinanceDuesRate.group(group, GROUP_RATE)));
        var standing = new FinanceDuesFeeRepository();
        int standingFee = standing.create(
                stationId,
                new FinanceDuesFeeRepository.Target(
                        giro.id(), funds.findByAccount(giro.id()).getFirst().id(), fees.id(), null, null),
                new FinanceDuesFeeRepository.Terms(
                        STANDING_FEE, 6000, 1, 15, 3, 31, DuesJoinRule.JOINING_YEAR, true, YEAR),
                memberId);
        standing.setRates(standingFee, List.of(FinanceDuesRate.tag(tag, TAG_RATE)));
        restrictions.setAudience(
                RestrictionType.FINANCE_DUES_FEE_PAYERS,
                standingFee,
                new RestrictionAudience(List.of(), List.of(group), List.of(), List.of(), RestrictionMode.OR));
        int period =
                dues.createPlan(stationId, giro.id(), fees.id(), STANDING_FEE + " " + YEAR, YEAR, 6000, DAY, memberId);
        dues.setFee(period, standingFee);

        var template = templates.create(
                new Owner.Station(stationId),
                TemplateRequestBuilder.letter("Zuwendungsbestätigung", "{{finance.number}}")
                        .financeKind(TemplateFinanceKind.DONATION_RECEIPT)
                        .build(),
                accountId,
                true);
        byte[] receiptFile = "%PDF-1.4 receipt\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        Document receiptDocument = documents.storeInvoice(
                stationId, "SP-2026-0001", "sp.pdf", "application/pdf", receiptFile, Uploader.member(memberId));
        int number = financeDocuments.nextNumber(holder.id(), FinanceDocumentKind.DONATION_RECEIPT, YEAR);
        int receipt = financeDocuments.create(new FinanceDocumentRepository.Issued(
                stationId,
                holder.id(),
                FinanceDocumentKind.DONATION_RECEIPT,
                YEAR,
                number,
                FinanceDocumentKind.DONATION_RECEIPT.reference(YEAR, number),
                receiptDocument.id(),
                null,
                null,
                bakery.id(),
                "Bäckerei Korn",
                "Markt 1",
                "korn@example.org",
                12050,
                DAY,
                "Spende",
                template.id(),
                memberId));
        financeDocuments.addBooking(receipt, gift.id());
        financeDocuments.addMail(receipt, "korn@example.org", memberId);

        byte[] duesInvoiceFile = "%PDF-1.4 dues invoice\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        Document duesInvoiceDocument = documents.storeInvoice(
                stationId, DUES_INVOICE, "re.pdf", "application/pdf", duesInvoiceFile, Uploader.member(memberId));
        var duesInvoice = invoices.createBilling(
                stationId,
                duesInvoiceDocument.id(),
                new FinanceClaimRepository()
                        .findByDuesEntry(entry)
                        .orElseThrow()
                        .id(),
                memberId);
        invoices.describe(
                duesInvoice.id(),
                new InvoiceDraft(
                        InvoiceDirection.OUTGOING,
                        giro.id(),
                        fees.id(),
                        null,
                        memberId,
                        null,
                        DUES_INVOICE,
                        DAY,
                        DAY,
                        6000L,
                        null,
                        null,
                        "Beitrag 2026"));
        int invoiceNumber = financeDocuments.nextNumber(holder.id(), FinanceDocumentKind.INVOICE, YEAR);
        int issuedInvoice = financeDocuments.create(new FinanceDocumentRepository.Issued(
                stationId,
                holder.id(),
                FinanceDocumentKind.INVOICE,
                YEAR,
                invoiceNumber,
                FinanceDocumentKind.INVOICE.reference(YEAR, invoiceNumber),
                duesInvoiceDocument.id(),
                duesInvoice.id(),
                memberId,
                null,
                "Dora Donor",
                "Musterweg 2",
                "",
                6000,
                DAY,
                "Beitrag 2026",
                template.id(),
                memberId));
        financeDocuments.addPositions(issuedInvoice, List.of(DUES_POSITION));

        var fee = book(bookings, giro.id(), gear.id(), -790, null, null, FEE_PURPOSE);
        var statements = new FinanceStatementRepository();
        statements.saveFormat(giro.id(), new FinanceStatementRepository.SavedFormat(STATEMENT_PRESET, null));
        var statementEntries = List.of(new StatementEntry(DAY, -790, FEE_PURPOSE, "Sparkasse", null, "KTO-05"));
        var statement = statements.create(
                stationId,
                giro.id(),
                "auszug-mai.csv",
                StatementFileFormat.CSV,
                0,
                memberId,
                FinanceStatementService.fingerprinted(statementEntries));
        statements.settle(statements.lines(statement.id()).getFirst().id(), StatementOutcome.LINKED, fee.id());
        statements.completeIfSettled(statement.id());

        var mailbox = new MailMailboxRepository()
                .create(
                        stationId,
                        "Rechnungen",
                        "imap.example.org",
                        993,
                        MailSecurity.SSL,
                        "kasse",
                        new EncryptedBlob(new byte[12], new byte[16]),
                        "INBOX",
                        false,
                        15,
                        Instant.EPOCH);
        var rules = new MailRuleRepository();
        var rule = rules.create(
                mailbox.id(),
                "Rechnungen",
                0,
                null,
                ".pdf",
                List.of("application/pdf"),
                0L,
                false,
                MailTitleSource.SUBJECT,
                false,
                false,
                false,
                MailRuleAction.MOVE,
                "Erledigt",
                List.of("*@example.org"),
                List.of());
        rules.setFinance(rule.id(), new MailRuleFinance(InvoiceDirection.INCOMING, giro.id(), gear.id()));

        var years = new FinanceYearRepository();
        years.close(giro.id(), CLOSED_YEAR, memberId, COUNTED);
        years.reopen(giro.id(), CLOSED_YEAR, memberId, REOPEN_REASON);
        years.close(giro.id(), CLOSED_YEAR, memberId, COUNTED);
        return new FinanceTransferData(
                invoiceFile, paidCopy, receiptFile, fee.number(), number, statementEntries, transfer, partnerUid);
    }

    private static FinanceBooking book(
            FinanceBookingRepository bookings,
            int accountId,
            Integer categoryId,
            long cents,
            Integer memberId,
            Integer counterpartyId,
            String purpose) {
        return book(bookings, accountId, categoryId, cents, memberId, counterpartyId, purpose, null);
    }

    private static FinanceBooking book(
            FinanceBookingRepository bookings,
            int accountId,
            Integer categoryId,
            long cents,
            Integer memberId,
            Integer counterpartyId,
            String purpose,
            UUID transferId) {
        int stationId =
                new FinanceAccountRepository().findById(accountId).orElseThrow().stationId();
        return bookings.create(new FinanceBooking(
                0,
                stationId,
                accountId,
                null,
                YEAR,
                bookings.nextNumber(accountId, YEAR),
                DAY,
                cents,
                categoryId,
                counterpartyId,
                memberId,
                memberId == null ? "" : "Dora Donor",
                purpose,
                transferId,
                null,
                Instant.EPOCH,
                Instant.EPOCH));
    }
}
