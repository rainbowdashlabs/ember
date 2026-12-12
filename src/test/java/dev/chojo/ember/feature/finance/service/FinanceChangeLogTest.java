/*
 *     SPDX-License-Identifier: AGPL-3.0-only
 *
 *     Copyright (C) RainbowDashLabs and Contributor
 */
package dev.chojo.ember.feature.finance.service;

import dev.chojo.ember.api.StationSession;
import dev.chojo.ember.api.refusal.FinanceRefusal;
import dev.chojo.ember.event.DomainEventBus;
import dev.chojo.ember.feature.account.entity.Account;
import dev.chojo.ember.feature.federation.service.FederationService;
import dev.chojo.ember.feature.finance.entity.AccountDraft;
import dev.chojo.ember.feature.finance.entity.AccountKind;
import dev.chojo.ember.feature.finance.entity.BookingDraft;
import dev.chojo.ember.feature.finance.entity.CategoryDirection;
import dev.chojo.ember.feature.finance.entity.CategoryDraft;
import dev.chojo.ember.feature.finance.entity.ChangeAction;
import dev.chojo.ember.feature.finance.entity.ChangeActor;
import dev.chojo.ember.feature.finance.entity.ChangeActorKind;
import dev.chojo.ember.feature.finance.entity.ChangeSubject;
import dev.chojo.ember.feature.finance.entity.CounterpartyDraft;
import dev.chojo.ember.feature.finance.entity.FinanceAccount;
import dev.chojo.ember.feature.finance.entity.FinanceBooking;
import dev.chojo.ember.feature.finance.entity.FinanceCategory;
import dev.chojo.ember.feature.finance.entity.FinanceChange;
import dev.chojo.ember.feature.finance.entity.FinanceHolder;
import dev.chojo.ember.feature.finance.entity.FundDraft;
import dev.chojo.ember.feature.finance.entity.HolderDraft;
import dev.chojo.ember.feature.finance.entity.TransferDraft;
import dev.chojo.ember.feature.finance.repository.FinanceAccountRepository;
import dev.chojo.ember.feature.finance.repository.FinanceAddressBookRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBookingRepository;
import dev.chojo.ember.feature.finance.repository.FinanceBudgetRepository;
import dev.chojo.ember.feature.finance.repository.FinanceCategoryRepository;
import dev.chojo.ember.feature.finance.repository.FinanceChangeRepository;
import dev.chojo.ember.feature.finance.repository.FinanceClaimRepository;
import dev.chojo.ember.feature.finance.repository.FinanceDuesRepository;
import dev.chojo.ember.feature.finance.repository.FinanceFundRepository;
import dev.chojo.ember.feature.finance.repository.FinanceHolderRepository;
import dev.chojo.ember.feature.finance.repository.FinanceInvoiceRepository;
import dev.chojo.ember.feature.finance.repository.FinanceReimbursementRepository;
import dev.chojo.ember.feature.finance.repository.FinanceShareRepository;
import dev.chojo.ember.feature.members.entity.StationMember;
import dev.chojo.ember.feature.members.repository.ProfileFieldRepository;
import dev.chojo.ember.feature.restriction.RestrictionAudience;
import dev.chojo.ember.feature.restriction.RestrictionMode;
import dev.chojo.ember.feature.station.entity.Station;
import dev.chojo.ember.repository.RepositoryTestBase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static dev.chojo.ember.feature.finance.service.ChangeLogAssertions.assertDeletedCopy;
import static dev.chojo.ember.feature.finance.service.ChangeLogAssertions.number;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * The finance change log: who changed what, a removed booking kept as a full copy, changes holding only what differs,
 * IBANs masked, a member's bank details forgotten with the member, and the history read by the account's readers only.
 */
