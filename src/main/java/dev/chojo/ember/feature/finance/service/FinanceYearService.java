/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.api.refusal.RefusalDetail;
import dev.chojo.ember.feature.finance.entity.AccountSummary;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceClosedYear;
import dev.chojo.ember.feature.finance.entity.FinanceDays;
import dev.chojo.ember.feature.finance.entity.FinanceYearReopening;
import dev.chojo.ember.feature.finance.entity.FinanceYearState;
import dev.chojo.ember.feature.finance.entity.ReadableAccount;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceYearRepository;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.station.entity.StationFormat;
import dev.chojo.ember.feature.station.repository.StationRepository;
import dev.chojo.ember.util.sql.Transactions;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Closing a financial year of an account, and opening it again.
 *
 * <p>A bookkeeper of the account closes a year once it is over, every earlier year with bookings is closed,
 * the year does not end before the account's books start, no invoice of the year waits in the inbox any more, which takes in the receipt of every reimbursement still
 * submitted, and the balance they read off the statement or counted in
 * the cash box is the one the bookings show. A closed year takes no more bookings, and its closing balance is
 * where the next year starts, since every year's opening follows from the bookings before it.
 *
 * <p>Reopening needs the right to set up the finances and a reason, and is kept on record. Only the latest
 * closed year of an account is reopened, so a closed year never stands on an open one.
 */
@Singleton
public class FinanceYearService {
    private static final Logger log = LoggerFactory.getLogger(FinanceYearService.class);
    private static final int REASON_LIMIT = 1000;

    private final FinanceYearRepository years;
    private final FinanceBookingRepository bookings;
    private final FinanceAccountRepository accounts;
    private final FinanceBookingService bookingService;
    private final FinanceCategoryRepository categories;
    private final FinanceAccessService access;
    private final StationRepository stations;
    private final MemberNameResolver names;

    @Inject
    public FinanceYearService(
            FinanceYearRepository years,
            FinanceBookingRepository bookings,
            FinanceAccountRepository accounts,
            FinanceBookingService bookingService,
            FinanceCategoryRepository categories,
            FinanceAccessService access,
            StationRepository stations,
            MemberNameResolver names) {
        this.years = years;
        this.bookings = bookings;
        this.accounts = accounts;
        this.bookingService = bookingService;
        this.categories = categories;
        this.access = access;
        this.stations = stations;
        this.names = names;
    }

    /**
     * Where a financial year of an account the caller reads stands with its close.
     *
     * @param readable the account, already checked by {@link FinanceBookingGuards}
     * @param year     the financial year
     * @return the state of the year
     */
    public FinanceYearState state(ReadableAccount readable, int year) {
        return state(readable.account(), bookingService.summary(readable, year));
    }

    /**
     * Where a financial year of an account stands with its close, for a caller that read the year's summary
     * already.
     *
     * @param account the account
     * @param summary the account's summary of the year
     * @return the state of the year
     */
    public FinanceYearState state(FinanceAccount account, AccountSummary summary) {
        int year = summary.year();
        var closing = years.findClosing(account.id(), year);
        var today = StationFormat.today(stations.findById(account.stationId()).orElse(null));
        return new FinanceYearState(
                year,
                summary.start(),
                summary.end(),
                !today.isBefore(summary.end()),
                closing.isPresent(),
                closing.map(found -> found.closedAt()).orElse(null),
                closing.map(found -> nameOf(found.closedBy())).orElse(null),
                closing.map(found -> found.countedCents()).orElse(null),
                summary.closingCents(),
                years.inboxCount(account.id(), summary.start(), summary.end()),
                years.earliestOpenYearBefore(account.id(), year).orElse(null),
                years.laterClosed(account.id(), year),
                years.reopenings(account.id(), year).stream()
                        .map(reopening -> new FinanceYearReopening(
                                reopening.closedAt(),
                                nameOf(reopening.closedBy()),
                                reopening.reopenedAt(),
                                nameOf(reopening.reopenedBy()),
                                reopening.reason()))
                        .toList());
    }

