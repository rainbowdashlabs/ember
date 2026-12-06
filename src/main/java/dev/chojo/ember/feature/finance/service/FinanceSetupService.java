/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.AccountSetup;
import dev.chojo.ember.feature.finance.entity.Bic;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.Iban;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.restriction.service.RestrictionService;
import dev.chojo.ember.util.Texts;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;

/**
 * Setting up a station's finances: the holders its money belongs to, the accounts it sits in, and who
 * keeps the books of each account or reads it.
 *
 * <p>Nothing here shows money. Whoever sets up the accounts sees their names and who may use them; the
 * balances and bookings are read through the account's own audiences.
 */
@Singleton
public class FinanceSetupService {
    private static final Logger log = LoggerFactory.getLogger(FinanceSetupService.class);
    private static final int FIRST_PERIOD_YEAR = 1900;
    private static final int LAST_PERIOD_YEAR = 2999;

    private final FinanceHolderRepository holders;
    private final FinanceAccountRepository accounts;
    private final FinanceBookingRepository bookings;
    private final RestrictionService restrictions;
    private final FinanceReceiptTemplates receiptTemplates;

    @Inject
    public FinanceSetupService(
            FinanceHolderRepository holders,
            FinanceAccountRepository accounts,
            FinanceBookingRepository bookings,
            RestrictionService restrictions,
            FinanceReceiptTemplates receiptTemplates) {
        this.holders = holders;
        this.accounts = accounts;
        this.bookings = bookings;
        this.restrictions = restrictions;
        this.receiptTemplates = receiptTemplates;
    }

    /**
     * The holders of a station.
     *
     * @param stationId the station
     * @return the holders, by name
     */
    public List<FinanceHolder> holders(int stationId) {
        return holders.findByStation(stationId);
    }

    /**
     * One holder, for the route to check its station.
     *
     * @param id the holder
     * @return the holder, empty when there is none of that id
     */
    public Optional<FinanceHolder> findHolder(int id) {
        return holders.findById(id);
    }

    /**
     * The station's collective receipt templates in use, which a holder can point to for the receipts its members
     * draw themselves.
     *
     * @param stationId the station
     * @return the templates, by their id and name
     */
    public List<FinanceDocumentService.FinanceTemplateChoice> receiptTemplates(int stationId) {
        return receiptTemplates.choices(stationId);
    }

    /**
     * Adds a holder. One that may issue donation receipts and has no receipt template gets the station's starter
     * template.
     *
     * @param stationId the station keeping it
     * @param draft     the values entered
     * @return the stored holder
     */
    public FinanceHolder createHolder(int stationId, HolderDraft draft) {
        var values = checked(draft);
        receiptTemplates.requireReceiptTemplate(stationId, values.receiptTemplateId());
        var created = Transactions.call(() -> withReceiptTemplate(holders.create(stationId, values)));
        log.info("Added finance holder {} at station {}", created.id(), stationId);
        return created;
    }

