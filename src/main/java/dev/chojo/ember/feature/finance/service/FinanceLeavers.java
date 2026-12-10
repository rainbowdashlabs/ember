/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.auth.StationPermission;
import dev.chojo.ember.event.events.MemberMarkedFormer;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.FinanceClaim;
import dev.chojo.ember.feature.finance.entity.FinanceReimbursement;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.members.entity.SoleHolding;
import dev.chojo.ember.feature.members.service.MemberNameResolver;
import dev.chojo.ember.feature.notifications.entity.Delivery;
import dev.chojo.ember.feature.notifications.entity.NotificationData;
import dev.chojo.ember.feature.notifications.entity.NotificationLinks;
import dev.chojo.ember.feature.notifications.entity.NotificationParams;
import dev.chojo.ember.feature.notifications.entity.NotificationType;
import dev.chojo.ember.feature.notifications.entity.StationAudience;
import dev.chojo.ember.feature.notifications.service.Notifier;
import dev.chojo.ember.feature.restriction.RestrictionType;
import dev.chojo.ember.feature.station.entity.StationModule;
import dev.chojo.ember.feature.station.service.ModuleAvailability;
import dev.chojo.ember.lifecycle.Schedule;
import dev.chojo.ember.lifecycle.ScheduledTask;
import dev.chojo.ember.lifecycle.TaskSource;
import dev.chojo.ember.util.MailAddress;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What the finances do when a member is marked former, and afterwards.
 *
 * <p>Right away, the treasurers of every account and fund the member still has something open on hear of it, and the
 * finance managers where nobody else keeps those books, as for a reimbursement not yet sorted or forwarded to a
 * partner station, and for an account or fund the member kept alone, which is left with nobody keeping its books; those
 * are named. Nothing is let go beyond what a standing fee already lets go of on leaving. The real mail address of the member's account is copied to each of their running
 * reimbursements, so approval, payout and rejection still reach them as plain mails.
 *
 * <p>Once a day, a former member's bank details are removed once nothing is open with them any more: no open claim
 * with them as party and no running reimbursement. A reimbursement forwarded to a partner station the partnership with
 * has ended no longer runs here, since nobody will report it paid. The removal is logged for the system and sends no
 * notice. A mail address kept on a reimbursement that is done, paid, rejected or ended in another way, is removed as
 * well; a paid one keeps it until this sweep, so a payment undone and made again still reaches the member.
 */
@Singleton
public class FinanceLeavers implements TaskSource {
    private static final Logger log = LoggerFactory.getLogger(FinanceLeavers.class);
    private static final Duration START_DELAY = Duration.ofMinutes(7);
    private static final Duration INTERVAL = Duration.ofDays(1);

    private final ModuleAvailability modules;
    private final FinanceClaimRepository claims;
    private final FinanceReimbursementRepository reimbursements;
    private final FinanceAddressBookRepository book;
    private final FinanceAddressBookService addressBook;
    private final FinanceLeavingCheck check;
    private final ReimbursementHandlers handlers;
    private final MemberNameResolver names;
    private final Notifier notifier;

    @Inject
    public FinanceLeavers(
            ModuleAvailability modules,
            FinanceClaimRepository claims,
            FinanceReimbursementRepository reimbursements,
            FinanceAddressBookRepository book,
            FinanceAddressBookService addressBook,
            FinanceLeavingCheck check,
            ReimbursementHandlers handlers,
            MemberNameResolver names,
            Notifier notifier) {
        this.modules = modules;
        this.claims = claims;
        this.reimbursements = reimbursements;
        this.book = book;
        this.addressBook = addressBook;
        this.check = check;
        this.handlers = handlers;
        this.names = names;
        this.notifier = notifier;
    }

    @Override
    public List<ScheduledTask> scheduledTasks() {
        return List.of(new ScheduledTask("finance-former-members", Schedule.fixedDelay(START_DELAY, INTERVAL), () -> {
            removeSettledBanks();
            forgetDoneMailAddresses();
        }));
    }

