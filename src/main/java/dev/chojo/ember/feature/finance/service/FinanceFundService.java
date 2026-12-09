/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeEntry;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceAmounts;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceFund;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.FundSetup;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * The funds of an account: whoever sets up the station's finances adds, changes and archives them and names their
 * people; whoever keeps the books of the whole account moves bookings between them.
 *
 * <p>Every account has at least one fund. Its first fund comes with the account, named after it and held by its
 * holder, and takes every booking that names no fund. The first fund is never archived or removed. A booking
 * confirmed by a donation receipt and either half of a transfer between two funds of one account stay on their fund.
 * The account's opening balance is the sum of its funds' shares. A share given to another fund comes out of the first
 * fund's and returns to it when it is lowered or the fund is removed, so the account's opening stays as entered;
 * only a change to the first fund's own share changes it.
 */
@Singleton
public class FinanceFundService {
    private static final Logger log = LoggerFactory.getLogger(FinanceFundService.class);
    private static final int NAME_LIMIT = 100;

    private final FinanceFundRepository funds;
    private final FinanceAccountRepository accounts;
    private final FinanceHolderRepository holders;
    private final FinanceBookingRepository bookings;
    private final FinanceAccessService access;
    private final RestrictionService restrictions;
    private final FinanceChangeLog changes;

    @Inject
    public FinanceFundService(
            FinanceFundRepository funds,
            FinanceAccountRepository accounts,
            FinanceHolderRepository holders,
            FinanceBookingRepository bookings,
            FinanceAccessService access,
            RestrictionService restrictions,
            FinanceChangeLog changes) {
        this.funds = funds;
        this.accounts = accounts;
        this.holders = holders;
        this.bookings = bookings;
        this.access = access;
        this.restrictions = restrictions;
        this.changes = changes;
    }

    /**
     * The funds of an account, the first one first.
     *
     * @param accountId the account, already known to be read by the caller
     * @return the funds
     */
    public List<FinanceFund> funds(int accountId) {
        return funds.findByAccount(accountId);
    }

    /**
     * The funds of an account with their people.
     *
     * @param account the account, already known to be at the caller's station
     * @return the funds with their people
     */
    public List<FundSetup> setups(FinanceAccount account) {
        return funds.findByAccount(account.id()).stream().map(this::setupOf).toList();
    }

    /**
     * Adds a fund to an account, next to the ones it has.
     *
     * @param account     the account, already known to be at the caller's station
     * @param draft       the fund entered
     * @param bookkeepers who keeps the books of the fund only
     * @param viewers     who reads the fund only
     * @param actor       who adds it
     * @return the fund with its people
     */
    public FundSetup create(
            FinanceAccount account,
            FundDraft draft,
            RestrictionAudience bookkeepers,
            RestrictionAudience viewers,
            ChangeActor actor) {
        requireOfStation(account.stationId(), bookkeepers);
        requireOfStation(account.stationId(), viewers);
        requireHolder(account.stationId(), draft.holderId());
        var created = Transactions.call(() -> {
            bookings.lockAccount(account.id());
            var existing = funds.findByAccount(account.id());
            String name = checkedName(draft.name(), existing, null);
            long share = Objects.requireNonNullElse(draft.openingBalanceCents(), 0L);
            FinanceAmounts.requireWithinLimit(share);
            if (share != 0 && bookings.anyClosed(account.id())) throw FinanceRefusal.OPENING_AFTER_BOOKINGS.raise();
            takeFromFirst(existing, share);
            var fund = funds.create(account.id(), draft.holderId(), name, share);
            setAudiences(fund.id(), bookkeepers, viewers);
            syncOpening(account.id());
            changes.record(
                    actor,
                    fundEntry(account.stationId(), fund, ChangeAction.CREATED).fields(null, fundFields(fund)));
            return fund;
        });
        log.info("Added fund {} to finance account {}", created.id(), account.id());
        return setupOf(created);
    }