class FinanceChangeLogTest extends RepositoryTestBase {
    private static final LocalDate DAY = LocalDate.of(2026, 3, 10);
    private static final String IBAN = "DE89 3704 0044 0532 0130 00";
    private static final String COMPACT_IBAN = "DE89370400440532013000";
    private static final String MASKED_IBAN = "…3000";
    private static final FinanceBookingRepository bookingRepo = new FinanceBookingRepository();
    private static final FinanceAccountRepository financeAccounts = new FinanceAccountRepository();
    private static final FinanceFundRepository fundRepo = new FinanceFundRepository();
    private static final FinanceChangeRepository changeRepo = new FinanceChangeRepository();
    private static FinanceBookingService bookings;
    private static FinanceBookingGuards guards;
    private static FinanceSetupService setup;
    private static FinanceFundService funds;
    private static FinanceAddressBookService addressBook;
    private static FinanceShareService shares;
    private static FinanceChangeService changes;

    private static Station station;
    private static Station otherStation;
    private static Account keeperAccount;
    private static Account viewerAccount;
    private static Account readerAccount;
    private static Account memberAccount;
    private static Account outsiderAccount;
    private static Account erasedAccount;
    private static StationMember keeper;
    private static StationMember viewer;
    private static StationMember fundReader;
    private static StationMember member;
    private static StationMember outsider;
    private static FinanceHolder holder;
    private static FinanceCategory donations;

    @BeforeAll
    static void setup() {
        var access =
                new FinanceAccessService(financeAccounts, fundRepo, restrictionService, new FinanceBudgetRepository());
        var categoryRepo = new FinanceCategoryRepository();
        bookings = new FinanceBookingService(
                bookingRepo,
                financeAccounts,
                categoryRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                access,
                new PayeeNames(new FinanceAddressBookRepository(), stationMemberRepo, memberNameResolver),
                fundRepo,
                stationRepo);
        guards = new FinanceBookingGuards(access, bookingRepo, financeAccounts, fundRepo);
        var holders = new FinanceHolderRepository();
        setup = new FinanceSetupService(
                holders,
                financeAccounts,
                bookingRepo,
                restrictionService,
                mock(FinanceReceiptTemplates.class),
                financeChanges());
        funds = new FinanceFundService(
                fundRepo, financeAccounts, holders, bookingRepo, access, restrictionService, financeChanges());
        addressBook = new FinanceAddressBookService(
                new FinanceAddressBookRepository(),
                access,
                new PaymentCodeService(),
                financeChanges(),
                new DomainEventBus(Set.of()));
        changes = new FinanceChangeService(
                changeRepo,
                access,
                mock(FinanceInvoiceService.class),
                new FinanceInvoiceRepository(),
                new FinanceClaimRepository(),
                new FinanceReimbursementRepository(),
                mock(FinanceReimbursementService.class),
                memberNameResolver);
        shares = new FinanceShareService(
                new FinanceShareRepository(),
                mock(FederationService.class),
                stationRepo,
                financeChanges(),
                () -> mock(ForwardedReimbursements.class));
        var categories = new FinanceCategoryService(
                categoryRepo,
                new FinanceBudgetRepository(),
                bookingRepo,
                new FinanceInvoiceRepository(),
                new FinanceDuesRepository(),
                stationRepo,
                new ProfileFieldRepository(),
                financeChanges());
        station = stationRepo.create("Finance Change Log Station");
        otherStation = stationRepo.create("Finance Change Log Other");
        keeperAccount = accountRepo.create("change-keeper@test.com", "Kurt", "Keeper");
        viewerAccount = accountRepo.create("change-viewer@test.com", "Vera", "Viewer");
        readerAccount = accountRepo.create("change-reader@test.com", "Rolf", "Reader");
        memberAccount = accountRepo.create("change-member@test.com", "Mia", "Member");
        outsiderAccount = accountRepo.create("change-outsider@test.com", "Olga", "Outsider");
        erasedAccount = accountRepo.create("change-erased@test.com", "Eva", "Erased");
        keeper = stationMemberRepo.create(station.id(), keeperAccount.id());
        viewer = stationMemberRepo.create(station.id(), viewerAccount.id());
        fundReader = stationMemberRepo.create(station.id(), readerAccount.id());
        member = stationMemberRepo.create(station.id(), memberAccount.id());
        outsider = stationMemberRepo.create(otherStation.id(), outsiderAccount.id());
        holder = setup.createHolder(
                station.id(),
                new HolderDraft("Förderverein", null, null, null, null, null, null, null, null, null, null),
                SYSTEM_ACTOR);
        donations = categories.create(station.id(), new CategoryDraft(null, "Spenden", CategoryDirection.INCOME));
    }