    /**
     * Closes a financial year of an account.
     *
     * @param session      the caller, who keeps the account's books
     * @param readable     the account, already checked by {@link FinanceBookingGuards}
     * @param year         the financial year
     * @param countedCents the balance at the year's end as the statement or the cash box shows it, or null where
     *                     the request carried none
     * @return the state of the year, closed
     */
    public FinanceYearState close(
            StationSession session, ReadableAccount readable, int year, @Nullable Long countedCents) {
        FinanceDays.requireInRange(year);
        if (countedCents == null) throw FinanceRefusal.YEAR_COUNT_MISSING.raise();
        var account = access.requireBookkeeper(session, readable.account().id());
        Transactions.run(() -> {
            bookings.lockAccount(account.id());
            var summary = bookingService.summary(readable, year);
            LocalDate booksStart = summary.openingOn();
            if (booksStart != null && !summary.end().isAfter(booksStart)) {
                throw FinanceRefusal.YEAR_BEFORE_BOOKS.raise();
            }
            var state = state(account, summary);
            if (state.closed()) throw FinanceRefusal.YEAR_ALREADY_CLOSED.raise();
            if (!state.over()) throw FinanceRefusal.YEAR_NOT_OVER.raise();
            Integer earlier = state.earlierOpenYear();
            if (earlier != null)
                throw FinanceRefusal.EARLIER_YEAR_OPEN.raise(RefusalDetail.text(String.valueOf(earlier)));
            if (state.inboxInvoices() > 0) {
                throw FinanceRefusal.YEAR_INBOX_NOT_EMPTY.raise(RefusalDetail.count(state.inboxInvoices()));
            }
            if (state.closingCents() != countedCents) throw FinanceRefusal.YEAR_BALANCE_DIFFERS.raise();
            years.close(account.id(), year, session.member().id(), countedCents);
        });
        log.info("Closed financial year {} of finance account {}", year, account.id());
        return state(readable, year);
    }

    /**
     * An account of the station whose years the caller manages, for reopening one. Reading the account is not
     * needed for this, so nothing of its money is answered.
     *
     * @param stationId the caller's station
     * @param accountId the account
     * @return the account
     */
    public FinanceAccount requireManaged(int stationId, int accountId) {
        return accounts.findById(accountId)
                .filter(found -> found.stationId() == stationId)
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
    }

    /**
     * The closed financial years of an account, for whoever reopens them: when and by whom each was closed, and
     * nothing of the account's money.
     *
     * @param account the account, already checked by {@link #requireManaged}
     * @return the closed years, the latest first
     */
    public List<FinanceClosedYear> closedYears(FinanceAccount account) {
        var settings = categories.settings(account.stationId());
        var closings = years.closings(account.id());
        var result = new ArrayList<FinanceClosedYear>();
        for (int i = 0; i < closings.size(); i++) {
            var closing = closings.get(i);
            var span = settings.yearNamed(closing.year());
            result.add(new FinanceClosedYear(
                    closing.year(), span.start(), span.end(), closing.closedAt(), nameOf(closing.closedBy()), i == 0));
        }
        return result;
    }

    /**
     * Opens a closed financial year of an account again.
     *
     * @param session the caller, who holds the right to set up the finances
     * @param account the account, already checked by {@link #requireManaged}
     * @param year    the financial year
     * @param reason  why the year is reopened
     */
    public void reopen(StationSession session, FinanceAccount account, int year, @Nullable String reason) {
        FinanceDays.requireInRange(year);
        String why = reason == null ? "" : reason.strip();
        if (why.isEmpty()) throw FinanceRefusal.REOPEN_REASON_MISSING.raise();
        if (why.length() > REASON_LIMIT) throw FinanceRefusal.FINANCE_TEXT_TOO_LONG.raise();
        Transactions.run(() -> {
            bookings.lockAccount(account.id());
            if (years.findClosing(account.id(), year).isEmpty()) throw FinanceRefusal.YEAR_NOT_CLOSED.raise();
            if (years.laterClosed(account.id(), year)) throw FinanceRefusal.LATER_YEAR_CLOSED.raise();
            years.reopen(account.id(), year, session.member().id(), why);
        });
        log.info("Reopened financial year {} of finance account {}", year, account.id());
    }

    private @Nullable String nameOf(@Nullable Integer memberId) {
        return memberId == null ? null : names.official(memberId);
    }
}
