/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.lending.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FederationRefusal;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.service.FinanceAccessService;
import dev.chojo.ember.feature.lending.entity.LendingInvoicing;
import dev.chojo.ember.feature.lending.repository.LendingInvoicingRepository;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Where a station books the invoices of its loans to guests and members: a fund of a finance account and an income
 * category. Only someone who keeps the books of that fund may point the invoices at it, since the invoices are issued
 * in its holder's name; anyone who manages lending may stop invoicing again. Someone who does not read the fund sees
 * that the loans are invoiced and by which holder, which every invoice prints, but not the account, fund or category.
 */
@Singleton
public class LendingInvoicingService {
    private final LendingInvoicingRepository repository;
    private final FinanceAccessService access;
    private final FinanceAccountRepository accounts;
    private final FinanceFundRepository funds;
    private final FinanceCategoryRepository categories;
    private final FinanceHolderRepository holders;

    @Inject
    public LendingInvoicingService(
            LendingInvoicingRepository repository,
            FinanceAccessService access,
            FinanceAccountRepository accounts,
            FinanceFundRepository funds,
            FinanceCategoryRepository categories,
            FinanceHolderRepository holders) {
        this.repository = repository;
        this.access = access;
        this.accounts = accounts;
        this.funds = funds;
        this.categories = categories;
        this.holders = holders;
    }

    /**
     * Where a station books the invoices of its loans.
     *
     * @param stationId the station
     * @return the setting, empty when the station does not invoice its loans
     */
    public Optional<LendingInvoicing> invoicing(int stationId) {
        return repository.find(stationId);
    }

    /**
     * The holder the invoices of a station's loans are issued by, which decides whether they carry VAT.
     *
     * @param stationId the station
     * @return the holder, empty when the station does not invoice its loans
     */
    public Optional<FinanceHolder> holderOf(int stationId) {
        return repository.find(stationId).flatMap(invoicing -> accounts.findById(invoicing.accountId())
                .flatMap(account -> holders.findById(access.holderOf(account, invoicing.fundId()))));
    }

    /**
     * The setting as the caller sees it, with the funds they keep the books of and the station's income categories
     * to choose from.
     *
     * @param session the caller
     * @return the view
     */
    public InvoicingView view(StationSession session) {
        var fundNames = access.distinguishingFundNames(session.stationId());
        var readable = access.readable(session);
        var choices = fundsKeptBy(session, readable, fundNames);
        var setting = repository
                .find(session.stationId())
                .flatMap(invoicing ->
                        settingOf(invoicing, fundNames, choices, readsFund(session, readable, invoicing.fundId())))
                .orElse(null);
        return new InvoicingView(
                setting, choices, choices.isEmpty() ? List.of() : incomeCategories(session.stationId()));
    }

    /**
     * Points the invoices of the station's loans at a fund and an income category. The caller keeps the books of
     * that fund.
     *
     * @param session the caller
     * @param change  the account, the fund (the account's first when left out) and the category
     * @return the view after the change
     */
    public InvoicingView set(StationSession session, InvoicingChange change) {
        var readable = access.requireBookkeeperOfFund(session, change.accountId(), change.fundId());
        if (readable.account().archived()) throw FinanceRefusal.ACCOUNT_ARCHIVED.raise();
        int fundId = access.fundOf(change.accountId(), change.fundId());
        var category = categories
                .findById(change.categoryId())
                .filter(found -> found.stationId() == session.stationId())
                .filter(LendingInvoicingService::takesIncome)
                .orElseThrow(FederationRefusal.LENDING_INVOICING_CATEGORY_NOT_INCOME::raise);
        repository.save(new LendingInvoicing(session.stationId(), change.accountId(), fundId, category.id()));
        return view(session);
    }

    /**
     * Stops invoicing the station's loans. Invoices already issued stay with the finances.
     *
     * @param session the caller
     * @return the view after the change
     */
    public InvoicingView clear(StationSession session) {
        repository.clear(session.stationId());
        return view(session);
    }

    private boolean readsFund(StationSession session, List<ReadableAccount> readable, int fundId) {
        boolean whole = funds.findById(fundId)
                .map(fund -> readable.stream()
                        .anyMatch(account -> account.account().id() == fund.accountId()
                                && account.access().reads()))
                .orElse(false);
        return whole
                || access.readableFunds(session, readable).stream()
                        .anyMatch(part ->
                                part.fund().id() == fundId && part.access().reads());
    }