    @AfterAll
    static void cleanup() {
        stationRepo.delete(station.id());
        stationRepo.delete(otherStation.id());
        accountRepo.delete(keeperAccount.id());
        accountRepo.delete(viewerAccount.id());
        accountRepo.delete(readerAccount.id());
        accountRepo.delete(memberAccount.id());
        accountRepo.delete(outsiderAccount.id());
        accountRepo.delete(erasedAccount.id());
    }

    /**
     * Removing a booking, by whoever keeps the books or on a single account, keeps a full copy of it with its year and
     * number, recorded by the member who removed it.
     */
    @Test
    void aRemovedBookingIsKeptAsAFullCopy() {
        var giro = newAccount("Giro Removed", null);
        var whole = guards.requireAccount(session(keeper), giro.id());
        var removed = bookings.create(session(keeper), whole, draft(1_250, "Kuchenverkauf"));
        var single = bookings.create(session(keeper), whole, draft(300, "Kerzen"));

        bookings.delete(session(keeper), removed);
        bookings.deleteSingle(giro, single, ChangeActor.of(session(keeper)));

        var copy = assertDeletedCopy(removed, nameOf(keeper));
        assertEquals("Spenden", copy.before().get("category"));
        assertEquals("Giro Removed", copy.before().get("fund"));
        assertTrue(copy.label().startsWith("%d-%04d, ".formatted(removed.year(), removed.number())), copy.label());
        assertTrue(copy.label().endsWith(", Kuchenverkauf"), copy.label());
        assertDeletedCopy(single, nameOf(keeper));
    }

    /** A member's entries carry the member's name, the system's entries the reason it acted for. */
    @Test
    void entriesNameWhoActed() {
        var giro = newAccount("Giro Actors", null);
        var whole = guards.requireAccount(session(keeper), giro.id());

        bookings.setOpening(whole, LocalDate.of(2026, 1, 1), 5_000L, ChangeActor.system("Jahresabschluss"));
        var booking = bookings.create(session(keeper), whole, draft(400, "Spende"));

        var opening = only(changeRepo.ofSubject(station.id(), ChangeSubject.ACCOUNT, giro.id()), ChangeAction.CHANGED);
        assertEquals(ChangeActorKind.SYSTEM, opening.actorKind());
        assertEquals("Jahresabschluss", opening.actorName());
        assertEquals("", opening.partnerName());
        var created = only(ofBooking(booking, ChangeAction.CREATED), ChangeAction.CREATED);
        assertEquals(ChangeActorKind.MEMBER, created.actorKind());
        assertEquals(nameOf(keeper), created.actorName());
        assertEquals("", created.partnerName());
        assertNull(created.before());
    }

    /** A changed booking records only the fields that differ; a save that changes nothing records nothing. */
    @Test
    void aChangeHoldsOnlyWhatDiffers() {
        var giro = newAccount("Giro Changed", null);
        var whole = guards.requireAccount(session(keeper), giro.id());
        var booking = bookings.create(session(keeper), whole, draft(1_000, "Spende"));

        var changed = bookings.update(session(keeper), booking, draft(1_500, "Spende"));
        bookings.update(session(keeper), changed, draft(1_500, "Spende"));

        var entries = ofBooking(booking, ChangeAction.CHANGED);
        assertEquals(1, entries.size(), entries::toString);
        var entry = entries.getFirst();
        assertEquals(
                Set.of("amountCents"), Objects.requireNonNull(entry.before()).keySet());
        assertEquals(
                Set.of("amountCents"), Objects.requireNonNull(entry.after()).keySet());
        assertEquals(1_000, number(entry.before(), "amountCents"));
        assertEquals(1_500, number(entry.after(), "amountCents"));
        assertEquals(Integer.valueOf(booking.number()), entry.bookingNumber());
    }