    /**
     * Replaces the values of a holder. A draft without a receipt template keeps the holder's current one; a holder
     * that may issue donation receipts and still has no receipt template gets the station's starter template.
     *
     * @param holderId the holder, already known to be at the caller's station
     * @param draft    the values entered
     * @return the stored holder
     */
    public FinanceHolder updateHolder(int holderId, HolderDraft draft) {
        var holder = holders.findById(holderId).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
        var asked = checked(draft);
        receiptTemplates.requireReceiptTemplate(holder.stationId(), asked.receiptTemplateId());
        var values = asked.receiptTemplateId() == null ? asked.withReceiptTemplate(holder.receiptTemplateId()) : asked;
        return Transactions.call(() -> withReceiptTemplate(
                holders.update(holderId, values).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise)));
    }

    private FinanceHolder withReceiptTemplate(FinanceHolder holder) {
        receiptTemplates.giveStarter(holder);
        return holders.findById(holder.id()).orElse(holder);
    }

    /**
     * Removes a holder that no account belongs to any more.
     *
     * @param holderId the holder, already known to be at the caller's station
     */
    public void deleteHolder(int holderId) {
        Transactions.run(() -> {
            if (accounts.countByHolder(holderId) > 0) throw FinanceRefusal.HOLDER_STILL_HOLDS_ACCOUNTS.raise();
            if (holders.hasDocuments(holderId)) throw FinanceRefusal.HOLDER_HAS_DOCUMENTS.raise();
            var holder = holders.findById(holderId).orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
            holders.delete(holder.id(), holder.stationId());
        });
        log.info("Removed finance holder {}", holderId);
    }

    /**
     * Every account of a station with who may use it.
     *
     * @param stationId the station
     * @return the accounts, archived ones last
     */
    public List<AccountSetup> accounts(int stationId) {
        return accounts.findByStation(stationId).stream().map(this::setupOf).toList();
    }

    /**
     * One account, for the route to check its station.
     *
     * @param id the account
     * @return the account, empty when there is none of that id
     */
    public Optional<FinanceAccount> findAccount(int id) {
        return accounts.findById(id);
    }

    /**
     * Adds an account with who keeps its books and who reads it.
     *
     * @param stationId   the station keeping it
     * @param draft       the values entered
     * @param bookkeepers who books on it
     * @param viewers     who reads it
     * @return the stored account with its audiences
     */
    public AccountSetup createAccount(
            int stationId, AccountDraft draft, RestrictionAudience bookkeepers, RestrictionAudience viewers) {
        var values = checked(stationId, draft);
        requireOfStation(stationId, bookkeepers);
        requireOfStation(stationId, viewers);
        var created = Transactions.call(() -> {
            var account = accounts.create(stationId, values);
            setAudiences(account.id(), bookkeepers, viewers);
            return account;
        });
        log.info("Added finance account {} at station {}", created.id(), stationId);
        return setupOf(created);
    }

    /**
     * Replaces the values of an account and who may use it.
     *
     * @param stationId   the station keeping it
     * @param accountId   the account, already known to be at that station
     * @param draft       the values entered
     * @param bookkeepers who books on it
     * @param viewers     who reads it
     * @return the stored account with its audiences
     */
    public AccountSetup updateAccount(
            int stationId,
            int accountId,
            AccountDraft draft,
            RestrictionAudience bookkeepers,
            RestrictionAudience viewers) {
        var values = checked(stationId, draft);
        requireOfStation(stationId, bookkeepers);
        requireOfStation(stationId, viewers);
        var updated = Transactions.call(() -> {
            var account = accounts.update(accountId, values).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
            setAudiences(accountId, bookkeepers, viewers);
            return account;
        });
        log.info("Changed finance account {}", accountId);
        return setupOf(updated);
    }

    /**
     * Archives an account or takes it back into use.
     *
     * @param accountId the account, already known to be at the caller's station
     * @param archived  whether it is archived from now on
     * @return the account with its audiences
     */
    public AccountSetup setArchived(int accountId, boolean archived) {
        accounts.setArchived(accountId, archived);
        log.info("Set finance account {} archived: {}", accountId, archived);
        return setupOf(accounts.findById(accountId).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise));
    }

    /**
     * Removes an account that nothing is recorded on yet. One with bookings or a closed year is archived
     * instead, because its records are kept.
     *
     * @param accountId the account, already known to be at the caller's station
     */
    public void deleteAccount(int accountId) {
        Transactions.run(() -> {
            bookings.lockAccount(accountId);
            if (bookings.accountHasRecords(accountId)) throw FinanceRefusal.ACCOUNT_HAS_RECORDS.raise();
            var account = accounts.findById(accountId).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
            accounts.delete(account.id(), account.stationId());
        });
        log.info("Removed finance account {}", accountId);
    }

    private AccountSetup setupOf(FinanceAccount account) {
        return new AccountSetup(
                account,
                restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, account.id()),
                restrictions.audienceOf(RestrictionType.FINANCE_ACCOUNT_VIEWERS, account.id()));
    }

    private void setAudiences(int accountId, RestrictionAudience bookkeepers, RestrictionAudience viewers) {
        restrictions.setAudience(RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS, accountId, bookkeepers.distinct());
        restrictions.setAudience(RestrictionType.FINANCE_ACCOUNT_VIEWERS, accountId, viewers.distinct());
    }

    private void requireOfStation(int stationId, RestrictionAudience audience) {
        if (!restrictions.ofStation(stationId, audience)) throw FinanceRefusal.ACCOUNT_AUDIENCE_ELSEWHERE.raise();
    }

    /**
     * Refuses an assessment period with only one of its years, a last year before the first, or a year outside
     * the range a tax year can have.
     */
    private static void requirePeriod(@Nullable Integer from, @Nullable Integer to) {
        if (from == null && to == null) return;
        boolean valid = from != null && to != null && from >= FIRST_PERIOD_YEAR && to <= LAST_PERIOD_YEAR && from <= to;
        if (!valid) throw FinanceRefusal.EXEMPTION_PERIOD_INVALID.raise();
    }

    private static HolderDraft checked(HolderDraft draft) {
        String name = Texts.strip(draft.name());
        if (name.isEmpty()) throw FinanceRefusal.HOLDER_NAME_MISSING.raise();
        requirePeriod(draft.exemptionPeriodFrom(), draft.exemptionPeriodTo());
        var kind = draft.exemptionKind();
        if (draft.exemptionNoticeDate() != null && kind == null) throw FinanceRefusal.EXEMPTION_KIND_MISSING.raise();
        if (kind != null && !kind.coversPeriod() && draft.exemptionPeriodFrom() != null) {
            throw FinanceRefusal.EXEMPTION_PERIOD_NOT_FOR_FINDING.raise();
        }
        return new HolderDraft(
                name,
                Texts.strippedOrNull(draft.address()),
                Texts.strippedOrNull(draft.taxNumber()),
                Texts.strippedOrNull(draft.taxOffice()),
                draft.exemptionNoticeDate() == null ? null : kind,
                draft.exemptionNoticeDate(),
                draft.exemptionPeriodFrom(),
                draft.exemptionPeriodTo(),
                Texts.strippedOrNull(draft.exemptPurposes()),
                Texts.strippedOrNull(draft.signatory()),
                Texts.strippedOrNull(draft.vatNote()),
                draft.receiptTemplateId());
    }

    private AccountDraft checked(int stationId, AccountDraft draft) {
        String name = Texts.strip(draft.name());
        if (name.isEmpty()) throw FinanceRefusal.ACCOUNT_NAME_MISSING.raise();
        AccountKind kind = draft.kind();
        if (kind == null) throw FinanceRefusal.ACCOUNT_KIND_MISSING.raise();
        var holder = holders.findById(draft.holderId())
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.ACCOUNT_HOLDER_NOT_HERE::raise);
        boolean bank = kind == AccountKind.BANK;
        String typedIban = bank ? Texts.strippedOrNull(draft.iban()) : null;
        String iban = typedIban == null
                ? null
                : Iban.parse(typedIban)
                        .orElseThrow(FinanceRefusal.IBAN_NOT_VALID::raise)
                        .value();
        return new AccountDraft(
                holder.id(),
                name,
                kind,
                iban,
                bank ? Bic.checked(draft.bic()) : null,
                bank ? Texts.strippedOrNull(draft.bankName()) : null,
                draft.openToMembers());
    }
}