    private Optional<InvoicingSetting> settingOf(
            LendingInvoicing invoicing, Map<Integer, String> fundNames, List<FundChoice> keptByCaller, boolean reads) {
        var account = accounts.findById(invoicing.accountId()).orElse(null);
        var category = categories.findById(invoicing.categoryId()).orElse(null);
        if (account == null || category == null) return Optional.empty();
        var holder = holders.findById(access.holderOf(account, invoicing.fundId()));
        boolean kept = keptByCaller.stream().anyMatch(choice -> choice.fundId() == invoicing.fundId());
        return Optional.of(new InvoicingSetting(
                account.id(),
                reads ? account.name() : null,
                invoicing.fundId(),
                reads ? fundNames.getOrDefault(invoicing.fundId(), account.name()) : null,
                category.id(),
                reads ? category.name() : null,
                holder.map(FinanceHolder::name).orElse(""),
                holder.map(FinanceHolder::vatLiable).orElse(false),
                kept));
    }

    private List<FundChoice> fundsKeptBy(
            StationSession session, List<ReadableAccount> readable, Map<Integer, String> fundNames) {
        var kept = new LinkedHashMap<Integer, FundChoice>();
        for (ReadableAccount whole : readable) {
            if (!whole.access().books() || whole.account().archived()) continue;
            funds.findByAccount(whole.account().id()).stream()
                    .filter(fund -> !fund.archived())
                    .forEach(fund -> kept.put(
                            fund.id(),
                            new FundChoice(
                                    whole.account().id(),
                                    whole.account().name(),
                                    fund.id(),
                                    fundNames.getOrDefault(fund.id(), fund.name()))));
        }
        access.readableFunds(session, readable).stream()
                .filter(part -> part.access().books()
                        && !part.fund().archived()
                        && !part.account().archived())
                .forEach(part -> kept.putIfAbsent(
                        part.fund().id(),
                        new FundChoice(
                                part.account().id(),
                                part.account().name(),
                                part.fund().id(),
                                fundNames.getOrDefault(
                                        part.fund().id(), part.fund().name()))));
        var sorted = new ArrayList<>(kept.values());
        sorted.sort(Comparator.comparing(FundChoice::accountName).thenComparing(FundChoice::fundName));
        return sorted;
    }

    private List<CategoryChoice> incomeCategories(int stationId) {
        return categories.findByStation(stationId).stream()
                .filter(LendingInvoicingService::takesIncome)
                .map(category -> new CategoryChoice(category.id(), category.name()))
                .toList();
    }

    private static boolean takesIncome(FinanceCategory category) {
        return !category.archived() && category.direction() != CategoryDirection.EXPENSE;
    }

    /**
     * Where the invoices of loans go, as a lending manager sets it.
     *
     * @param accountId  the finance account
     * @param fundId     the fund of the account, or {@code null} for its first
     * @param categoryId the income category
     */
    public record InvoicingChange(int accountId, @Nullable Integer fundId, int categoryId) {}

    /**
     * The setting with the names it points at.
     *
     * @param accountId    the account
     * @param accountName  its name, or {@code null} for a caller who does not read the fund
     * @param fundId       the fund
     * @param fundName     its name, or {@code null} for a caller who does not read the fund
     * @param categoryId   the category
     * @param categoryName its name, or {@code null} for a caller who does not read the fund
     * @param holderName   the holder the invoices are issued by
     * @param vatLiable    whether that holder charges VAT
     * @param keptByYou    whether the caller keeps the books of the fund, and so may issue its invoices
     */
    public record InvoicingSetting(
            int accountId,
            @Nullable String accountName,
            int fundId,
            @Nullable String fundName,
            int categoryId,
            @Nullable String categoryName,
            String holderName,
            boolean vatLiable,
            boolean keptByYou) {}

    /**
     * A fund the caller keeps the books of.
     *
     * @param accountId   the account
     * @param accountName its name
     * @param fundId      the fund
     * @param fundName    its name
     */
    public record FundChoice(int accountId, String accountName, int fundId, String fundName) {}

    /**
     * An income category of the station.
     *
     * @param id   the category
     * @param name its name
     */
    public record CategoryChoice(int id, String name) {}

    /**
     * Where the invoices of loans go, with what the caller may choose.
     *
     * @param setting    the setting, or {@code null} when loans are not invoiced
     * @param funds      the funds the caller keeps the books of
     * @param categories the station's income categories, empty for a caller who keeps the books of no fund
     */
    public record InvoicingView(
            @Nullable InvoicingSetting setting, List<FundChoice> funds, List<CategoryChoice> categories) {}
}