    /**
     * Changes a fund's name, holder, opening share and people.
     *
     * @param fund        the fund, already known to be at the caller's station
     * @param draft       the fund entered; an opening share left out stays
     * @param bookkeepers who keeps the books of the fund only
     * @param viewers     who reads the fund only
     * @param actor       who changes it
     * @return the fund with its people
     */
    public FundSetup update(
            FinanceFund fund,
            FundDraft draft,
            RestrictionAudience bookkeepers,
            RestrictionAudience viewers,
            ChangeActor actor) {
        var account = accounts.findById(fund.accountId()).orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise);
        requireOfStation(account.stationId(), bookkeepers);
        requireOfStation(account.stationId(), viewers);
        requireHolder(account.stationId(), draft.holderId());
        Transactions.run(() -> {
            bookings.lockAccount(account.id());
            var parts = funds.findByAccount(account.id());
            var current = currentOf(parts, fund.id());
            String name = checkedName(draft.name(), parts, fund.id());
            long share = Objects.requireNonNullElse(draft.openingBalanceCents(), current.openingBalanceCents());
            FinanceAmounts.requireWithinLimit(share);
            if (share != current.openingBalanceCents() && bookings.anyClosed(account.id())) {
                throw FinanceRefusal.OPENING_AFTER_BOOKINGS.raise();
            }
            if (parts.getFirst().id() != current.id()) takeFromFirst(parts, share - current.openingBalanceCents());
            funds.update(fund.id(), draft.holderId(), name, share);
            setAudiences(fund.id(), bookkeepers, viewers);
            syncOpening(account.id());
            var changed = funds.findById(fund.id()).orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
            changes.change(
                    actor,
                    fundEntry(account.stationId(), changed, ChangeAction.CHANGED),
                    fundFields(current),
                    fundFields(changed));
        });
        log.info("Changed fund {}", fund.id());
        return setupOf(funds.findById(fund.id()).orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise));
    }

    /**
     * Archives a fund or takes it back into use. The first fund of an account stays in use.
     *
     * @param fund     the fund, already known to be at the caller's station
     * @param archived whether it takes no new bookings from now on
     * @param actor    who archives it
     * @return the fund with its people
     */
    public FundSetup setArchived(FinanceFund fund, boolean archived, ChangeActor actor) {
        if (archived && isFirst(fund)) throw FinanceRefusal.FUND_IN_USE.raise();
        Transactions.run(() -> {
            funds.setArchived(fund.id(), archived);
            changes.change(
                    actor,
                    fundEntry(stationOf(fund), fund, ChangeAction.CHANGED),
                    Map.of("archived", fund.archived()),
                    Map.of("archived", archived));
        });
        log.info("Set fund {} archived: {}", fund.id(), archived);
        return setupOf(funds.findById(fund.id()).orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise));
    }

    /**
     * Removes a fund no booking belongs to. The first fund of an account stays.
     *
     * @param fund  the fund, already known to be at the caller's station
     * @param actor who removes it
     */
    public void delete(FinanceFund fund, ChangeActor actor) {
        if (isFirst(fund)) throw FinanceRefusal.FUND_IN_USE.raise();
        Transactions.run(() -> {
            bookings.lockAccount(fund.accountId());
            var parts = funds.findByAccount(fund.accountId());
            var current = currentOf(parts, fund.id());
            if (current.openingBalanceCents() != 0 && bookings.anyClosed(fund.accountId())) {
                throw FinanceRefusal.OPENING_AFTER_BOOKINGS.raise();
            }
            if (!funds.delete(fund.id())) throw FinanceRefusal.FUND_IN_USE.raise();
            giveBackToFirst(parts, current.openingBalanceCents());
            syncOpening(fund.accountId());
            changes.record(
                    actor,
                    fundEntry(stationOf(fund), current, ChangeAction.DELETED)
                            .on(fund.accountId(), null)
                            .fields(fundFields(current), null));
        });
        log.info("Removed fund {}", fund.id());
    }

    /**
     * Moves bookings of an account to another of its funds, for whoever keeps the books of the whole account. A booking
     * of a closed year stays where it is, and so does the whole move.
     *
     * @param session    the caller
     * @param accountId  the account
     * @param fundId     the fund the bookings move to
     * @param bookingIds the bookings
     * @return how many moved
     */
    public int moveBookings(StationSession session, int accountId, int fundId, List<Integer> bookingIds) {
        var whole = access.readable(session).stream()
                .filter(readable -> readable.account().id() == accountId)
                .findFirst();
        if (whole.isEmpty() || !whole.get().access().books()) {
            boolean readsFund = access.readableFunds(session).stream()
                    .anyMatch(fund -> fund.account().id() == accountId);
            if (whole.isPresent() || readsFund) throw FinanceRefusal.FUND_MOVE_REFUSED.raise();
            throw FinanceRefusal.ACCOUNT_NOT_HERE.raise();
        }
        var target = funds.findById(fundId)
                .filter(fund -> fund.accountId() == accountId)
                .orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
        if (target.archived()) throw FinanceRefusal.FUND_ARCHIVED.raise();
        int moved = Transactions.call(() -> {
            bookings.lockAccount(accountId);
            var before = new ArrayList<FinanceBooking>();
            for (int bookingId : bookingIds) {
                var booking = bookings.findById(bookingId)
                        .filter(found -> found.accountId() == accountId)
                        .orElseThrow(FinanceRefusal.BOOKING_NOT_HERE::raise);
                if (bookings.isLocked(accountId, booking.year())) throw FinanceRefusal.FUND_MOVE_REFUSED.raise();
                if (bookings.confirmedByReceipt(booking.id())) {
                    throw FinanceRefusal.BOOKING_CONFIRMED_BY_RECEIPT.raise();
                }
                if (withinAccount(booking)) throw FinanceRefusal.FUND_MOVE_REFUSED.raise();
                if (bookings.paysClaim(booking.id())) throw FinanceRefusal.BOOKING_PAYS_CLAIM.raise();
                before.add(booking);
            }
            int count = funds.moveBookings(accountId, bookingIds, target.id());
            var actor = ChangeActor.of(session);
            for (var booking : before) {
                bookings.findById(booking.id())
                        .ifPresent(after -> changes.booking(actor, ChangeAction.CHANGED, booking, after));
            }
            return count;
        });
        log.info("Moved {} bookings of finance account {} to fund {}", moved, accountId, target.id());
        return moved;
    }

    private int stationOf(FinanceFund fund) {
        return accounts.findById(fund.accountId())
                .orElseThrow(FinanceRefusal.ACCOUNT_NOT_HERE::raise)
                .stationId();
    }

    private static ChangeEntry fundEntry(int stationId, FinanceFund fund, ChangeAction action) {
        return ChangeEntry.of(stationId, ChangeSubject.FUND, fund.id(), action, fund.name())
                .on(fund.accountId(), action == ChangeAction.DELETED ? null : fund.id());
    }

    private Map<String, Object> fundFields(FinanceFund fund) {
        String holder =
                holders.findById(fund.holderId()).map(FinanceHolder::name).orElse("");
        return Map.of("name", fund.name(), "holder", holder, "openingCents", fund.openingBalanceCents());
    }

    /**
     * One fund of an account at a station.
     *
     * @param stationId the station
     * @param fundId    the fund
     * @return the fund
     */
    public FinanceFund requireFund(int stationId, int fundId) {
        var fund = funds.findById(fundId).orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
        accounts.findById(fund.accountId())
                .filter(account -> account.stationId() == stationId)
                .orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
        return fund;
    }

    /**
     * Whether a booking is one half of a transfer between two funds of its own account, which is entered again rather
     * than moved half by half onto the fund of the other side.
     */
    private boolean withinAccount(FinanceBooking booking) {
        UUID transferId = booking.transferId();
        if (transferId == null) return false;
        return bookings.findTransfer(booking.stationId(), transferId).stream()
                .anyMatch(other -> other.id() != booking.id() && other.accountId() == booking.accountId());
    }

    private boolean isFirst(FinanceFund fund) {
        var all = funds.findByAccount(fund.accountId());
        return !all.isEmpty() && all.getFirst().id() == fund.id();
    }

    /**
     * Moves an opening share between the first fund of an account and another one, so the account's opening stays as
     * entered: a share given to another fund leaves the first fund, and one given back returns to it.
     *
     * <p>More than the first fund holds at the start is refused.
     *
     * @param parts the funds of the account, the first one first
     * @param taken what the other fund takes at the start, negative for what it gives back
     */
    private void takeFromFirst(List<FinanceFund> parts, long taken) {
        if (taken == 0) return;
        var first = parts.getFirst();
        long left = first.openingBalanceCents() - taken;
        if (taken > 0 && left < 0) throw FinanceRefusal.FUND_SHARE_BEYOND_FIRST.raise();
        FinanceAmounts.requireWithinLimit(left);
        funds.update(first.id(), first.holderId(), first.name(), left);
    }

    /**
     * Gives the share of a fund that goes back to the first fund of its account, whatever the first fund holds then, so
     * removing a fund is never refused for what the first fund holds.
     *
     * @param parts    the funds of the account, the first one first
     * @param returned the share of the fund that goes
     */
    private void giveBackToFirst(List<FinanceFund> parts, long returned) {
        if (returned == 0) return;
        var first = parts.getFirst();
        long left = first.openingBalanceCents() + returned;
        FinanceAmounts.requireWithinLimit(left);
        funds.update(first.id(), first.holderId(), first.name(), left);
    }

    /** The fund as it stands now, under the account's lock, rather than as it was read before. */
    private static FinanceFund currentOf(List<FinanceFund> parts, int fundId) {
        return parts.stream()
                .filter(part -> part.id() == fundId)
                .findFirst()
                .orElseThrow(FinanceRefusal.FUND_NOT_HERE::raise);
    }

    private void syncOpening(int accountId) {
        long total = funds.findByAccount(accountId).stream()
                .mapToLong(FinanceFund::openingBalanceCents)
                .sum();
        var opening = accounts.openingOf(accountId);
        accounts.setOpening(accountId, opening.openingOn(), total);
    }

    private FundSetup setupOf(FinanceFund fund) {
        return new FundSetup(
                fund,
                restrictions.audienceOf(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fund.id()),
                restrictions.audienceOf(RestrictionType.FINANCE_FUND_VIEWERS, fund.id()));
    }

    private void setAudiences(int fundId, RestrictionAudience bookkeepers, RestrictionAudience viewers) {
        restrictions.setAudience(RestrictionType.FINANCE_FUND_BOOKKEEPERS, fundId, bookkeepers.distinct());
        restrictions.setAudience(RestrictionType.FINANCE_FUND_VIEWERS, fundId, viewers.distinct());
    }

    private void requireOfStation(int stationId, RestrictionAudience audience) {
        if (!restrictions.ofStation(stationId, audience)) throw FinanceRefusal.ACCOUNT_AUDIENCE_ELSEWHERE.raise();
    }

    private void requireHolder(int stationId, int holderId) {
        holders.findById(holderId)
                .filter(holder -> holder.stationId() == stationId)
                .orElseThrow(FinanceRefusal.HOLDER_NOT_HERE::raise);
    }

    private static String checkedName(@Nullable String typed, List<FinanceFund> existing, @Nullable Integer self) {
        String name = Texts.strip(typed);
        if (name.isEmpty() || name.length() > NAME_LIMIT) throw FinanceRefusal.FUND_NAME_INVALID.raise();
        boolean taken = existing.stream()
                .anyMatch(
                        fund -> !Objects.equals(fund.id(), self) && fund.name().equalsIgnoreCase(name));
        if (taken) throw FinanceRefusal.FUND_NAME_INVALID.raise();
        return name;
    }
}
