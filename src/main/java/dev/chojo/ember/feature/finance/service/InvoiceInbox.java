/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.feature.documents.service.DocumentService;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceInvoice;
import dev.chojo.ember.feature.finance.entity.InvoiceArrival;
import dev.chojo.ember.feature.finance.entity.InvoiceDirection;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * The one way an invoice enters a station's finances: its file is stored as a document of the invoice kind and
 * the invoice waits in the inbox, both in one transaction. Uploads and mail rules both arrive here, so neither
 * can leave a document without its invoice.
 *
 * <p>An account or category the arrival asks for is put on the invoice only while it is usable: it belongs to the
 * station, is not archived and, for a category, takes money going the invoice's way. Anything else is left off,
 * and the invoice waits in the inbox without it.
 */
@Singleton
public class InvoiceInbox {
    private static final Logger log = LoggerFactory.getLogger(InvoiceInbox.class);

    private final FinanceInvoiceRepository invoices;
    private final FinanceAccountRepository accounts;
    private final FinanceCategoryRepository categories;
    private final DocumentService documentService;

    @Inject
    public InvoiceInbox(
            FinanceInvoiceRepository invoices,
            FinanceAccountRepository accounts,
            FinanceCategoryRepository categories,
            DocumentService documentService) {
        this.invoices = invoices;
        this.accounts = accounts;
        this.categories = categories;
        this.documentService = documentService;
    }

    /**
     * Puts a file into the inbox of a station as an invoice.
     *
     * @param stationId the station
     * @param arrival   the file and what the invoice starts with
     * @return the stored invoice
     */
    public FinanceInvoice receive(int stationId, InvoiceArrival arrival) {
        Integer accountId = usableAccount(stationId, arrival.accountId());
        Integer categoryId = usableCategory(stationId, arrival.categoryId(), arrival.direction());
        var invoice = Transactions.call(() -> {
            var document = documentService.storeInvoice(
                    stationId,
                    arrival.title(),
                    arrival.fileName(),
                    arrival.mimeType(),
                    arrival.data(),
                    arrival.uploader());
            return invoices.create(
                    stationId,
                    document.id(),
                    arrival.direction(),
                    arrival.uploader().memberId(),
                    accountId,
                    categoryId);
        });
        log.info("Put invoice {} into the inbox of station {}", invoice.id(), stationId);
        return invoice;
    }

    /**
     * An account of the station.
     *
     * @param stationId the station
     * @param accountId the account
     * @return the account, empty when there is none of that id at the station
     */
    public Optional<FinanceAccount> account(int stationId, int accountId) {
        return accounts.findById(accountId).filter(account -> account.stationId() == stationId);
    }

    /**
     * A category of the station.
     *
     * @param stationId  the station
     * @param categoryId the category
     * @return the category, empty when there is none of that id at the station
     */
    public Optional<FinanceCategory> category(int stationId, int categoryId) {
        return categories.findById(categoryId).filter(category -> category.stationId() == stationId);
    }

    private @Nullable Integer usableAccount(int stationId, @Nullable Integer accountId) {
        if (accountId == null) return null;
        return account(stationId, accountId)
                .filter(account -> !account.archived())
                .map(FinanceAccount::id)
                .orElse(null);
    }

    private @Nullable Integer usableCategory(int stationId, @Nullable Integer categoryId, InvoiceDirection direction) {
        if (categoryId == null) return null;
        return category(stationId, categoryId)
                .filter(category -> !category.archived() && direction.fits(category.direction()))
                .map(FinanceCategory::id)
                .orElse(null);
    }
}