    /** Moving bookings to another fund records the fund before and after of each; a transfer records both bookings. */
    @Test
    void movesAndTransfersAreRecordedPerBooking() {
        var giro = newAccount("Giro Moved", null);
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youth = funds.create(giro, new FundDraft("Jugend", holder.id(), null), nobody(), nobody(), SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        var one = bookings.create(session(keeper), whole, draft(100, "Eins"));
        var two = bookings.create(session(keeper), whole, draft(200, "Zwei"));

        funds.moveBookings(session(keeper), giro.id(), youth.id(), List.of(one.id(), two.id()));
        var pair = bookings.transfer(
                session(keeper), new TransferDraft(giro.id(), giro.id(), DAY, 50, "Zuschuss", first.id(), youth.id()));

        for (var moved : List.of(one, two)) {
            var entries = ofBooking(moved, ChangeAction.CHANGED);
            assertEquals(1, entries.size(), entries::toString);
            var entry = entries.getFirst();
            assertEquals(Set.of("fund"), Objects.requireNonNull(entry.before()).keySet());
            assertEquals(first.name(), entry.before().get("fund"));
            assertEquals("Jugend", Objects.requireNonNull(entry.after()).get("fund"));
            assertEquals(Integer.valueOf(youth.id()), entry.fundId());
        }
        for (var booked : pair) {
            var created = ofBooking(booked, ChangeAction.CREATED);
            assertEquals(1, created.size(), created::toString);
            assertEquals(Integer.valueOf(booked.fundId()), created.getFirst().fundId());
        }
    }

    /** The IBAN of a counterparty, of a member's bank details and of an account is kept as its last four digits. */
    @Test
    void ibansAreMasked() {
        var counterparty =
                addressBook.create(session(keeper), new CounterpartyDraft("Bäckerei", IBAN, null, null, null, null));
        addressBook.saveMemberBank(session(keeper), member.id(), "Mia Member", IBAN, null);
        var giro = newAccount("Giro Masked", IBAN);

        var entries = List.of(
                only(
                        changeRepo.ofSubject(station.id(), ChangeSubject.COUNTERPARTY, counterparty.id()),
                        ChangeAction.CREATED),
                only(changeRepo.ofSubject(station.id(), ChangeSubject.MEMBER_BANK, member.id()), ChangeAction.CREATED),
                only(changeRepo.ofSubject(station.id(), ChangeSubject.ACCOUNT, giro.id()), ChangeAction.CREATED));
        for (var entry : entries) {
            assertEquals(MASKED_IBAN, Objects.requireNonNull(entry.after()).get("iban"), entry::toString);
            assertFalse(entry.toString().contains(COMPACT_IBAN), entry::toString);
        }
        assertNull(FinanceChangeLog.masked(" "));
        assertEquals("1234", FinanceChangeLog.masked("1234"));
    }

    /** As a member is erased, the entries on their bank details go and the entries on their bookings stay. */
    @Test
    void anErasedMembersBankEntriesGo() {
        var erased = stationMemberRepo.create(station.id(), erasedAccount.id());
        var giro = newAccount("Giro Erased", null);
        var whole = guards.requireAccount(session(keeper), giro.id());
        addressBook.saveMemberBank(session(keeper), erased.id(), "Eva Erased", IBAN, null);
        var booking = bookings.create(
                session(keeper), whole, new BookingDraft(DAY, 900, donations.id(), null, erased.id(), null, "Beitrag"));
        addressBook.saveMemberBank(session(keeper), member.id(), "Mia M. Member", IBAN, null);
        var otherBank = changeRepo.ofSubject(station.id(), ChangeSubject.MEMBER_BANK, member.id());

        financeChanges().memberDeleted(erased.id());

        assertTrue(changeRepo
                .ofSubject(station.id(), ChangeSubject.MEMBER_BANK, erased.id())
                .isEmpty());
        assertEquals(1, ofBooking(booking, ChangeAction.CREATED).size());
        assertFalse(otherBank.isEmpty());
        assertEquals(otherBank, changeRepo.ofSubject(station.id(), ChangeSubject.MEMBER_BANK, member.id()));
    }

    /**
     * Whoever reads the whole account reads all of its history; whoever reads one fund reads what was changed on that
     * fund only, and a member of another station reads none of it.
     */
    @Test
    void theHistoryIsReadByTheAccountsReadersOnly() {
        var giro = createAccount("Giro Read", null, only(keeper), only(viewer));
        var first = fundRepo.findByAccount(giro.id()).getFirst();
        var youth = funds.create(
                        giro, new FundDraft("Jugend", holder.id(), null), nobody(), only(fundReader), SYSTEM_ACTOR)
                .fund();
        var whole = guards.requireAccount(session(keeper), giro.id());
        var onFirst = bookings.create(
                session(keeper),
                whole,
                new BookingDraft(DAY, 100, donations.id(), null, null, null, "Erster", first.id()));
        var onYouth = bookings.create(
                session(keeper),
                whole,
                new BookingDraft(DAY, 200, donations.id(), null, null, null, "Jugend", youth.id()));

        var all = changes.activityOf(session(viewer), guards.requireAccount(session(viewer), giro.id(), null));
        var ofFund = changes.activityOf(
                session(fundReader), guards.requireAccount(session(fundReader), giro.id(), youth.id()));

        assertTrue(bookingIds(all).containsAll(List.of(onFirst.id(), onYouth.id())), all::toString);
        assertEquals(List.of(onYouth.id()), bookingIds(ofFund));
        assertTrue(
                ofFund.stream().allMatch(change -> Integer.valueOf(youth.id()).equals(change.fundId())));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE, () -> guards.requireAccount(session(fundReader), giro.id(), null));
        assertRefused(FinanceRefusal.ACCOUNT_NOT_HERE, () -> guards.requireAccount(session(outsider), giro.id(), null));
        assertRefused(
                FinanceRefusal.ACCOUNT_NOT_HERE, () -> guards.requireAccount(session(outsider), giro.id(), youth.id()));
    }