    /**
     * Copies the member's mail address to their running reimbursements and notifies the treasurers of what is still open.
     *
     * @param event the member marked former
     */
    public void memberLeft(MemberMarkedFormer event) {
        int stationId = event.stationId();
        int memberId = event.memberId();
        if (!modules.isOn(stationId, StationModule.FINANCE)) return;
        var running = check.runningOf(stationId, memberId);
        keepMailAddress(running.stream().filter(FinanceLeavers::runsHere).toList(), event.mailAddress());
        var open = claims.openOfMember(stationId, memberId);
        var holdings = event.soleHoldings().stream()
                .filter(FinanceLeavers::isBookkeeping)
                .toList();
        if (open.isEmpty() && running.isEmpty() && holdings.isEmpty()) return;
        notifier.notify(
                audience(stationId, memberId, open, running, holdings),
                NotificationType.FINANCE_MEMBER_LEFT,
                NotificationData.of(
                        new NotificationParams.MemberLeft(
                                Objects.requireNonNullElse(names.identified(memberId), ""),
                                open.isEmpty() ? null : open.size(),
                                running.isEmpty() ? null : running.size(),
                                soleOf(stationId, holdings)),
                        NotificationLinks.ownFinances()),
                Delivery.EVERY_TIME);
        log.info(
                "Member {} left station {} with {} open claims and {} running reimbursements",
                memberId,
                stationId,
                open.size(),
                running.size());
    }

    /**
     * Removes the bank details of every former member who has nothing open any more.
     *
     * @return how many were removed
     */
    public int removeSettledBanks() {
        int removed = 0;
        for (var entry : book.formerWithBank().entrySet()) {
            int memberId = entry.getKey();
            int stationId = entry.getValue();
            if (!claims.openOfMember(stationId, memberId).isEmpty()) continue;
            if (check.runningOf(stationId, memberId).stream().anyMatch(FinanceLeavers::runsHere)) continue;
            if (addressBook.removeBank(ChangeActor.system("former member settled"), stationId, memberId)) removed++;
        }
        if (removed > 0) log.info("Removed the bank details of {} former members with nothing open", removed);
        return removed;
    }

    /**
     * Removes the mail address kept on every reimbursement that is done.
     *
     * @return how many were removed
     */
    public int forgetDoneMailAddresses() {
        int removed = 0;
        for (var reimbursement : reimbursements.withFormerMail()) {
            if (runsHere(reimbursement)) continue;
            reimbursements.clearFormerMail(reimbursement.id());
            removed++;
        }
        return removed;
    }

    private void keepMailAddress(List<FinanceReimbursement> running, @Nullable String address) {
        if (address == null || !MailAddress.isValid(address)) return;
        running.forEach(reimbursement -> reimbursements.setFormerMail(reimbursement.id(), address));
    }

    /**
     * Who hears of it: the treasurers of each place something is open on, the sorters for a reimbursement that waits
     * to be sorted or was forwarded, and the finance managers where nobody but the member kept those books.
     */
    private StationAudience audience(
            int stationId,
            int memberId,
            List<FinanceClaim> open,
            List<FinanceReimbursement> running,
            List<SoleHolding> holdings) {
        var keepers = handlers.keepers(stationId);
        Set<Integer> treasurers = new HashSet<>();
        boolean managers = !holdings.isEmpty();
        boolean sorters = false;
        for (var claim : open) {
            Integer accountId = claim.accountId();
            if (accountId == null) {
                managers = true;
                continue;
            }
            var landsWith = keepers.landsWith(accountId, claim.fundId(), memberId);
            if (landsWith.isEmpty()) managers = true;
            treasurers.addAll(landsWith);
        }
        for (var reimbursement : running) {
            Integer accountId = reimbursement.accountId();
            if (accountId == null) {
                sorters = true;
                continue;
            }
            var landsWith = keepers.landsWith(accountId, reimbursement.fundId(), memberId);
            if (landsWith.isEmpty()) sorters = true;
            treasurers.addAll(landsWith);
        }
        var audience = StationAudience.members(treasurers);
        if (managers || sorters) {
            audience = audience.and(StationAudience.holders(stationId, StationPermission.FINANCE_MANAGER));
        }
        if (sorters) {
            audience = audience.and(StationAudience.members(keepers.anyAccountKeeper()));
        }
        return audience.except(memberId);
    }

    private @Nullable String soleOf(int stationId, List<SoleHolding> holdings) {
        if (holdings.isEmpty()) return null;
        var accountNames = check.accountNames(stationId);
        List<String> named = new ArrayList<>();
        for (var holding : holdings) {
            String name = check.holdingName(accountNames, holding);
            if (name != null) named.add(name);
        }
        return named.isEmpty() ? null : String.join(", ", named);
    }

    /**
     * Whether a reimbursement still waits for somebody, for the sweep: one forwarded to a partner station the
     * partnership with has ended stays as it was last reported and waits for nobody.
     */
    private static boolean runsHere(FinanceReimbursement reimbursement) {
        return reimbursement.running() && !reimbursement.formerPartner();
    }

    private static boolean isBookkeeping(SoleHolding holding) {
        return holding.type() == RestrictionType.FINANCE_ACCOUNT_BOOKKEEPERS
                || holding.type() == RestrictionType.FINANCE_FUND_BOOKKEEPERS;
    }
}