    /**
     * The history of a booking and the gap it leaves go to the readers of its account: a viewer of the whole account
     * sees both, a reader of another fund and a member without a role see neither. Setup entries of the account and of
     * its holder go to whoever keeps its books, not to its viewers.
     */
    @Test
    void historyGapsAndSetupFollowTheReaders() {
        var giro = createAccount("Giro Gaps", null, only(keeper), only(viewer));
        var youth = funds.create(
                        giro, new FundDraft("Jugend Gaps", holder.id(), null), nobody(), only(fundReader), SYSTEM_ACTOR)
                .fund();
        setup.updateHolder(
                holder.id(),
                new HolderDraft("Förderverein", "Wachstraße 9", null, null, null, null, null, null, null, null, null),
                ChangeActor.of(session(keeper)));
        var whole = guards.requireAccount(session(keeper), giro.id());
        var removed = bookings.create(session(keeper), whole, draft(990, "Doppelt gebucht"));
        bookings.delete(session(keeper), removed);

        var viewerHistory = changes.historyOf(session(viewer), ChangeSubject.BOOKING, removed.id());
        var readerHistory = changes.historyOf(session(fundReader), ChangeSubject.BOOKING, removed.id());
        var memberHistory = changes.historyOf(session(member), ChangeSubject.BOOKING, removed.id());
        var gaps = changes.deletedBookings(
                session(viewer), guards.requireAccount(session(viewer), giro.id(), null), removed.year());
        var youthGaps = changes.deletedBookings(
                session(fundReader), guards.requireAccount(session(fundReader), giro.id(), youth.id()), removed.year());

        assertEquals(
                List.of(ChangeAction.DELETED, ChangeAction.CREATED),
                viewerHistory.stream().map(FinanceChange::action).toList());
        assertTrue(readerHistory.isEmpty(), readerHistory::toString);
        assertTrue(memberHistory.isEmpty(), memberHistory::toString);
        assertEquals(
                List.of(removed.number()),
                gaps.stream().map(FinanceChange::bookingNumber).toList());
        assertTrue(youthGaps.isEmpty(), youthGaps::toString);
        var keeperActivity = changes.activityOf(session(keeper), whole);
        var viewerActivity =
                changes.activityOf(session(viewer), guards.requireAccount(session(viewer), giro.id(), null));
        assertTrue(keeperActivity.stream().anyMatch(change -> change.subject() == ChangeSubject.FUND));
        assertTrue(keeperActivity.stream().anyMatch(change -> change.subject() == ChangeSubject.HOLDER));
        assertTrue(viewerActivity.stream().noneMatch(change -> change.subject() == ChangeSubject.HOLDER));
        assertTrue(viewerActivity.stream().noneMatch(change -> change.subject() == ChangeSubject.FUND));
        assertTrue(viewerActivity.stream().anyMatch(change -> change.subject() == ChangeSubject.BOOKING));
    }

    /**
     * A booking changed or removed after its day is listed for the year report with the day it was booked on, also a
     * change to a booking removed afterwards, and a year closed on the account shows in its activity with the member
     * who closed it.
     */
    @Test
    void lateChangesAndClosedYearsAreFound() {
        var giro = newAccount("Giro Late", null);
        var whole = guards.requireAccount(session(keeper), giro.id());
        var changed = bookings.create(session(keeper), whole, draft(400, "Kuchen"));
        var removed = bookings.create(session(keeper), whole, draft(500, "Kerzen"));
        var thenRemoved = bookings.create(session(keeper), whole, draft(600, "Spende"));
        bookings.update(session(keeper), changed, draft(400, "Kuchenverkauf Sommerfest"));
        bookings.delete(session(keeper), removed);
        bookings.delete(
                session(keeper), bookings.update(session(keeper), thenRemoved, draft(650, "Spende Sommerfest")));
        bookingRepo.close(giro.id(), changed.year() - 1, keeper.id());

        var late = changeRepo.lateBookingChanges(giro.id(), null, changed.year(), ZoneId.of("Europe/Berlin"));
        var activity = changes.activityOf(session(keeper), whole);

        assertEquals(
                List.of(changed.number(), removed.number(), thenRemoved.number(), thenRemoved.number()),
                late.stream().map(each -> each.change().bookingNumber()).toList());
        assertTrue(late.stream().allMatch(each -> each.bookedOn().equals(DAY)));
        assertEquals(
                List.of(ChangeAction.CHANGED, ChangeAction.DELETED, ChangeAction.CHANGED, ChangeAction.DELETED),
                late.stream().map(each -> each.change().action()).toList());
        var closed = activity.stream()
                .filter(change -> change.subject() == ChangeSubject.YEAR)
                .toList();
        assertEquals(1, closed.size(), activity::toString);
        assertEquals(ChangeAction.CLOSED, closed.getFirst().action());
        assertFalse(closed.getFirst().actorName().isBlank());
    }

    private static List<FinanceChange> ofBooking(FinanceBooking booking, ChangeAction action) {
        return changeRepo.ofSubject(booking.stationId(), ChangeSubject.BOOKING, booking.id()).stream()
                .filter(change -> change.action() == action)
                .toList();
    }

    private static List<Integer> bookingIds(List<FinanceChange> changes) {
        return changes.stream()
                .filter(change -> change.subject() == ChangeSubject.BOOKING)
                .map(FinanceChange::subjectId)
                .toList();
    }

    private static FinanceChange only(List<FinanceChange> changes, ChangeAction action) {
        var matching =
                changes.stream().filter(change -> change.action() == action).toList();
        assertEquals(1, matching.size(), changes::toString);
        return matching.getFirst();
    }

    private static FinanceAccount newAccount(String name, String iban) {
        return createAccount(name, iban, only(keeper), nobody());
    }

    private static FinanceAccount createAccount(
            String name, String iban, RestrictionAudience bookkeepers, RestrictionAudience viewers) {
        return setup.createAccount(
                        station.id(),
                        new AccountDraft(holder.id(), name, AccountKind.BANK, iban, null, null, false),
                        bookkeepers,
                        viewers,
                        SYSTEM_ACTOR)
                .account();
    }

    private static BookingDraft draft(long cents, String purpose) {
        return new BookingDraft(DAY, cents, donations.id(), null, null, null, purpose);
    }

    private static String nameOf(StationMember who) {
        return ChangeLogAssertions.actorName(session(who));
    }

    private static StationSession session(StationMember who) {
        return stationSession(who);
    }

    private static RestrictionAudience nobody() {
        return RestrictionAudience.empty();
    }

    private static RestrictionAudience only(StationMember... members) {
        return new RestrictionAudience(
                List.of(),
                List.of(),
                List.of(),
                Arrays.stream(members).map(StationMember::id).toList(),
                RestrictionMode.OR);
    }
}
